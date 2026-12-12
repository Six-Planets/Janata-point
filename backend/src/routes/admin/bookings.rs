//! UC-04 assignment and admin booking control.

use axum::{
    extract::{Path, Query, State},
    http::HeaderMap,
    Json,
};
use chrono::{DateTime, NaiveDate, Utc};
use rust_decimal::Decimal;
use serde::{Deserialize, Serialize};
use serde_json::Value;
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::AdminUser,
    error::{AppError, AppResult},
    models::{BookingStatus, PaymentStatus, Role},
    services::bookings::{self as svc, BookingOut, BookingRow},
    state::AppState,
    util::{is_en, non_empty, page_params, paged, Paged},
};

#[derive(Deserialize)]
pub struct AdminBookingQuery {
    status: Option<BookingStatus>,
    service_id: Option<Uuid>,
    worker_id: Option<Uuid>,
    from: Option<NaiveDate>,
    to: Option<NaiveDate>,
    /// Booking code or customer phone
    q: Option<String>,
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn list(
    State(st): State<AppState>,
    headers: HeaderMap,
    _a: AdminUser,
    Query(q): Query<AdminBookingQuery>,
) -> AppResult<Json<Paged<BookingOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let sql = format!(
        "SELECT {}, COUNT(*) OVER() AS total {} \
         WHERE ($2::booking_status IS NULL OR b.status = $2) \
         AND ($3::uuid IS NULL OR b.service_id = $3) \
         AND ($4::uuid IS NULL OR b.worker_id = $4) \
         AND ($5::date IS NULL OR b.created_at >= $5::date) \
         AND ($6::date IS NULL OR b.created_at < $6::date + 1) \
         AND ($7::text IS NULL OR b.code ILIKE '%' || $7 || '%' OR cu.phone LIKE '%' || $7 || '%') \
         ORDER BY b.created_at DESC LIMIT $8 OFFSET $9",
        svc::COLS,
        svc::FROM
    );
    let rows = sqlx::query(&sql)
        .bind(is_en(&headers))
        .bind(q.status)
        .bind(q.service_id)
        .bind(q.worker_id)
        .bind(q.from)
        .bind(q.to)
        .bind(non_empty(q.q))
        .bind(per)
        .bind(offset)
        .fetch_all(&st.db)
        .await?;
    Ok(Json(paged::<BookingRow>(rows, page, per)?.map(|r| r.into_out(Role::Admin))))
}

#[derive(Serialize, FromRow)]
pub struct AuditOut {
    actor_id: Option<Uuid>,
    action: String,
    before: Option<Value>,
    after: Option<Value>,
    created_at: DateTime<Utc>,
}

#[derive(Serialize)]
pub struct AdminBookingOut {
    #[serde(flatten)]
    booking: BookingOut,
    audit: Vec<AuditOut>,
}

async fn detail(st: &AppState, headers: &HeaderMap, id: Uuid) -> AppResult<AdminBookingOut> {
    let row = svc::fetch(&st.db, is_en(headers), id).await?.ok_or_else(AppError::not_found)?;
    let booking = svc::details(&st.db, row, Role::Admin).await?;
    let audit = sqlx::query_as(
        "SELECT actor_id, action, before, after, created_at FROM audit_log \
         WHERE entity = 'booking' AND entity_id = $1 ORDER BY id",
    )
    .bind(id.to_string())
    .fetch_all(&st.db)
    .await?;
    Ok(AdminBookingOut { booking, audit })
}

pub async fn get_one(
    State(st): State<AppState>,
    headers: HeaderMap,
    _a: AdminUser,
    Path(id): Path<Uuid>,
) -> AppResult<Json<AdminBookingOut>> {
    Ok(Json(detail(&st, &headers, id).await?))
}

#[derive(Serialize, FromRow)]
pub struct SuggestedWorker {
    id: Uuid,
    name: Option<String>,
    phone: String,
    photo_url: Option<String>,
    avg_rating: Decimal,
    rating_count: i32,
    is_available: bool,
    distance_m: Option<f64>,
    location_updated_at: Option<DateTime<Utc>>,
    open_jobs: i64,
}

/// Workers with the skill, active, sorted by distance then rating (DB doc §4).
pub async fn suggested_workers(
    State(st): State<AppState>,
    _a: AdminUser,
    Path(id): Path<Uuid>,
) -> AppResult<Json<Vec<SuggestedWorker>>> {
    let exists: bool = sqlx::query_scalar("SELECT EXISTS (SELECT 1 FROM bookings WHERE id = $1)")
        .bind(id)
        .fetch_one(&st.db)
        .await?;
    if !exists {
        return Err(AppError::not_found());
    }
    let rows = sqlx::query_as(
        "SELECT w.user_id AS id, u.name, u.phone, u.photo_url, w.avg_rating, w.rating_count, w.is_available, \
         ST_Distance(wl.location, b.location) AS distance_m, wl.updated_at AS location_updated_at, \
         (SELECT COUNT(*) FROM bookings x WHERE x.worker_id = w.user_id \
            AND x.status IN ('assigned','on_the_way','in_progress')) AS open_jobs \
         FROM bookings b \
         JOIN worker_skills ws ON ws.service_id = b.service_id \
         JOIN workers w ON w.user_id = ws.worker_id AND w.is_active \
         JOIN users u ON u.id = w.user_id AND u.status = 'active' \
         LEFT JOIN worker_locations wl ON wl.worker_id = w.user_id \
         WHERE b.id = $1 \
         ORDER BY w.is_available DESC, distance_m NULLS LAST, w.avg_rating DESC LIMIT 20",
    )
    .bind(id)
    .fetch_all(&st.db)
    .await?;
    Ok(Json(rows))
}

#[derive(Deserialize)]
pub struct AssignIn {
    worker_id: Uuid,
}

pub async fn assign(
    State(st): State<AppState>,
    headers: HeaderMap,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<AssignIn>,
) -> AppResult<Json<AdminBookingOut>> {
    svc::assign(&st, id, &a, b.worker_id).await?;
    Ok(Json(detail(&st, &headers, id).await?))
}

#[derive(Deserialize)]
pub struct AdminStatusIn {
    to: BookingStatus,
    note: Option<String>,
    /// Required when `to` is `completed`.
    final_amount: Option<Decimal>,
}

pub async fn set_status(
    State(st): State<AppState>,
    headers: HeaderMap,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<AdminStatusIn>,
) -> AppResult<Json<AdminBookingOut>> {
    match b.to {
        BookingStatus::Completed => {
            let amount = b
                .final_amount
                .ok_or_else(|| AppError::bad("VALIDATION_ERROR", "final_amount is required to complete a job"))?;
            svc::complete(&st, id, &a, amount).await?;
        }
        BookingStatus::Assigned => {
            return Err(AppError::bad("VALIDATION_ERROR", "Use POST /admin/bookings/{id}/assign to assign a worker"));
        }
        to => svc::transition(&st, id, &a, to, non_empty(b.note)).await?,
    }
    Ok(Json(detail(&st, &headers, id).await?))
}

#[derive(Deserialize)]
pub struct PaymentIn {
    final_amount: Option<Decimal>,
    payment_status: Option<PaymentStatus>,
}

pub async fn payment(
    State(st): State<AppState>,
    headers: HeaderMap,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<PaymentIn>,
) -> AppResult<Json<AdminBookingOut>> {
    svc::correct_payment(&st, id, &a, b.final_amount, b.payment_status).await?;
    Ok(Json(detail(&st, &headers, id).await?))
}
