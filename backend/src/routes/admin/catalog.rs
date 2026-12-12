//! UC-12: admin CRUD for categories, services and areas (raw bilingual fields).

use axum::{
    extract::{Path, Query, State},
    http::StatusCode,
    Json,
};
use chrono::{DateTime, Utc};
use rust_decimal::Decimal;
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::AdminUser,
    error::{AppError, AppResult},
    models::{CommissionType, PriceType},
    services::audit,
    state::AppState,
    util::{non_empty, required},
};

// ---------- Categories ----------

#[derive(Serialize, FromRow)]
pub struct Category {
    id: Uuid,
    slug: String,
    name_bn: String,
    name_en: String,
    icon_url: Option<String>,
    commission_type: CommissionType,
    commission_value: Decimal,
    is_active: bool,
    sort_order: i32,
    created_at: DateTime<Utc>,
    updated_at: DateTime<Utc>,
}

const CATEGORY_COLS: &str =
    "id, slug, name_bn, name_en, icon_url, commission_type, commission_value, is_active, sort_order, created_at, updated_at";

pub async fn list_categories(State(st): State<AppState>, _a: AdminUser) -> AppResult<Json<Vec<Category>>> {
    let rows = sqlx::query_as(&format!("SELECT {CATEGORY_COLS} FROM service_categories ORDER BY sort_order, name_en"))
        .fetch_all(&st.db)
        .await?;
    Ok(Json(rows))
}

fn check_commission(kind: Option<CommissionType>, value: Option<Decimal>) -> AppResult<()> {
    if let Some(v) = value {
        if v < Decimal::ZERO || (kind == Some(CommissionType::Percent) && v > Decimal::from(100)) {
            return Err(AppError::bad("VALIDATION_ERROR", "commission_value must be 0-100 for percent, or >= 0 for flat"));
        }
    }
    Ok(())
}

#[derive(Deserialize)]
pub struct CategoryIn {
    slug: String,
    name_bn: String,
    name_en: String,
    icon_url: Option<String>,
    commission_type: CommissionType,
    commission_value: Decimal,
    #[serde(default)]
    sort_order: i32,
}

pub async fn create_category(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Json(b): Json<CategoryIn>,
) -> AppResult<(StatusCode, Json<Category>)> {
    check_commission(Some(b.commission_type), Some(b.commission_value))?;
    let mut tx = st.db.begin().await?;
    let row: Category = sqlx::query_as(&format!(
        "INSERT INTO service_categories (slug, name_bn, name_en, icon_url, commission_type, commission_value, sort_order) \
         VALUES ($1, $2, $3, $4, $5, $6, $7) RETURNING {CATEGORY_COLS}"
    ))
    .bind(required(&b.slug, "slug")?.to_lowercase())
    .bind(required(&b.name_bn, "name_bn")?)
    .bind(required(&b.name_en, "name_en")?)
    .bind(non_empty(b.icon_url))
    .bind(b.commission_type)
    .bind(b.commission_value)
    .bind(b.sort_order)
    .fetch_one(&mut *tx)
    .await?;
    audit::log(&mut tx, a.id, "category.created", "service_category", row.id, None, Some(json!({ "slug": row.slug }))).await?;
    tx.commit().await?;
    Ok((StatusCode::CREATED, Json(row)))
}

#[derive(Deserialize)]
pub struct CategoryPatch {
    name_bn: Option<String>,
    name_en: Option<String>,
    icon_url: Option<String>,
    commission_type: Option<CommissionType>,
    commission_value: Option<Decimal>,
    is_active: Option<bool>,
    sort_order: Option<i32>,
}

pub async fn update_category(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<CategoryPatch>,
) -> AppResult<Json<Category>> {
    check_commission(b.commission_type, b.commission_value)?;
    let mut tx = st.db.begin().await?;
    let row: Category = sqlx::query_as(&format!(
        "UPDATE service_categories SET name_bn = COALESCE($2, name_bn), name_en = COALESCE($3, name_en), \
         icon_url = COALESCE($4, icon_url), commission_type = COALESCE($5, commission_type), \
         commission_value = COALESCE($6, commission_value), is_active = COALESCE($7, is_active), \
         sort_order = COALESCE($8, sort_order) WHERE id = $1 RETURNING {CATEGORY_COLS}"
    ))
    .bind(id)
    .bind(non_empty(b.name_bn))
    .bind(non_empty(b.name_en))
    .bind(non_empty(b.icon_url))
    .bind(b.commission_type)
    .bind(b.commission_value)
    .bind(b.is_active)
    .bind(b.sort_order)
    .fetch_optional(&mut *tx)
    .await?
    .ok_or_else(AppError::not_found)?;
    audit::log(
        &mut tx,
        a.id,
        "category.updated",
        "service_category",
        id,
        None,
        Some(json!({ "commission_type": row.commission_type, "commission_value": row.commission_value, "is_active": row.is_active })),
    )
    .await?;
    tx.commit().await?;
    Ok(Json(row))
}

// ---------- Services ----------

#[derive(Serialize, FromRow)]
pub struct Service {
    id: Uuid,
    category_id: Uuid,
    name_bn: String,
    name_en: String,
    description_bn: Option<String>,
    description_en: Option<String>,
    included_bn: Vec<String>,
    included_en: Vec<String>,
    price_type: PriceType,
    price_min: Decimal,
    price_max: Option<Decimal>,
    price_unit_bn: Option<String>,
    price_unit_en: Option<String>,
    image_url: Option<String>,
    avg_rating: Decimal,
    rating_count: i32,
    is_active: bool,
    sort_order: i32,
    created_at: DateTime<Utc>,
    updated_at: DateTime<Utc>,
}

const SERVICE_COLS: &str = "id, category_id, name_bn, name_en, description_bn, description_en, included_bn, included_en, \
    price_type, price_min, price_max, price_unit_bn, price_unit_en, image_url, avg_rating, rating_count, is_active, sort_order, \
    created_at, updated_at";

#[derive(Deserialize)]
pub struct ServiceListQuery {
    category_id: Option<Uuid>,
}

pub async fn list_services(
    State(st): State<AppState>,
    _a: AdminUser,
    Query(q): Query<ServiceListQuery>,
) -> AppResult<Json<Vec<Service>>> {
    let rows = sqlx::query_as(&format!(
        "SELECT {SERVICE_COLS} FROM services WHERE ($1::uuid IS NULL OR category_id = $1) ORDER BY sort_order, name_en"
    ))
    .bind(q.category_id)
    .fetch_all(&st.db)
    .await?;
    Ok(Json(rows))
}

fn check_price(kind: PriceType, min: Decimal, max: Option<Decimal>) -> AppResult<()> {
    if min < Decimal::ZERO {
        return Err(AppError::bad("VALIDATION_ERROR", "price_min cannot be negative"));
    }
    if kind == PriceType::Range && !matches!(max, Some(m) if m >= min) {
        return Err(AppError::bad("VALIDATION_ERROR", "range price needs price_max >= price_min"));
    }
    Ok(())
}

#[derive(Deserialize)]
pub struct ServiceIn {
    category_id: Uuid,
    name_bn: String,
    name_en: String,
    description_bn: Option<String>,
    description_en: Option<String>,
    #[serde(default)]
    included_bn: Vec<String>,
    #[serde(default)]
    included_en: Vec<String>,
    price_type: PriceType,
    price_min: Decimal,
    price_max: Option<Decimal>,
    price_unit_bn: Option<String>,
    price_unit_en: Option<String>,
    image_url: Option<String>,
    #[serde(default)]
    sort_order: i32,
}

pub async fn create_service(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Json(b): Json<ServiceIn>,
) -> AppResult<(StatusCode, Json<Service>)> {
    check_price(b.price_type, b.price_min, b.price_max)?;
    let price_max = if b.price_type == PriceType::Range { b.price_max } else { None };
    let mut tx = st.db.begin().await?;
    let row: Service = sqlx::query_as(&format!(
        "INSERT INTO services (category_id, name_bn, name_en, description_bn, description_en, included_bn, included_en, \
         price_type, price_min, price_max, price_unit_bn, price_unit_en, image_url, sort_order) \
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14) RETURNING {SERVICE_COLS}"
    ))
    .bind(b.category_id)
    .bind(required(&b.name_bn, "name_bn")?)
    .bind(required(&b.name_en, "name_en")?)
    .bind(non_empty(b.description_bn))
    .bind(non_empty(b.description_en))
    .bind(&b.included_bn)
    .bind(&b.included_en)
    .bind(b.price_type)
    .bind(b.price_min)
    .bind(price_max)
    .bind(non_empty(b.price_unit_bn))
    .bind(non_empty(b.price_unit_en))
    .bind(non_empty(b.image_url))
    .bind(b.sort_order)
    .fetch_one(&mut *tx)
    .await?;
    audit::log(&mut tx, a.id, "service.created", "service", row.id, None, Some(json!({ "name_en": row.name_en }))).await?;
    tx.commit().await?;
    Ok((StatusCode::CREATED, Json(row)))
}

#[derive(Deserialize)]
pub struct ServicePatch {
    category_id: Option<Uuid>,
    name_bn: Option<String>,
    name_en: Option<String>,
    description_bn: Option<String>,
    description_en: Option<String>,
    included_bn: Option<Vec<String>>,
    included_en: Option<Vec<String>>,
    price_type: Option<PriceType>,
    price_min: Option<Decimal>,
    price_max: Option<Decimal>,
    price_unit_bn: Option<String>,
    price_unit_en: Option<String>,
    image_url: Option<String>,
    is_active: Option<bool>,
    sort_order: Option<i32>,
}

pub async fn update_service(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<ServicePatch>,
) -> AppResult<Json<Service>> {
    let mut tx = st.db.begin().await?;
    let before: (PriceType, Decimal, Option<Decimal>) =
        sqlx::query_as("SELECT price_type, price_min, price_max FROM services WHERE id = $1 FOR UPDATE")
            .bind(id)
            .fetch_optional(&mut *tx)
            .await?
            .ok_or_else(AppError::not_found)?;
    let kind = b.price_type.unwrap_or(before.0);
    let min = b.price_min.unwrap_or(before.1);
    let max = if kind == PriceType::Range { b.price_max.or(before.2) } else { None };
    check_price(kind, min, max)?;

    let row: Service = sqlx::query_as(&format!(
        "UPDATE services SET category_id = COALESCE($2, category_id), name_bn = COALESCE($3, name_bn), \
         name_en = COALESCE($4, name_en), description_bn = COALESCE($5, description_bn), \
         description_en = COALESCE($6, description_en), included_bn = COALESCE($7, included_bn), \
         included_en = COALESCE($8, included_en), price_type = $9, price_min = $10, price_max = $11, \
         price_unit_bn = COALESCE($12, price_unit_bn), price_unit_en = COALESCE($13, price_unit_en), \
         image_url = COALESCE($14, image_url), is_active = COALESCE($15, is_active), sort_order = COALESCE($16, sort_order) \
         WHERE id = $1 RETURNING {SERVICE_COLS}"
    ))
    .bind(id)
    .bind(b.category_id)
    .bind(non_empty(b.name_bn))
    .bind(non_empty(b.name_en))
    .bind(non_empty(b.description_bn))
    .bind(non_empty(b.description_en))
    .bind(b.included_bn)
    .bind(b.included_en)
    .bind(kind)
    .bind(min)
    .bind(max)
    .bind(non_empty(b.price_unit_bn))
    .bind(non_empty(b.price_unit_en))
    .bind(non_empty(b.image_url))
    .bind(b.is_active)
    .bind(b.sort_order)
    .fetch_one(&mut *tx)
    .await?;
    audit::log(
        &mut tx,
        a.id,
        "service.updated",
        "service",
        id,
        Some(json!({ "price_type": before.0, "price_min": before.1, "price_max": before.2 })),
        Some(json!({ "price_type": row.price_type, "price_min": row.price_min, "price_max": row.price_max, "is_active": row.is_active })),
    )
    .await?;
    tx.commit().await?;
    Ok(Json(row))
}

// ---------- Areas ----------

#[derive(Serialize, FromRow)]
pub struct Area {
    id: Uuid,
    name_bn: String,
    name_en: String,
    /// GeoJSON Polygon, or null when the area has no boundary.
    boundary: Option<Value>,
    is_active: bool,
    sort_order: i32,
}

const AREA_COLS: &str = "id, name_bn, name_en, ST_AsGeoJSON(boundary)::json AS boundary, is_active, sort_order";

pub async fn list_areas(State(st): State<AppState>, _a: AdminUser) -> AppResult<Json<Vec<Area>>> {
    let rows = sqlx::query_as(&format!("SELECT {AREA_COLS} FROM areas ORDER BY sort_order, name_en"))
        .fetch_all(&st.db)
        .await?;
    Ok(Json(rows))
}

#[derive(Deserialize)]
pub struct AreaIn {
    name_bn: String,
    name_en: String,
    /// Optional GeoJSON Polygon (lng/lat). Bookings outside it are refused.
    boundary: Option<Value>,
    #[serde(default)]
    sort_order: i32,
}

pub async fn create_area(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Json(b): Json<AreaIn>,
) -> AppResult<(StatusCode, Json<Area>)> {
    let mut tx = st.db.begin().await?;
    let row: Area = sqlx::query_as(&format!(
        "INSERT INTO areas (name_bn, name_en, boundary, sort_order) \
         VALUES ($1, $2, ST_SetSRID(ST_GeomFromGeoJSON($3::text), 4326)::geography, $4) RETURNING {AREA_COLS}"
    ))
    .bind(required(&b.name_bn, "name_bn")?)
    .bind(required(&b.name_en, "name_en")?)
    .bind(b.boundary.map(|v| v.to_string()))
    .bind(b.sort_order)
    .fetch_one(&mut *tx)
    .await?;
    audit::log(&mut tx, a.id, "area.created", "area", row.id, None, Some(json!({ "name_en": row.name_en }))).await?;
    tx.commit().await?;
    Ok((StatusCode::CREATED, Json(row)))
}

#[derive(Deserialize)]
pub struct AreaPatch {
    name_bn: Option<String>,
    name_en: Option<String>,
    boundary: Option<Value>,
    #[serde(default)]
    clear_boundary: bool,
    is_active: Option<bool>,
    sort_order: Option<i32>,
}

pub async fn update_area(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<AreaPatch>,
) -> AppResult<Json<Area>> {
    let mut tx = st.db.begin().await?;
    let row: Area = sqlx::query_as(&format!(
        "UPDATE areas SET name_bn = COALESCE($2, name_bn), name_en = COALESCE($3, name_en), \
         boundary = CASE WHEN $4 THEN NULL \
                         WHEN $5::text IS NOT NULL THEN ST_SetSRID(ST_GeomFromGeoJSON($5::text), 4326)::geography \
                         ELSE boundary END, \
         is_active = COALESCE($6, is_active), sort_order = COALESCE($7, sort_order) \
         WHERE id = $1 RETURNING {AREA_COLS}"
    ))
    .bind(id)
    .bind(non_empty(b.name_bn))
    .bind(non_empty(b.name_en))
    .bind(b.clear_boundary)
    .bind(b.boundary.map(|v| v.to_string()))
    .bind(b.is_active)
    .bind(b.sort_order)
    .fetch_optional(&mut *tx)
    .await?
    .ok_or_else(AppError::not_found)?;
    audit::log(&mut tx, a.id, "area.updated", "area", id, None, Some(json!({ "is_active": row.is_active }))).await?;
    tx.commit().await?;
    Ok(Json(row))
}
