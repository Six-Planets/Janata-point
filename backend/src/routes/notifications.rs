use axum::{
    extract::{Path, Query, State},
    http::StatusCode,
    Json,
};
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use serde_json::Value;
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::AuthUser,
    error::AppResult,
    state::AppState,
    util::{page_params, paged, Paged},
};

#[derive(Serialize, FromRow)]
pub struct NotificationOut {
    id: Uuid,
    #[serde(rename = "type")]
    kind: String,
    title: String,
    body: String,
    data: Value,
    read_at: Option<DateTime<Utc>>,
    created_at: DateTime<Utc>,
}

#[derive(Deserialize)]
pub struct PageQuery {
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn list(
    State(st): State<AppState>,
    me: AuthUser,
    Query(q): Query<PageQuery>,
) -> AppResult<Json<Paged<NotificationOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let rows = sqlx::query(
        "SELECT id, type AS kind, title, body, data, read_at, created_at, COUNT(*) OVER() AS total \
         FROM notifications WHERE user_id = $1 ORDER BY created_at DESC LIMIT $2 OFFSET $3",
    )
    .bind(me.id)
    .bind(per)
    .bind(offset)
    .fetch_all(&st.db)
    .await?;
    Ok(Json(paged(rows, page, per)?))
}

#[derive(Serialize)]
pub struct UnreadOut {
    count: i64,
}

/// Small, cheap call for the app's alert badge (polled).
pub async fn unread_count(State(st): State<AppState>, me: AuthUser) -> AppResult<Json<UnreadOut>> {
    let count: i64 = sqlx::query_scalar("SELECT COUNT(*) FROM notifications WHERE user_id = $1 AND read_at IS NULL")
        .bind(me.id)
        .fetch_one(&st.db)
        .await?;
    Ok(Json(UnreadOut { count }))
}

pub async fn read(State(st): State<AppState>, me: AuthUser, Path(id): Path<Uuid>) -> AppResult<StatusCode> {
    sqlx::query("UPDATE notifications SET read_at = COALESCE(read_at, now()) WHERE id = $1 AND user_id = $2")
        .bind(id)
        .bind(me.id)
        .execute(&st.db)
        .await?;
    Ok(StatusCode::NO_CONTENT)
}

pub async fn read_all(State(st): State<AppState>, me: AuthUser) -> AppResult<StatusCode> {
    sqlx::query("UPDATE notifications SET read_at = now() WHERE user_id = $1 AND read_at IS NULL")
        .bind(me.id)
        .execute(&st.db)
        .await?;
    Ok(StatusCode::NO_CONTENT)
}
