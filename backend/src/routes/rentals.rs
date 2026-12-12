//! Home rent: UC-13 (post), UC-15 (browse + enquire). Admin approval (UC-14) is in admin/rentals.rs.

use axum::{
    extract::{Path, Query, State},
    http::{HeaderMap, StatusCode},
    Json,
};
use chrono::{DateTime, NaiveDate, Utc};
use rust_decimal::Decimal;
use serde::{Deserialize, Serialize};
use serde_json::json;
use sqlx::{FromRow, PgConnection, PgPool};
use uuid::Uuid;

use crate::{
    auth::{AuthUser, CustomerUser},
    error::{AppError, AppResult},
    models::{ListingStatus, PropertyType, Role, TenantType},
    services::notify::{self, Msg},
    state::AppState,
    util::{is_en, non_empty, normalize_phone, page_params, paged, required, LatLng, Paged},
};

pub const MAX_LISTING_PHOTOS: usize = 10;

/// `$1` = English?, `$2` = viewer id or NULL. The phone is only shown to the owner, an admin
/// (`$3` = true) or someone who has enquired.
pub const COLS: &str = "l.id, l.owner_id, ou.name AS owner_name, l.title, l.property_type, l.tenant_type, l.bedrooms, l.bathrooms, \
    l.size_sqft, l.rent_amount, l.advance_amount, l.available_from, l.area_id, \
    CASE WHEN $1 THEN a.name_en ELSE a.name_bn END AS area_name, l.address, \
    ST_Y(l.location::geometry) AS lat, ST_X(l.location::geometry) AS lng, l.description, l.status, l.rejection_reason, \
    l.view_count, l.created_at, l.updated_at, \
    ARRAY(SELECT p.url FROM rent_listing_photos p WHERE p.listing_id = l.id ORDER BY p.sort_order) AS photos, \
    (SELECT COUNT(*) FROM rent_enquiries e WHERE e.listing_id = l.id) AS enquiry_count, \
    ($2::uuid IS NOT NULL AND EXISTS (SELECT 1 FROM rent_enquiries e WHERE e.listing_id = l.id AND e.customer_id = $2)) AS has_enquired, \
    CASE WHEN $3 OR l.owner_id = $2 OR EXISTS (SELECT 1 FROM rent_enquiries e WHERE e.listing_id = l.id AND e.customer_id = $2) \
         THEN l.contact_phone END AS contact_phone";

pub const FROM: &str = "FROM rent_listings l JOIN areas a ON a.id = l.area_id JOIN users ou ON ou.id = l.owner_id";

#[derive(Serialize, FromRow)]
pub struct ListingOut {
    pub id: Uuid,
    pub owner_id: Uuid,
    pub owner_name: Option<String>,
    pub title: String,
    pub property_type: PropertyType,
    pub tenant_type: TenantType,
    pub bedrooms: i16,
    pub bathrooms: i16,
    pub size_sqft: Option<i32>,
    pub rent_amount: Decimal,
    pub advance_amount: Decimal,
    pub available_from: NaiveDate,
    pub area_id: Uuid,
    pub area_name: String,
    pub address: String,
    pub lat: f64,
    pub lng: f64,
    pub description: Option<String>,
    pub status: ListingStatus,
    pub rejection_reason: Option<String>,
    pub view_count: i32,
    pub created_at: DateTime<Utc>,
    pub updated_at: DateTime<Utc>,
    pub photos: Vec<String>,
    pub enquiry_count: i64,
    pub has_enquired: bool,
    pub contact_phone: Option<String>,
}

pub async fn fetch(db: &PgPool, en: bool, id: Uuid, viewer: Option<&AuthUser>) -> AppResult<Option<ListingOut>> {
    let sql = format!("SELECT {COLS} {FROM} WHERE l.id = $4");
    Ok(sqlx::query_as(&sql)
        .bind(en)
        .bind(viewer.map(|v| v.id))
        .bind(viewer.map(|v| v.role == Role::Admin).unwrap_or(false))
        .bind(id)
        .fetch_optional(db)
        .await?)
}

// ---------- Browse (public) ----------

#[derive(Deserialize)]
pub struct BrowseQuery {
    area_id: Option<Uuid>,
    #[serde(rename = "type")]
    property_type: Option<PropertyType>,
    tenant_type: Option<TenantType>,
    min_rent: Option<Decimal>,
    max_rent: Option<Decimal>,
    bedrooms: Option<i16>,
    lat: Option<f64>,
    lng: Option<f64>,
    radius_m: Option<f64>,
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn browse(
    State(st): State<AppState>,
    headers: HeaderMap,
    viewer: Option<AuthUser>,
    Query(q): Query<BrowseQuery>,
) -> AppResult<Json<Paged<ListingOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let near = match (q.lat, q.lng) {
        (Some(lat), Some(lng)) => Some((lat, lng, q.radius_m.unwrap_or(5000.0))),
        _ => None,
    };
    let sql = format!(
        "SELECT {COLS}, COUNT(*) OVER() AS total {FROM} WHERE l.status = 'approved' \
         AND ($4::uuid IS NULL OR l.area_id = $4) \
         AND ($5::property_type IS NULL OR l.property_type = $5) \
         AND ($6::tenant_type IS NULL OR l.tenant_type = $6 OR l.tenant_type = 'any') \
         AND ($7::numeric IS NULL OR l.rent_amount >= $7) \
         AND ($8::numeric IS NULL OR l.rent_amount <= $8) \
         AND ($9::smallint IS NULL OR l.bedrooms >= $9) \
         AND ($10::float8 IS NULL OR ST_DWithin(l.location, ST_SetSRID(ST_MakePoint($11, $10), 4326)::geography, $12)) \
         ORDER BY l.created_at DESC LIMIT $13 OFFSET $14"
    );
    let rows = sqlx::query(&sql)
        .bind(is_en(&headers))
        .bind(viewer.map(|v| v.id))
        .bind(viewer.map(|v| v.role == Role::Admin).unwrap_or(false))
        .bind(q.area_id)
        .bind(q.property_type)
        .bind(q.tenant_type)
        .bind(q.min_rent)
        .bind(q.max_rent)
        .bind(q.bedrooms)
        .bind(near.map(|n| n.0))
        .bind(near.map(|n| n.1))
        .bind(near.map(|n| n.2).unwrap_or(0.0))
        .bind(per)
        .bind(offset)
        .fetch_all(&st.db)
        .await?;
    Ok(Json(paged(rows, page, per)?))
}

pub async fn get_one(
    State(st): State<AppState>,
    headers: HeaderMap,
    viewer: Option<AuthUser>,
    Path(id): Path<Uuid>,
) -> AppResult<Json<ListingOut>> {
    let l = fetch(&st.db, is_en(&headers), id, viewer.as_ref()).await?.ok_or_else(AppError::not_found)?;
    let is_owner = viewer.map(|v| v.id == l.owner_id).unwrap_or(false);
    let is_admin = viewer.map(|v| v.role == Role::Admin).unwrap_or(false);
    if l.status != ListingStatus::Approved && !is_owner && !is_admin {
        return Err(AppError::not_found());
    }
    if !is_owner && !is_admin {
        sqlx::query("UPDATE rent_listings SET view_count = view_count + 1 WHERE id = $1").bind(id).execute(&st.db).await?;
    }
    Ok(Json(l))
}

#[derive(Deserialize)]
pub struct EnquiryIn {
    message: Option<String>,
}

#[derive(Serialize)]
pub struct EnquiryOut {
    contact_phone: String,
}

pub async fn enquire(
    State(st): State<AppState>,
    CustomerUser(me): CustomerUser,
    Path(id): Path<Uuid>,
    Json(b): Json<EnquiryIn>,
) -> AppResult<(StatusCode, Json<EnquiryOut>)> {
    let mut tx = st.db.begin().await?;
    let (owner_id, title, phone, status): (Uuid, String, String, ListingStatus) =
        sqlx::query_as("SELECT owner_id, title, contact_phone, status FROM rent_listings WHERE id = $1")
            .bind(id)
            .fetch_optional(&mut *tx)
            .await?
            .ok_or_else(AppError::not_found)?;
    if status != ListingStatus::Approved {
        return Err(AppError::not_found());
    }
    if owner_id == me.id {
        return Err(AppError::bad("OWN_LISTING", "This is your own listing"));
    }
    sqlx::query(
        "INSERT INTO rent_enquiries (listing_id, customer_id, message) VALUES ($1, $2, $3) \
         ON CONFLICT (listing_id, customer_id) DO UPDATE SET message = COALESCE(EXCLUDED.message, rent_enquiries.message)",
    )
    .bind(id)
    .bind(me.id)
    .bind(non_empty(b.message))
    .execute(&mut *tx)
    .await?;
    notify::user(
        &mut tx,
        owner_id,
        &Msg::new(
            "rental.enquiry",
            "New enquiry for your home",
            format!("Someone is interested in \"{title}\". Open the listing to see who."),
            "আপনার বাসার জন্য নতুন আগ্রহী",
            format!("\"{title}\" নিয়ে একজন আগ্রহী। কে, তা দেখতে বিজ্ঞাপন খুলুন।"),
            json!({ "listing_id": id }),
        ),
    )
    .await?;
    tx.commit().await?;
    Ok((StatusCode::CREATED, Json(EnquiryOut { contact_phone: phone })))
}

// ---------- My listings (owner) ----------

#[derive(Deserialize)]
pub struct ListingIn {
    title: String,
    property_type: PropertyType,
    #[serde(default = "any_tenant")]
    tenant_type: TenantType,
    #[serde(default)]
    bedrooms: i16,
    #[serde(default)]
    bathrooms: i16,
    size_sqft: Option<i32>,
    rent_amount: Decimal,
    #[serde(default)]
    advance_amount: Decimal,
    available_from: NaiveDate,
    area_id: Uuid,
    address: String,
    location: LatLng,
    description: Option<String>,
    contact_phone: Option<String>,
    #[serde(default)]
    photo_urls: Vec<String>,
}

fn any_tenant() -> TenantType {
    TenantType::Any
}

struct ValidListing {
    title: String,
    address: String,
    contact_phone: Option<String>,
}

fn validate(b: &ListingIn) -> AppResult<ValidListing> {
    let title = required(&b.title, "title")?;
    let address = required(&b.address, "address")?;
    b.location.validate()?;
    if b.rent_amount <= Decimal::ZERO {
        return Err(AppError::bad("VALIDATION_ERROR", "Monthly rent must be more than 0"));
    }
    if b.advance_amount < Decimal::ZERO || b.bedrooms < 0 || b.bathrooms < 0 || b.size_sqft.map(|s| s < 0).unwrap_or(false) {
        return Err(AppError::bad("VALIDATION_ERROR", "Numbers cannot be negative"));
    }
    if b.photo_urls.len() > MAX_LISTING_PHOTOS {
        return Err(AppError::bad("VALIDATION_ERROR", format!("At most {MAX_LISTING_PHOTOS} photos")));
    }
    let contact_phone = match non_empty(b.contact_phone.clone()) {
        Some(p) => Some(normalize_phone(&p).ok_or_else(|| AppError::bad("INVALID_PHONE", "Contact phone is not a valid mobile number"))?),
        None => None,
    };
    Ok(ValidListing { title, address, contact_phone })
}

async fn set_photos(conn: &mut PgConnection, id: Uuid, urls: &[String]) -> AppResult<()> {
    sqlx::query("DELETE FROM rent_listing_photos WHERE listing_id = $1").bind(id).execute(&mut *conn).await?;
    for (i, url) in urls.iter().filter(|u| !u.trim().is_empty()).enumerate() {
        sqlx::query("INSERT INTO rent_listing_photos (listing_id, url, sort_order) VALUES ($1, $2, $3)")
            .bind(id)
            .bind(url.trim())
            .bind(i as i32)
            .execute(&mut *conn)
            .await?;
    }
    Ok(())
}

fn new_listing_msg(id: Uuid, title: &str, edited: bool) -> Msg {
    Msg::new(
        "rental.pending",
        if edited { "Rent listing edited — review again" } else { "New rent listing to review" },
        title.to_string(),
        if edited { "বাসা ভাড়ার বিজ্ঞাপন সম্পাদিত — আবার দেখুন" } else { "নতুন বাসা ভাড়ার বিজ্ঞাপন যাচাই করুন" },
        title.to_string(),
        json!({ "listing_id": id }),
    )
}

pub async fn create(
    State(st): State<AppState>,
    headers: HeaderMap,
    CustomerUser(me): CustomerUser,
    Json(b): Json<ListingIn>,
) -> AppResult<(StatusCode, Json<ListingOut>)> {
    let v = validate(&b)?;
    let mut tx = st.db.begin().await?;
    let id: Uuid = sqlx::query_scalar(
        "INSERT INTO rent_listings (owner_id, title, property_type, tenant_type, bedrooms, bathrooms, size_sqft, rent_amount, \
         advance_amount, available_from, area_id, address, location, description, contact_phone) \
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, ST_SetSRID(ST_MakePoint($13, $14), 4326)::geography, $15, \
         COALESCE($16, (SELECT phone FROM users WHERE id = $1))) RETURNING id",
    )
    .bind(me.id)
    .bind(&v.title)
    .bind(b.property_type)
    .bind(b.tenant_type)
    .bind(b.bedrooms)
    .bind(b.bathrooms)
    .bind(b.size_sqft)
    .bind(b.rent_amount)
    .bind(b.advance_amount)
    .bind(b.available_from)
    .bind(b.area_id)
    .bind(&v.address)
    .bind(b.location.lng)
    .bind(b.location.lat)
    .bind(non_empty(b.description))
    .bind(v.contact_phone)
    .fetch_one(&mut *tx)
    .await?;
    set_photos(&mut tx, id, &b.photo_urls).await?;
    notify::admins(&mut tx, me.id, &new_listing_msg(id, &v.title, false)).await?;
    tx.commit().await?;
    let out = fetch(&st.db, is_en(&headers), id, Some(&me)).await?.ok_or_else(AppError::not_found)?;
    Ok((StatusCode::CREATED, Json(out)))
}

#[derive(Deserialize)]
pub struct MineQuery {
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn mine(
    State(st): State<AppState>,
    headers: HeaderMap,
    CustomerUser(me): CustomerUser,
    Query(q): Query<MineQuery>,
) -> AppResult<Json<Paged<ListingOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let sql = format!(
        "SELECT {COLS}, COUNT(*) OVER() AS total {FROM} WHERE l.owner_id = $2 AND l.status <> 'archived' \
         ORDER BY l.created_at DESC LIMIT $4 OFFSET $5"
    );
    let rows = sqlx::query(&sql)
        .bind(is_en(&headers))
        .bind(me.id)
        .bind(false)
        .bind(per)
        .bind(offset)
        .fetch_all(&st.db)
        .await?;
    Ok(Json(paged(rows, page, per)?))
}

async fn own_status(conn: &mut PgConnection, id: Uuid, owner: Uuid) -> AppResult<ListingStatus> {
    sqlx::query_scalar("SELECT status FROM rent_listings WHERE id = $1 AND owner_id = $2 FOR UPDATE")
        .bind(id)
        .bind(owner)
        .fetch_optional(conn)
        .await?
        .ok_or_else(AppError::not_found)
}

/// Full update. Any edit sends the listing back to `pending` for the admin (UC-13).
pub async fn update(
    State(st): State<AppState>,
    headers: HeaderMap,
    CustomerUser(me): CustomerUser,
    Path(id): Path<Uuid>,
    Json(b): Json<ListingIn>,
) -> AppResult<Json<ListingOut>> {
    let v = validate(&b)?;
    let mut tx = st.db.begin().await?;
    let status = own_status(&mut tx, id, me.id).await?;
    if matches!(status, ListingStatus::Rented | ListingStatus::Archived) {
        return Err(AppError::conflict("LISTING_NOT_EDITABLE", "A rented or deleted listing cannot be edited"));
    }
    sqlx::query(
        "UPDATE rent_listings SET title = $2, property_type = $3, tenant_type = $4, bedrooms = $5, bathrooms = $6, \
         size_sqft = $7, rent_amount = $8, advance_amount = $9, available_from = $10, area_id = $11, address = $12, \
         location = ST_SetSRID(ST_MakePoint($13, $14), 4326)::geography, description = $15, \
         contact_phone = COALESCE($16, contact_phone), status = 'pending', rejection_reason = NULL, \
         reviewed_by = NULL, reviewed_at = NULL WHERE id = $1",
    )
    .bind(id)
    .bind(&v.title)
    .bind(b.property_type)
    .bind(b.tenant_type)
    .bind(b.bedrooms)
    .bind(b.bathrooms)
    .bind(b.size_sqft)
    .bind(b.rent_amount)
    .bind(b.advance_amount)
    .bind(b.available_from)
    .bind(b.area_id)
    .bind(&v.address)
    .bind(b.location.lng)
    .bind(b.location.lat)
    .bind(non_empty(b.description))
    .bind(v.contact_phone)
    .execute(&mut *tx)
    .await?;
    set_photos(&mut tx, id, &b.photo_urls).await?;
    notify::admins(&mut tx, me.id, &new_listing_msg(id, &v.title, true)).await?;
    tx.commit().await?;
    Ok(Json(fetch(&st.db, is_en(&headers), id, Some(&me)).await?.ok_or_else(AppError::not_found)?))
}

pub async fn mark_rented(
    State(st): State<AppState>,
    headers: HeaderMap,
    CustomerUser(me): CustomerUser,
    Path(id): Path<Uuid>,
) -> AppResult<Json<ListingOut>> {
    let mut tx = st.db.begin().await?;
    let status = own_status(&mut tx, id, me.id).await?;
    if status == ListingStatus::Archived {
        return Err(AppError::conflict("LISTING_NOT_EDITABLE", "This listing was deleted"));
    }
    sqlx::query("UPDATE rent_listings SET status = 'rented' WHERE id = $1").bind(id).execute(&mut *tx).await?;
    tx.commit().await?;
    Ok(Json(fetch(&st.db, is_en(&headers), id, Some(&me)).await?.ok_or_else(AppError::not_found)?))
}

pub async fn remove(State(st): State<AppState>, CustomerUser(me): CustomerUser, Path(id): Path<Uuid>) -> AppResult<StatusCode> {
    let mut tx = st.db.begin().await?;
    own_status(&mut tx, id, me.id).await?;
    sqlx::query("UPDATE rent_listings SET status = 'archived' WHERE id = $1").bind(id).execute(&mut *tx).await?;
    tx.commit().await?;
    Ok(StatusCode::NO_CONTENT)
}

#[derive(Serialize, FromRow)]
pub struct EnquiryRow {
    id: Uuid,
    customer_name: Option<String>,
    customer_phone: String,
    message: Option<String>,
    created_at: DateTime<Utc>,
}

pub async fn enquiries(
    State(st): State<AppState>,
    CustomerUser(me): CustomerUser,
    Path(id): Path<Uuid>,
) -> AppResult<Json<Vec<EnquiryRow>>> {
    let owns: bool = sqlx::query_scalar("SELECT EXISTS (SELECT 1 FROM rent_listings WHERE id = $1 AND owner_id = $2)")
        .bind(id)
        .bind(me.id)
        .fetch_one(&st.db)
        .await?;
    if !owns {
        return Err(AppError::not_found());
    }
    let rows = sqlx::query_as(
        "SELECT e.id, u.name AS customer_name, u.phone AS customer_phone, e.message, e.created_at \
         FROM rent_enquiries e JOIN users u ON u.id = e.customer_id WHERE e.listing_id = $1 ORDER BY e.created_at DESC",
    )
    .bind(id)
    .fetch_all(&st.db)
    .await?;
    Ok(Json(rows))
}
