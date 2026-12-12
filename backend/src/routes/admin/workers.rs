//! UC-11 worker management and UC-16 commission settlements.

use axum::{
    extract::{Path, Query, State},
    http::StatusCode,
    Json,
};
use chrono::NaiveDate;
use rust_decimal::Decimal;
use serde::{Deserialize, Serialize};
use serde_json::json;
use sqlx::{FromRow, PgConnection};
use uuid::Uuid;

use crate::{
    auth::AdminUser,
    error::{AppError, AppResult},
    models::{SettlementMethod, UserStatus},
    routes::worker::SettlementOut,
    services::{
        audit,
        notify::{self, Msg},
    },
    state::AppState,
    util::{non_empty, normalize_phone, page_params, paged, required, Paged},
};

#[derive(Serialize, FromRow)]
pub struct WorkerOut {
    id: Uuid,
    name: Option<String>,
    phone: String,
    photo_url: Option<String>,
    user_status: UserStatus,
    nid_number: Option<String>,
    nid_photo_url: Option<String>,
    address: Option<String>,
    home_area_id: Option<Uuid>,
    is_available: bool,
    is_active: bool,
    avg_rating: Decimal,
    rating_count: i32,
    completed_jobs: i32,
    notes: Option<String>,
    joined_at: NaiveDate,
    service_ids: Vec<Uuid>,
    #[serde(serialize_with = "crate::util::money")]
    due: Decimal,
}

const WORKER_COLS: &str = "w.user_id AS id, u.name, u.phone, u.photo_url, u.status AS user_status, w.nid_number, \
    w.nid_photo_url, w.address, w.home_area_id, w.is_available, w.is_active, w.avg_rating, w.rating_count, \
    w.completed_jobs, w.notes, w.joined_at, \
    ARRAY(SELECT ws.service_id FROM worker_skills ws WHERE ws.worker_id = w.user_id) AS service_ids, \
    COALESCE(wb.due, 0) AS due";

const WORKER_FROM: &str = "FROM workers w JOIN users u ON u.id = w.user_id \
    LEFT JOIN worker_balances wb ON wb.worker_id = w.user_id";

async fn fetch_worker(conn: &mut PgConnection, id: Uuid) -> AppResult<WorkerOut> {
    sqlx::query_as(&format!("SELECT {WORKER_COLS} {WORKER_FROM} WHERE w.user_id = $1"))
        .bind(id)
        .fetch_optional(conn)
        .await?
        .ok_or_else(AppError::not_found)
}

#[derive(Deserialize)]
pub struct WorkerQuery {
    q: Option<String>,
    service_id: Option<Uuid>,
    area_id: Option<Uuid>,
    active: Option<bool>,
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn list(
    State(st): State<AppState>,
    _a: AdminUser,
    Query(q): Query<WorkerQuery>,
) -> AppResult<Json<Paged<WorkerOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let sql = format!(
        "SELECT {WORKER_COLS}, COUNT(*) OVER() AS total {WORKER_FROM} \
         WHERE ($1::text IS NULL OR u.name ILIKE '%' || $1 || '%' OR u.phone LIKE '%' || $1 || '%' OR w.nid_number LIKE '%' || $1 || '%') \
         AND ($2::uuid IS NULL OR EXISTS (SELECT 1 FROM worker_skills x WHERE x.worker_id = w.user_id AND x.service_id = $2)) \
         AND ($3::uuid IS NULL OR w.home_area_id = $3) \
         AND ($4::bool IS NULL OR w.is_active = $4) \
         ORDER BY u.name NULLS LAST LIMIT $5 OFFSET $6"
    );
    let rows = sqlx::query(&sql)
        .bind(non_empty(q.q))
        .bind(q.service_id)
        .bind(q.area_id)
        .bind(q.active)
        .bind(per)
        .bind(offset)
        .fetch_all(&st.db)
        .await?;
    Ok(Json(paged(rows, page, per)?))
}

pub async fn get_one(State(st): State<AppState>, _a: AdminUser, Path(id): Path<Uuid>) -> AppResult<Json<WorkerOut>> {
    let mut conn = st.db.acquire().await?;
    Ok(Json(fetch_worker(&mut conn, id).await?))
}

async fn set_skills(conn: &mut PgConnection, worker_id: Uuid, service_ids: &[Uuid]) -> AppResult<()> {
    sqlx::query("DELETE FROM worker_skills WHERE worker_id = $1").bind(worker_id).execute(&mut *conn).await?;
    sqlx::query("INSERT INTO worker_skills (worker_id, service_id) SELECT $1, unnest($2::uuid[]) ON CONFLICT DO NOTHING")
        .bind(worker_id)
        .bind(service_ids)
        .execute(&mut *conn)
        .await?;
    Ok(())
}

#[derive(Deserialize)]
pub struct CreateWorker {
    phone: String,
    name: String,
    photo_url: Option<String>,
    nid_number: Option<String>,
    nid_photo_url: Option<String>,
    address: Option<String>,
    home_area_id: Option<Uuid>,
    #[serde(default)]
    service_ids: Vec<Uuid>,
    notes: Option<String>,
}

pub async fn create(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Json(b): Json<CreateWorker>,
) -> AppResult<(StatusCode, Json<WorkerOut>)> {
    let phone = normalize_phone(&b.phone)
        .ok_or_else(|| AppError::bad("INVALID_PHONE", "Enter a valid Bangladeshi mobile number"))?;
    let name = required(&b.name, "name")?;
    let mut tx = st.db.begin().await?;
    let exists: bool = sqlx::query_scalar("SELECT EXISTS (SELECT 1 FROM users WHERE phone = $1)")
        .bind(&phone)
        .fetch_one(&mut *tx)
        .await?;
    if exists {
        return Err(AppError::conflict(
            "PHONE_IN_USE",
            "This phone number already has an account. Each number can have only one role.",
        ));
    }
    let id: Uuid = sqlx::query_scalar("INSERT INTO users (phone, name, role, photo_url) VALUES ($1, $2, 'worker', $3) RETURNING id")
        .bind(&phone)
        .bind(&name)
        .bind(non_empty(b.photo_url))
        .fetch_one(&mut *tx)
        .await?;
    sqlx::query(
        "INSERT INTO workers (user_id, nid_number, nid_photo_url, address, home_area_id, notes) VALUES ($1, $2, $3, $4, $5, $6)",
    )
    .bind(id)
    .bind(non_empty(b.nid_number))
    .bind(non_empty(b.nid_photo_url))
    .bind(non_empty(b.address))
    .bind(b.home_area_id)
    .bind(non_empty(b.notes))
    .execute(&mut *tx)
    .await?;
    set_skills(&mut tx, id, &b.service_ids).await?;
    audit::log(&mut tx, a.id, "worker.created", "worker", id, None, Some(json!({ "phone": phone, "name": name }))).await?;
    let out = fetch_worker(&mut tx, id).await?;
    tx.commit().await?;
    Ok((StatusCode::CREATED, Json(out)))
}

#[derive(Deserialize)]
pub struct WorkerPatch {
    name: Option<String>,
    photo_url: Option<String>,
    nid_number: Option<String>,
    nid_photo_url: Option<String>,
    address: Option<String>,
    home_area_id: Option<Uuid>,
    notes: Option<String>,
    is_active: Option<bool>,
    service_ids: Option<Vec<Uuid>>,
}

pub async fn update(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<WorkerPatch>,
) -> AppResult<Json<WorkerOut>> {
    let mut tx = st.db.begin().await?;
    let before = fetch_worker(&mut tx, id).await?;
    sqlx::query("UPDATE users SET name = COALESCE($2, name), photo_url = COALESCE($3, photo_url) WHERE id = $1")
        .bind(id)
        .bind(non_empty(b.name))
        .bind(non_empty(b.photo_url))
        .execute(&mut *tx)
        .await?;
    sqlx::query(
        "UPDATE workers SET nid_number = COALESCE($2, nid_number), nid_photo_url = COALESCE($3, nid_photo_url), \
         address = COALESCE($4, address), home_area_id = COALESCE($5, home_area_id), notes = COALESCE($6, notes), \
         is_active = COALESCE($7, is_active) WHERE user_id = $1",
    )
    .bind(id)
    .bind(non_empty(b.nid_number))
    .bind(non_empty(b.nid_photo_url))
    .bind(non_empty(b.address))
    .bind(b.home_area_id)
    .bind(non_empty(b.notes))
    .bind(b.is_active)
    .execute(&mut *tx)
    .await?;
    if let Some(ids) = &b.service_ids {
        set_skills(&mut tx, id, ids).await?;
    }
    let after = fetch_worker(&mut tx, id).await?;
    audit::log(
        &mut tx,
        a.id,
        "worker.updated",
        "worker",
        id,
        Some(json!({ "is_active": before.is_active, "service_ids": before.service_ids })),
        Some(json!({ "is_active": after.is_active, "service_ids": after.service_ids })),
    )
    .await?;
    tx.commit().await?;
    Ok(Json(after))
}

#[derive(Serialize, FromRow)]
pub struct BalanceOut {
    worker_id: Uuid,
    #[serde(serialize_with = "crate::util::money")]
    commission_earned: Decimal,
    #[serde(serialize_with = "crate::util::money")]
    settled: Decimal,
    #[serde(serialize_with = "crate::util::money")]
    due: Decimal,
}

async fn balance_of(conn: &mut PgConnection, id: Uuid) -> AppResult<BalanceOut> {
    sqlx::query_as("SELECT worker_id, commission_earned, settled, due FROM worker_balances WHERE worker_id = $1")
        .bind(id)
        .fetch_optional(conn)
        .await?
        .ok_or_else(AppError::not_found)
}

#[derive(Serialize)]
pub struct BalanceWithHistory {
    #[serde(flatten)]
    balance: BalanceOut,
    settlements: Vec<SettlementOut>,
}

pub async fn balance(State(st): State<AppState>, _a: AdminUser, Path(id): Path<Uuid>) -> AppResult<Json<BalanceWithHistory>> {
    let mut conn = st.db.acquire().await?;
    let balance = balance_of(&mut conn, id).await?;
    let settlements = sqlx::query_as(
        "SELECT id, amount, method, reference, note, created_at FROM commission_settlements WHERE worker_id = $1 ORDER BY created_at DESC",
    )
    .bind(id)
    .fetch_all(&mut *conn)
    .await?;
    Ok(Json(BalanceWithHistory { balance, settlements }))
}

#[derive(Deserialize)]
pub struct SettlementIn {
    amount: Decimal,
    method: SettlementMethod,
    reference: Option<String>,
    note: Option<String>,
}

/// Settlements are append-only; a mistake is reversed with a negative `adjustment`.
pub async fn add_settlement(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<SettlementIn>,
) -> AppResult<(StatusCode, Json<BalanceOut>)> {
    if b.amount == Decimal::ZERO {
        return Err(AppError::bad("VALIDATION_ERROR", "amount cannot be zero"));
    }
    if b.amount < Decimal::ZERO && b.method != SettlementMethod::Adjustment {
        return Err(AppError::bad("VALIDATION_ERROR", "Negative amounts are only allowed with method 'adjustment'"));
    }
    let mut tx = st.db.begin().await?;
    let _ = balance_of(&mut tx, id).await?; // 404 if not a worker
    let sid: Uuid = sqlx::query_scalar(
        "INSERT INTO commission_settlements (worker_id, amount, method, reference, note, recorded_by) \
         VALUES ($1, $2, $3, $4, $5, $6) RETURNING id",
    )
    .bind(id)
    .bind(b.amount)
    .bind(b.method)
    .bind(non_empty(b.reference))
    .bind(non_empty(b.note))
    .bind(a.id)
    .fetch_one(&mut *tx)
    .await?;
    audit::log(&mut tx, a.id, "settlement.recorded", "commission_settlement", sid, None, Some(json!({ "worker_id": id, "amount": b.amount, "method": b.method }))).await?;
    notify::user(
        &mut tx,
        id,
        &Msg::new(
            "settlement.recorded",
            "Payment recorded",
            format!("The admin recorded your payment of ৳{}.", b.amount),
            "পেমেন্ট রেকর্ড হয়েছে",
            format!("অ্যাডমিন আপনার ৳{} পরিশোধ রেকর্ড করেছেন।", b.amount),
            json!({ "settlement_id": sid }),
        ),
    )
    .await?;
    let bal = balance_of(&mut tx, id).await?;
    tx.commit().await?;
    Ok((StatusCode::CREATED, Json(bal)))
}
