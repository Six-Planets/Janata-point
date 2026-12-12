//! Worker app endpoints: UC-05, UC-07, UC-18.

use axum::{
    extract::{Path, Query, State},
    http::{HeaderMap, StatusCode},
    Json,
};
use chrono::{DateTime, NaiveDate, Utc};
use rust_decimal::Decimal;
use serde::{Deserialize, Serialize};
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::WorkerUser,
    error::{AppError, AppResult},
    models::{BookingStatus, Role, SettlementMethod},
    services::bookings::{self as svc, BookingOut, BookingRow},
    state::AppState,
    util::{is_en, non_empty, page_params, paged, Paged},
};

const LOCATION_MIN_INTERVAL_SECS: i64 = 10;

#[derive(Deserialize)]
pub struct JobsQuery {
    /// active | completed | cancelled (omit for all)
    status: Option<String>,
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn jobs(
    State(st): State<AppState>,
    headers: HeaderMap,
    WorkerUser(me): WorkerUser,
    Query(q): Query<JobsQuery>,
) -> AppResult<Json<Paged<BookingOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let sql = format!(
        "SELECT {}, COUNT(*) OVER() AS total {} WHERE b.worker_id = $2 AND ( \
           $3::text IS NULL \
           OR ($3 = 'active' AND b.status IN ('assigned','on_the_way','in_progress')) \
           OR ($3 = 'completed' AND b.status = 'completed') \
           OR ($3 = 'cancelled' AND b.status = 'cancelled')) \
         ORDER BY COALESCE(b.scheduled_for, b.created_at) DESC LIMIT $4 OFFSET $5",
        svc::COLS,
        svc::FROM
    );
    let rows = sqlx::query(&sql)
        .bind(is_en(&headers))
        .bind(me.id)
        .bind(non_empty(q.status))
        .bind(per)
        .bind(offset)
        .fetch_all(&st.db)
        .await?;
    Ok(Json(paged::<BookingRow>(rows, page, per)?.map(|r| r.into_out(Role::Worker))))
}

async fn my_job(st: &AppState, headers: &HeaderMap, me: Uuid, id: Uuid) -> AppResult<BookingOut> {
    let row = svc::fetch(&st.db, is_en(headers), id)
        .await?
        .filter(|r| r.worker_id == Some(me))
        .ok_or_else(AppError::not_found)?;
    svc::details(&st.db, row, Role::Worker).await
}

pub async fn job(
    State(st): State<AppState>,
    headers: HeaderMap,
    WorkerUser(me): WorkerUser,
    Path(id): Path<Uuid>,
) -> AppResult<Json<BookingOut>> {
    Ok(Json(my_job(&st, &headers, me.id, id).await?))
}

#[derive(Deserialize)]
pub struct StatusIn {
    to: BookingStatus,
}

pub async fn set_status(
    State(st): State<AppState>,
    headers: HeaderMap,
    WorkerUser(me): WorkerUser,
    Path(id): Path<Uuid>,
    Json(b): Json<StatusIn>,
) -> AppResult<Json<BookingOut>> {
    if !matches!(b.to, BookingStatus::OnTheWay | BookingStatus::InProgress) {
        return Err(AppError::bad("VALIDATION_ERROR", "Use on_the_way or in_progress (use /complete to finish)"));
    }
    svc::transition(&st, id, &me, b.to, None).await?;
    Ok(Json(my_job(&st, &headers, me.id, id).await?))
}

#[derive(Deserialize)]
pub struct CompleteIn {
    final_amount: Decimal,
}

pub async fn complete(
    State(st): State<AppState>,
    headers: HeaderMap,
    WorkerUser(me): WorkerUser,
    Path(id): Path<Uuid>,
    Json(b): Json<CompleteIn>,
) -> AppResult<Json<BookingOut>> {
    svc::complete(&st, id, &me, b.final_amount).await?;
    Ok(Json(my_job(&st, &headers, me.id, id).await?))
}

#[derive(Deserialize)]
pub struct LocationIn {
    lat: f64,
    lng: f64,
    accuracy_m: Option<f32>,
}

pub async fn location(
    State(st): State<AppState>,
    WorkerUser(me): WorkerUser,
    Json(b): Json<LocationIn>,
) -> AppResult<StatusCode> {
    crate::util::LatLng { lat: b.lat, lng: b.lng }.validate()?;
    let active: Vec<Uuid> = sqlx::query_scalar(
        "SELECT id FROM bookings WHERE worker_id = $1 AND status IN ('on_the_way','in_progress')",
    )
    .bind(me.id)
    .fetch_all(&st.db)
    .await?;
    if active.is_empty() {
        return Err(AppError::conflict("NO_ACTIVE_JOB", "Location is only shared during an active job"));
    }
    let last: Option<DateTime<Utc>> = sqlx::query_scalar("SELECT updated_at FROM worker_locations WHERE worker_id = $1")
        .bind(me.id)
        .fetch_optional(&st.db)
        .await?;
    if let Some(t) = last {
        if (Utc::now() - t).num_seconds() < LOCATION_MIN_INTERVAL_SECS {
            return Err(AppError::too_many("LOCATION_RATE_LIMITED", "Location sent too often"));
        }
    }
    let mut tx = st.db.begin().await?;
    sqlx::query(
        "INSERT INTO worker_locations (worker_id, location, accuracy_m, updated_at) \
         VALUES ($1, ST_SetSRID(ST_MakePoint($2, $3), 4326)::geography, $4, now()) \
         ON CONFLICT (worker_id) DO UPDATE SET location = EXCLUDED.location, accuracy_m = EXCLUDED.accuracy_m, updated_at = now()",
    )
    .bind(me.id)
    .bind(b.lng)
    .bind(b.lat)
    .bind(b.accuracy_m)
    .execute(&mut *tx)
    .await?;
    sqlx::query(
        "INSERT INTO location_pings (booking_id, worker_id, location) \
         SELECT unnest($1::uuid[]), $2, ST_SetSRID(ST_MakePoint($3, $4), 4326)::geography",
    )
    .bind(&active)
    .bind(me.id)
    .bind(b.lng)
    .bind(b.lat)
    .execute(&mut *tx)
    .await?;
    tx.commit().await?;
    Ok(StatusCode::NO_CONTENT)
}

#[derive(Deserialize)]
pub struct AvailabilityIn {
    is_available: bool,
}

pub async fn availability(
    State(st): State<AppState>,
    WorkerUser(me): WorkerUser,
    Json(b): Json<AvailabilityIn>,
) -> AppResult<StatusCode> {
    sqlx::query("UPDATE workers SET is_available = $2 WHERE user_id = $1")
        .bind(me.id)
        .bind(b.is_available)
        .execute(&st.db)
        .await?;
    Ok(StatusCode::NO_CONTENT)
}

#[derive(Deserialize)]
pub struct EarningsQuery {
    from: Option<NaiveDate>,
    to: Option<NaiveDate>,
}

#[derive(Serialize, FromRow)]
pub struct SettlementOut {
    pub id: Uuid,
    pub amount: Decimal,
    pub method: SettlementMethod,
    pub reference: Option<String>,
    pub note: Option<String>,
    pub created_at: DateTime<Utc>,
}

#[derive(Serialize)]
pub struct EarningsOut {
    jobs: i64,
    #[serde(serialize_with = "crate::util::money")]
    gross_collected: Decimal,
    #[serde(serialize_with = "crate::util::money")]
    commission: Decimal,
    #[serde(serialize_with = "crate::util::money")]
    net: Decimal,
    /// Commission still owed to the admin (all time).
    #[serde(serialize_with = "crate::util::money")]
    due: Decimal,
    settlements: Vec<SettlementOut>,
}

pub async fn earnings(
    State(st): State<AppState>,
    WorkerUser(me): WorkerUser,
    Query(q): Query<EarningsQuery>,
) -> AppResult<Json<EarningsOut>> {
    let (jobs, gross, commission): (i64, Decimal, Decimal) = sqlx::query_as(
        "SELECT COUNT(*), COALESCE(SUM(final_amount), 0)::numeric(12,2), COALESCE(SUM(commission_amount), 0)::numeric(12,2) FROM bookings \
         WHERE worker_id = $1 AND status = 'completed' \
         AND ($2::date IS NULL OR completed_at >= $2::date) AND ($3::date IS NULL OR completed_at < $3::date + 1)",
    )
    .bind(me.id)
    .bind(q.from)
    .bind(q.to)
    .fetch_one(&st.db)
    .await?;
    let due: Decimal = sqlx::query_scalar("SELECT due FROM worker_balances WHERE worker_id = $1")
        .bind(me.id)
        .fetch_optional(&st.db)
        .await?
        .unwrap_or(Decimal::ZERO);
    let settlements = sqlx::query_as(
        "SELECT id, amount, method, reference, note, created_at FROM commission_settlements \
         WHERE worker_id = $1 ORDER BY created_at DESC LIMIT 50",
    )
    .bind(me.id)
    .fetch_all(&st.db)
    .await?;
    Ok(Json(EarningsOut { jobs, gross_collected: gross, commission, net: gross - commission, due, settlements }))
}
