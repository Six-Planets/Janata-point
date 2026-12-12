//! Message-based order box (App + Facebook Page webhook) and live rider/worker chat.

use axum::{
    extract::{Path, Query, State},
    http::StatusCode,
    Json,
};
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::{AdminUser, AuthUser},
    error::{AppError, AppResult},
    integrations::facebook,
    models::Role,
    services::inbox::{self, Inbound},
    state::AppState,
};

#[derive(Debug, Serialize, FromRow)]
pub struct MessageOrderOut {
    pub id: Uuid,
    pub code: String,
    pub source: String,
    pub customer_id: Option<Uuid>,
    pub external_sender_id: Option<String>,
    pub sender_name: String,
    pub sender_phone: String,
    pub category: String,
    pub message_text: String,
    pub status: String,
    pub admin_reply: Option<String>,
    pub created_at: DateTime<Utc>,
    pub updated_at: DateTime<Utc>,
}

#[derive(Debug, Deserialize)]
pub struct CreateMessageOrderReq {
    pub category: Option<String>,
    pub message_text: String,
    pub sender_name: Option<String>,
    pub sender_phone: Option<String>,
}

#[derive(Debug, Deserialize)]
pub struct ListMessageOrdersQuery {
    pub source: Option<String>,
    pub status: Option<String>,
}

#[derive(Debug, Deserialize)]
pub struct AdminUpdateMessageOrderReq {
    pub status: Option<String>,
    pub admin_reply: Option<String>,
}

#[derive(Debug, Serialize, FromRow)]
pub struct OrderChatMessageOut {
    pub id: Uuid,
    pub thread_type: String,
    pub thread_id: String,
    pub sender_role: String,
    pub sender_name: String,
    pub body: String,
    pub created_at: DateTime<Utc>,
}

#[derive(Debug, Deserialize)]
pub struct SendChatReq {
    pub body: String,
    pub sender_role: Option<String>,
    pub sender_name: Option<String>,
}

fn gen_msg_code() -> String {
    let hex = Uuid::new_v4().simple().to_string();
    format!("MSG-{}", &hex[..6].to_uppercase())
}

fn clean_opt(s: Option<String>) -> Option<String> {
    s.map(|v| v.trim().to_string()).filter(|v| !v.is_empty())
}

fn valid_thread_type(t: &str) -> AppResult<&str> {
    match t {
        "booking" | "food_delivery" | "service_work" | "message_order" => Ok(t),
        _ => Err(AppError::bad("INVALID_THREAD_TYPE", "Invalid chat thread type")),
    }
}

/// `POST /v1/message-orders` — Customer creates a text-message order from the app.
pub async fn create_message_order(
    State(st): State<AppState>,
    me: AuthUser,
    Json(req): Json<CreateMessageOrderReq>,
) -> AppResult<(StatusCode, Json<MessageOrderOut>)> {
    let text = req.message_text.trim().to_string();
    if text.is_empty() {
        return Err(AppError::bad("VALIDATION_ERROR", "Message text cannot be empty"));
    }
    if text.chars().count() > 1500 {
        return Err(AppError::bad("VALIDATION_ERROR", "Message text is too long (max 1500 chars)"));
    }

    let (db_name, db_phone): (Option<String>, String) = sqlx::query_as(
        "SELECT name, phone FROM users WHERE id = $1",
    )
    .bind(me.id)
    .fetch_optional(&st.db)
    .await?
    .unwrap_or((None, String::new()));

    let sender_name = clean_opt(req.sender_name)
        .or(db_name)
        .unwrap_or_else(|| "Customer".to_string());
    let sender_phone = clean_opt(req.sender_phone).unwrap_or(db_phone);
    let category = clean_opt(req.category).unwrap_or_else(|| "general".to_string());
    let code = gen_msg_code();

    let row: MessageOrderOut = sqlx::query_as(
        "INSERT INTO message_orders (code, source, customer_id, sender_name, sender_phone, category, message_text) \
         VALUES ($1, 'app', $2, $3, $4, $5, $6) \
         RETURNING id, code, source, customer_id, external_sender_id, sender_name, sender_phone, \
                   category, message_text, status, admin_reply, created_at, updated_at",
    )
    .bind(&code)
    .bind(me.id)
    .bind(&sender_name)
    .bind(&sender_phone)
    .bind(&category)
    .bind(&text)
    .fetch_one(&st.db)
    .await?;

    // The order request also lands in the customer's inbox chat, so the AI agent (or the team)
    // can confirm the details and turn it into a booking.
    if me.role == Role::Customer {
        let (_, conv_id) = inbox::for_user(&st.db, me.id).await?;
        inbox::record_inbound(
            &st,
            conv_id,
            Inbound {
                channel: "app",
                body: format!("[Order request {} · {}] {}", row.code, row.category, row.message_text),
                attachments: json!([]),
                meta: json!({ "message_order_id": row.id, "code": row.code }),
                external_id: None,
            },
        )
        .await?;
    }

    Ok((StatusCode::CREATED, Json(row)))
}

/// `GET /v1/message-orders` — Customers see their own; Admins see all (including Facebook Page).
pub async fn list_message_orders(
    State(st): State<AppState>,
    me: AuthUser,
    Query(q): Query<ListMessageOrdersQuery>,
) -> AppResult<Json<Value>> {
    let source = clean_opt(q.source);
    let status = clean_opt(q.status);

    let items: Vec<MessageOrderOut> = if me.role == Role::Admin {
        sqlx::query_as(
            "SELECT id, code, source, customer_id, external_sender_id, sender_name, sender_phone, \
                    category, message_text, status, admin_reply, created_at, updated_at \
             FROM message_orders \
             WHERE ($1::text IS NULL OR source = $1) \
               AND ($2::text IS NULL OR status = $2) \
             ORDER BY created_at DESC LIMIT 100",
        )
        .bind(source)
        .bind(status)
        .fetch_all(&st.db)
        .await?
    } else {
        sqlx::query_as(
            "SELECT id, code, source, customer_id, external_sender_id, sender_name, sender_phone, \
                    category, message_text, status, admin_reply, created_at, updated_at \
             FROM message_orders \
             WHERE customer_id = $1 \
               AND ($2::text IS NULL OR source = $2) \
               AND ($3::text IS NULL OR status = $3) \
             ORDER BY created_at DESC LIMIT 50",
        )
        .bind(me.id)
        .bind(source)
        .bind(status)
        .fetch_all(&st.db)
        .await?
    };

    Ok(Json(json!({ "items": items })))
}

/// `PATCH /v1/admin/message-orders/:id` — Admin updates status and/or sends a reply (triggers FB Page hook).
pub async fn admin_update_message_order(
    State(st): State<AppState>,
    AdminUser(_admin): AdminUser,
    Path(id): Path<Uuid>,
    Json(req): Json<AdminUpdateMessageOrderReq>,
) -> AppResult<Json<MessageOrderOut>> {
    let status = clean_opt(req.status);
    if let Some(ref s) = status {
        if !matches!(s.as_str(), "new" | "reviewing" | "converted" | "closed") {
            return Err(AppError::bad("VALIDATION_ERROR", "Invalid message order status"));
        }
    }
    let reply = clean_opt(req.admin_reply);

    let updated: MessageOrderOut = sqlx::query_as(
        "UPDATE message_orders \
         SET status = COALESCE($2, status), \
             admin_reply = COALESCE($3, admin_reply), \
             updated_at = now() \
         WHERE id = $1 \
         RETURNING id, code, source, customer_id, external_sender_id, sender_name, sender_phone, \
                   category, message_text, status, admin_reply, created_at, updated_at",
    )
    .bind(id)
    .bind(status)
    .bind(reply.clone())
    .fetch_optional(&st.db)
    .await?
    .ok_or_else(AppError::not_found)?;

    if updated.source == "facebook_page" {
        if let (Some(psid), Some(reply_text)) = (updated.external_sender_id.as_deref(), reply.as_deref()) {
            if let Err(e) = facebook::send(&st, psid, facebook::Outgoing::Text(reply_text)).await {
                tracing::warn!(error = %e, "message-order reply to Messenger failed");
            }
        }
    }

    Ok(Json(updated))
}

async fn ensure_booking_chat_access(st: &AppState, me: AuthUser, thread_id: &str) -> AppResult<()> {
    if me.role == Role::Admin {
        return Ok(());
    }
    let Ok(booking_id) = Uuid::parse_str(thread_id) else {
        return Ok(());
    };
    // bookings.worker_id is the worker's user id (workers.user_id).
    let row: Option<(Uuid, Option<Uuid>)> = sqlx::query_as(
        "SELECT customer_id, worker_id FROM bookings WHERE id = $1",
    )
    .bind(booking_id)
    .fetch_optional(&st.db)
    .await?;

    if let Some((customer_id, worker_user_id)) = row {
        if customer_id != me.id && worker_user_id != Some(me.id) {
            return Err(AppError::forbidden("FORBIDDEN", "Not a participant in this booking chat"));
        }
    }
    Ok(())
}

/// `GET /v1/chat/:thread_type/:thread_id` — Live conversation messages for an order/job.
pub async fn list_chat(
    State(st): State<AppState>,
    me: AuthUser,
    Path((thread_type, thread_id)): Path<(String, String)>,
) -> AppResult<Json<Value>> {
    let thread_type = valid_thread_type(&thread_type)?;
    if thread_id.trim().is_empty() {
        return Err(AppError::bad("VALIDATION_ERROR", "Missing thread id"));
    }
    if thread_type == "booking" {
        ensure_booking_chat_access(&st, me, &thread_id).await?;
    }

    let items: Vec<OrderChatMessageOut> = sqlx::query_as(
        "SELECT id, thread_type, thread_id, sender_role, sender_name, body, created_at \
         FROM order_messages \
         WHERE thread_type = $1 AND thread_id = $2 \
         ORDER BY created_at ASC LIMIT 200",
    )
    .bind(thread_type)
    .bind(thread_id.trim())
    .fetch_all(&st.db)
    .await?;

    Ok(Json(json!({ "items": items })))
}

/// `POST /v1/chat/:thread_type/:thread_id` — Post a message into a live rider/worker/customer thread.
pub async fn send_chat(
    State(st): State<AppState>,
    me: AuthUser,
    Path((thread_type, thread_id)): Path<(String, String)>,
    Json(req): Json<SendChatReq>,
) -> AppResult<(StatusCode, Json<OrderChatMessageOut>)> {
    let thread_type = valid_thread_type(&thread_type)?;
    let tid = thread_id.trim();
    if tid.is_empty() {
        return Err(AppError::bad("VALIDATION_ERROR", "Missing thread id"));
    }
    if thread_type == "booking" {
        ensure_booking_chat_access(&st, me, tid).await?;
    }

    let body = req.body.trim().to_string();
    if body.is_empty() {
        return Err(AppError::bad("VALIDATION_ERROR", "Message cannot be empty"));
    }
    if body.chars().count() > 1000 {
        return Err(AppError::bad("VALIDATION_ERROR", "Message is too long (max 1000 chars)"));
    }

    let default_role = match me.role {
        Role::Customer => "customer",
        Role::Worker => "worker",
        Role::Admin => "admin",
    };
    let sender_role = match req.sender_role.as_deref() {
        Some(r @ ("customer" | "worker" | "rider" | "admin")) => {
            if r == "rider" || r == default_role || me.role == Role::Admin {
                r
            } else {
                default_role
            }
        }
        _ => default_role,
    };

    let db_name: Option<String> = sqlx::query_scalar("SELECT name FROM users WHERE id = $1")
        .bind(me.id)
        .fetch_optional(&st.db)
        .await?
        .flatten();

    let sender_name = clean_opt(req.sender_name)
        .or(db_name)
        .unwrap_or_else(|| sender_role.to_string());

    let msg: OrderChatMessageOut = sqlx::query_as(
        "INSERT INTO order_messages (thread_type, thread_id, sender_id, sender_role, sender_name, body) \
         VALUES ($1, $2, $3, $4, $5, $6) \
         RETURNING id, thread_type, thread_id, sender_role, sender_name, body, created_at",
    )
    .bind(thread_type)
    .bind(tid)
    .bind(me.id)
    .bind(sender_role)
    .bind(&sender_name)
    .bind(&body)
    .fetch_one(&st.db)
    .await?;

    Ok((StatusCode::CREATED, Json(msg)))
}
