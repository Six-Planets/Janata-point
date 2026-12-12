//! Customer booking endpoints: UC-03, UC-06, UC-08, UC-09, UC-10.

use axum::{
    extract::{Path, Query, State},
    http::{HeaderMap, StatusCode},
    Json,
};
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use serde_json::json;
use uuid::Uuid;

use crate::{
    auth::CustomerUser,
    error::{AppError, AppResult},
    models::{BookingStatus, ComplaintType, Role},
    services::{
        bookings::{self as svc, BookingOut, BookingRow},
        notify::{self, Msg},
    },
    state::AppState,
    util::{is_en, non_empty, page_params, paged, required, LatLng, Paged},
};

const MAX_PHOTOS: usize = 3;

#[derive(Deserialize)]
pub struct CreateBooking {
    service_id: Uuid,
    area_id: Uuid,
    address: String,
    location: LatLng,
    scheduled_for: Option<DateTime<Utc>>,
    note: Option<String>,
    #[serde(default)]
    photo_urls: Vec<String>,
}

pub async fn create(
    State(st): State<AppState>,
    headers: HeaderMap,
    CustomerUser(me): CustomerUser,
    Json(b): Json<CreateBooking>,
) -> AppResult<(StatusCode, Json<BookingOut>)> {
    if b.photo_urls.len() > MAX_PHOTOS {
        return Err(AppError::bad("VALIDATION_ERROR", format!("At most {MAX_PHOTOS} photos")));
    }
    let (id, _code) = svc::create_booking(
        &st,
        me.id,
        svc::NewBooking {
            service_id: b.service_id,
            area_id: b.area_id,
            address: b.address,
            location: b.location,
            scheduled_for: b.scheduled_for,
            note: b.note,
            photo_urls: b.photo_urls,
        },
    )
    .await?;

    let row = svc::fetch(&st.db, is_en(&headers), id).await?.ok_or_else(AppError::not_found)?;
    Ok((StatusCode::CREATED, Json(svc::details(&st.db, row, Role::Customer).await?)))
}

#[derive(Deserialize)]
pub struct ListQuery {
    status: Option<BookingStatus>,
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn list(
    State(st): State<AppState>,
    headers: HeaderMap,
    CustomerUser(me): CustomerUser,
    Query(q): Query<ListQuery>,
) -> AppResult<Json<Paged<BookingOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let sql = format!(
        "SELECT {}, COUNT(*) OVER() AS total {} WHERE b.customer_id = $2 AND ($3::booking_status IS NULL OR b.status = $3) \
         ORDER BY b.created_at DESC LIMIT $4 OFFSET $5",
        svc::COLS,
        svc::FROM
    );
    let rows = sqlx::query(&sql)
        .bind(is_en(&headers))
        .bind(me.id)
        .bind(q.status)
        .bind(per)
        .bind(offset)
        .fetch_all(&st.db)
        .await?;
    Ok(Json(paged::<BookingRow>(rows, page, per)?.map(|r| r.into_out(Role::Customer))))
}

async fn mine(st: &AppState, headers: &HeaderMap, me: Uuid, id: Uuid) -> AppResult<BookingRow> {
    svc::fetch(&st.db, is_en(headers), id)
        .await?
        .filter(|r| r.customer_id == me)
        .ok_or_else(AppError::not_found)
}

pub async fn get_one(
    State(st): State<AppState>,
    headers: HeaderMap,
    CustomerUser(me): CustomerUser,
    Path(id): Path<Uuid>,
) -> AppResult<Json<BookingOut>> {
    let row = mine(&st, &headers, me.id, id).await?;
    Ok(Json(svc::details(&st.db, row, Role::Customer).await?))
}

#[derive(Deserialize)]
pub struct CancelIn {
    reason: Option<String>,
}

pub async fn cancel(
    State(st): State<AppState>,
    headers: HeaderMap,
    CustomerUser(me): CustomerUser,
    Path(id): Path<Uuid>,
    Json(b): Json<CancelIn>,
) -> AppResult<Json<BookingOut>> {
    svc::transition(&st, id, &me, BookingStatus::Cancelled, non_empty(b.reason)).await?;
    let row = mine(&st, &headers, me.id, id).await?;
    Ok(Json(svc::details(&st.db, row, Role::Customer).await?))
}

#[derive(Serialize)]
pub struct WorkerLocation {
    lat: f64,
    lng: f64,
    updated_at: DateTime<Utc>,
}

#[derive(Serialize)]
pub struct TrackingOut {
    status: BookingStatus,
    worker_location: Option<WorkerLocation>,
}

pub async fn tracking(
    State(st): State<AppState>,
    CustomerUser(me): CustomerUser,
    Path(id): Path<Uuid>,
) -> AppResult<Json<TrackingOut>> {
    let row: (BookingStatus, Option<f64>, Option<f64>, Option<DateTime<Utc>>) = sqlx::query_as(
        "SELECT b.status, ST_Y(wl.location::geometry), ST_X(wl.location::geometry), wl.updated_at \
         FROM bookings b LEFT JOIN worker_locations wl ON wl.worker_id = b.worker_id \
         WHERE b.id = $1 AND b.customer_id = $2",
    )
    .bind(id)
    .bind(me.id)
    .fetch_optional(&st.db)
    .await?
    .ok_or_else(AppError::not_found)?;
    let (status, lat, lng, updated_at) = row;
    let tracking_on = matches!(status, BookingStatus::OnTheWay | BookingStatus::InProgress);
    let worker_location = match (tracking_on, lat, lng, updated_at) {
        (true, Some(lat), Some(lng), Some(updated_at)) => Some(WorkerLocation { lat, lng, updated_at }),
        _ => None,
    };
    Ok(Json(TrackingOut { status, worker_location }))
}

// ---------- Reviews (UC-09) ----------

#[derive(Deserialize)]
pub struct ReviewIn {
    rating: i16,
    comment: Option<String>,
}

#[derive(Serialize, sqlx::FromRow)]
pub struct MyReview {
    id: Uuid,
    rating: i16,
    comment: Option<String>,
    created_at: DateTime<Utc>,
    updated_at: DateTime<Utc>,
}

const REVIEW_EDIT_DAYS: i64 = 7;

fn check_rating(r: i16) -> AppResult<()> {
    if (1..=5).contains(&r) {
        Ok(())
    } else {
        Err(AppError::bad("VALIDATION_ERROR", "rating must be 1 to 5"))
    }
}

pub async fn create_review(
    State(st): State<AppState>,
    CustomerUser(me): CustomerUser,
    Path(id): Path<Uuid>,
    Json(b): Json<ReviewIn>,
) -> AppResult<(StatusCode, Json<MyReview>)> {
    check_rating(b.rating)?;
    let mut tx = st.db.begin().await?;
    let (status, worker_id, service_id): (BookingStatus, Option<Uuid>, Uuid) =
        sqlx::query_as("SELECT status, worker_id, service_id FROM bookings WHERE id = $1 AND customer_id = $2")
            .bind(id)
            .bind(me.id)
            .fetch_optional(&mut *tx)
            .await?
            .ok_or_else(AppError::not_found)?;
    let worker_id = match (status, worker_id) {
        (BookingStatus::Completed, Some(w)) => w,
        _ => return Err(AppError::conflict("BOOKING_NOT_COMPLETED", "You can rate only after the job is completed")),
    };
    let review: MyReview = sqlx::query_as(
        "INSERT INTO reviews (booking_id, customer_id, worker_id, service_id, rating, comment) \
         VALUES ($1, $2, $3, $4, $5, $6) ON CONFLICT (booking_id) DO NOTHING \
         RETURNING id, rating, comment, created_at, updated_at",
    )
    .bind(id)
    .bind(me.id)
    .bind(worker_id)
    .bind(service_id)
    .bind(b.rating)
    .bind(non_empty(b.comment))
    .fetch_optional(&mut *tx)
    .await?
    .ok_or_else(|| AppError::conflict("REVIEW_EXISTS", "You already rated this job"))?;
    svc::recalc_ratings(&mut tx, worker_id, service_id).await?;
    tx.commit().await?;
    Ok((StatusCode::CREATED, Json(review)))
}

pub async fn update_review(
    State(st): State<AppState>,
    CustomerUser(me): CustomerUser,
    Path(id): Path<Uuid>,
    Json(b): Json<ReviewIn>,
) -> AppResult<Json<MyReview>> {
    check_rating(b.rating)?;
    let mut tx = st.db.begin().await?;
    let (review_id, created_at, worker_id, service_id): (Uuid, DateTime<Utc>, Uuid, Uuid) = sqlx::query_as(
        "SELECT id, created_at, worker_id, service_id FROM reviews WHERE booking_id = $1 AND customer_id = $2 FOR UPDATE",
    )
    .bind(id)
    .bind(me.id)
    .fetch_optional(&mut *tx)
    .await?
    .ok_or_else(AppError::not_found)?;
    if Utc::now() - created_at > chrono::Duration::days(REVIEW_EDIT_DAYS) {
        return Err(AppError::conflict("REVIEW_WINDOW_CLOSED", "Reviews can be edited for 7 days only"));
    }
    let review: MyReview = sqlx::query_as(
        "UPDATE reviews SET rating = $2, comment = $3 WHERE id = $1 RETURNING id, rating, comment, created_at, updated_at",
    )
    .bind(review_id)
    .bind(b.rating)
    .bind(non_empty(b.comment))
    .fetch_one(&mut *tx)
    .await?;
    svc::recalc_ratings(&mut tx, worker_id, service_id).await?;
    tx.commit().await?;
    Ok(Json(review))
}

// ---------- Complaints (UC-10) ----------

#[derive(Deserialize)]
pub struct ComplaintIn {
    #[serde(rename = "type")]
    kind: ComplaintType,
    description: String,
    #[serde(default)]
    photo_urls: Vec<String>,
}

#[derive(Serialize)]
pub struct Created {
    id: Uuid,
}

pub async fn create_complaint(
    State(st): State<AppState>,
    CustomerUser(me): CustomerUser,
    Path(id): Path<Uuid>,
    Json(b): Json<ComplaintIn>,
) -> AppResult<(StatusCode, Json<Created>)> {
    let description = required(&b.description, "description")?;
    if b.photo_urls.len() > MAX_PHOTOS {
        return Err(AppError::bad("VALIDATION_ERROR", format!("At most {MAX_PHOTOS} photos")));
    }
    let mut tx = st.db.begin().await?;
    let code: String = sqlx::query_scalar("SELECT code FROM bookings WHERE id = $1 AND customer_id = $2")
        .bind(id)
        .bind(me.id)
        .fetch_optional(&mut *tx)
        .await?
        .ok_or_else(AppError::not_found)?;
    let complaint_id: Uuid = sqlx::query_scalar(
        "INSERT INTO complaints (booking_id, customer_id, type, description, photo_urls) VALUES ($1, $2, $3, $4, $5) RETURNING id",
    )
    .bind(id)
    .bind(me.id)
    .bind(b.kind)
    .bind(&description)
    .bind(&b.photo_urls)
    .fetch_one(&mut *tx)
    .await?;
    notify::admins(
        &mut tx,
        me.id,
        &Msg::new(
            "complaint.created",
            format!("New complaint on {code}"),
            description.clone(),
            format!("{code} বুকিংয়ে নতুন অভিযোগ"),
            description,
            json!({ "complaint_id": complaint_id, "booking_id": id }),
        ),
    )
    .await?;
    tx.commit().await?;
    Ok((StatusCode::CREATED, Json(Created { id: complaint_id })))
}
