//! Admin: complaints (UC-10), review moderation (UC-09) and user blocking.

use axum::{
    extract::{Path, Query, State},
    Json,
};
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use serde_json::json;
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::AdminUser,
    error::{AppError, AppResult},
    models::{ComplaintStatus, ComplaintType, Role, User, UserStatus, USER_COLS},
    services::{
        audit,
        bookings::recalc_ratings,
        notify::{self, Msg},
    },
    state::AppState,
    util::{non_empty, page_params, paged, Paged},
};

// ---------- Complaints ----------

#[derive(Serialize, FromRow)]
pub struct ComplaintOut {
    id: Uuid,
    booking_id: Uuid,
    booking_code: String,
    customer_id: Uuid,
    customer_name: Option<String>,
    customer_phone: String,
    worker_id: Option<Uuid>,
    #[serde(rename = "type")]
    kind: ComplaintType,
    description: String,
    photo_urls: Vec<String>,
    status: ComplaintStatus,
    resolution_note: Option<String>,
    resolved_at: Option<DateTime<Utc>>,
    created_at: DateTime<Utc>,
}

const COMPLAINT_SELECT: &str = "SELECT c.id, c.booking_id, b.code AS booking_code, c.customer_id, u.name AS customer_name, \
    u.phone AS customer_phone, b.worker_id, c.type AS kind, c.description, c.photo_urls, c.status, c.resolution_note, \
    c.resolved_at, c.created_at";
const COMPLAINT_FROM: &str = "FROM complaints c JOIN bookings b ON b.id = c.booking_id JOIN users u ON u.id = c.customer_id";

#[derive(Deserialize)]
pub struct ComplaintQuery {
    status: Option<ComplaintStatus>,
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn list_complaints(
    State(st): State<AppState>,
    _a: AdminUser,
    Query(q): Query<ComplaintQuery>,
) -> AppResult<Json<Paged<ComplaintOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let sql = format!(
        "{COMPLAINT_SELECT}, COUNT(*) OVER() AS total {COMPLAINT_FROM} \
         WHERE ($1::complaint_status IS NULL OR c.status = $1) ORDER BY c.created_at DESC LIMIT $2 OFFSET $3"
    );
    let rows = sqlx::query(&sql).bind(q.status).bind(per).bind(offset).fetch_all(&st.db).await?;
    Ok(Json(paged(rows, page, per)?))
}

#[derive(Deserialize)]
pub struct ComplaintPatch {
    status: ComplaintStatus,
    resolution_note: Option<String>,
}

pub async fn update_complaint(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<ComplaintPatch>,
) -> AppResult<Json<ComplaintOut>> {
    let note = non_empty(b.resolution_note);
    let closing = matches!(b.status, ComplaintStatus::Resolved | ComplaintStatus::Rejected);
    if closing && note.is_none() {
        return Err(AppError::bad("VALIDATION_ERROR", "resolution_note is required to resolve or reject"));
    }
    let mut tx = st.db.begin().await?;
    let (before, customer_id): (ComplaintStatus, Uuid) =
        sqlx::query_as("SELECT status, customer_id FROM complaints WHERE id = $1 FOR UPDATE")
            .bind(id)
            .fetch_optional(&mut *tx)
            .await?
            .ok_or_else(AppError::not_found)?;
    sqlx::query(
        "UPDATE complaints SET status = $2, resolution_note = COALESCE($3, resolution_note), \
         resolved_by = CASE WHEN $4 THEN $5 ELSE NULL END, resolved_at = CASE WHEN $4 THEN now() ELSE NULL END WHERE id = $1",
    )
    .bind(id)
    .bind(b.status)
    .bind(&note)
    .bind(closing)
    .bind(a.id)
    .execute(&mut *tx)
    .await?;
    audit::log(&mut tx, a.id, "complaint.updated", "complaint", id, Some(json!({ "status": before })), Some(json!({ "status": b.status, "note": note }))).await?;
    let status_en = match b.status {
        ComplaintStatus::Open => "open",
        ComplaintStatus::InProgress => "being handled",
        ComplaintStatus::Resolved => "resolved",
        ComplaintStatus::Rejected => "closed",
    };
    let status_bn = match b.status {
        ComplaintStatus::Open => "à¦–à§‹à¦²à¦¾",
        ComplaintStatus::InProgress => "à¦ªà§à¦°à¦•à§à¦°à¦¿à¦¯à¦¼à¦¾à¦§à§€à¦¨",
        ComplaintStatus::Resolved => "à¦¸à¦®à¦¾à¦§à¦¾à¦¨ à¦¹à¦¯à¦¼à§‡à¦›à§‡",
        ComplaintStatus::Rejected => "à¦¬à¦¨à§à¦§ à¦•à¦°à¦¾ à¦¹à¦¯à¦¼à§‡à¦›à§‡",
    };
    notify::user(
        &mut tx,
        customer_id,
        &Msg::new(
            "complaint.updated",
            format!("Your complaint is {status_en}"),
            note.clone().unwrap_or_default(),
            format!("à¦†à¦ªà¦¨à¦¾à¦° à¦…à¦­à¦¿à¦¯à§‹à¦— {status_bn}"),
            note.clone().unwrap_or_default(),
            json!({ "complaint_id": id }),
        ),
    )
    .await?;
    let out = sqlx::query_as(&format!("{COMPLAINT_SELECT} {COMPLAINT_FROM} WHERE c.id = $1"))
        .bind(id)
        .fetch_one(&mut *tx)
        .await?;
    tx.commit().await?;
    Ok(Json(out))
}

// ---------- Reviews ----------

#[derive(Deserialize)]
pub struct ReviewPatch {
    is_hidden: bool,
}

#[derive(Serialize)]
pub struct OkOut {
    ok: bool,
}

pub async fn update_review(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<ReviewPatch>,
) -> AppResult<Json<OkOut>> {
    let mut tx = st.db.begin().await?;
    let (worker_id, service_id): (Uuid, Uuid) =
        sqlx::query_as("UPDATE reviews SET is_hidden = $2 WHERE id = $1 RETURNING worker_id, service_id")
            .bind(id)
            .bind(b.is_hidden)
            .fetch_optional(&mut *tx)
            .await?
            .ok_or_else(AppError::not_found)?;
    recalc_ratings(&mut tx, worker_id, service_id).await?;
    audit::log(&mut tx, a.id, "review.moderated", "review", id, None, Some(json!({ "is_hidden": b.is_hidden }))).await?;
    tx.commit().await?;
    Ok(Json(OkOut { ok: true }))
}

// ---------- Users ----------

#[derive(Deserialize)]
pub struct UserQuery {
    q: Option<String>,
    role: Option<Role>,
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn list_users(
    State(st): State<AppState>,
    _a: AdminUser,
    Query(q): Query<UserQuery>,
) -> AppResult<Json<Paged<User>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let sql = format!(
        "SELECT {USER_COLS}, COUNT(*) OVER() AS total FROM users \
         WHERE ($1::text IS NULL OR name ILIKE '%' || $1 || '%' OR phone LIKE '%' || $1 || '%') \
         AND ($2::user_role IS NULL OR role = $2) ORDER BY created_at DESC LIMIT $3 OFFSET $4"
    );
    let rows = sqlx::query(&sql).bind(non_empty(q.q)).bind(q.role).bind(per).bind(offset).fetch_all(&st.db).await?;
    Ok(Json(paged(rows, page, per)?))
}

#[derive(Deserialize)]
pub struct UserPatch {
    status: UserStatus,
}

pub async fn update_user(
    State(st): State<AppState>,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<UserPatch>,
) -> AppResult<Json<User>> {
    if id == a.id {
        return Err(AppError::bad("VALIDATION_ERROR", "You cannot block yourself"));
    }
    let mut tx = st.db.begin().await?;
    let user: User = sqlx::query_as(&format!("UPDATE users SET status = $2 WHERE id = $1 RETURNING {USER_COLS}"))
        .bind(id)
        .bind(b.status)
        .fetch_optional(&mut *tx)
        .await?
        .ok_or_else(AppError::not_found)?;
    if b.status == UserStatus::Blocked {
        // Existing sessions end at the next refresh (access tokens live 15 minutes).
        sqlx::query("UPDATE refresh_tokens SET revoked_at = now() WHERE user_id = $1 AND revoked_at IS NULL")
            .bind(id)
            .execute(&mut *tx)
            .await?;
    }
    audit::log(&mut tx, a.id, "user.status_changed", "user", id, None, Some(json!({ "status": b.status }))).await?;
    tx.commit().await?;
    Ok(Json(user))
}
