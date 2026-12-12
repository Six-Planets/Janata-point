//! Unified inbox + AI agent endpoints (UC-20..UC-25).
//! Customer: `/me/inbox`. Team (admin): `/admin/inbox`, `/admin/contacts`, `/admin/tickets`, `/admin/agent/*`.
//! Facebook: `/webhooks/facebook` (messages, button taps, echoes, Page comments).

use axum::{
    body::Bytes,
    extract::{Path, Query, State},
    http::{HeaderMap, StatusCode},
    Json,
};
use chrono::{DateTime, NaiveDate, Utc};
use rust_decimal::Decimal;
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::{AdminUser, AuthUser, CustomerUser},
    error::{AppError, AppResult},
    integrations::facebook::{self, FbEvent, HubVerifyQuery},
    services::{
        agent,
        inbox::{self, Contact, Conversation, Inbound, CONTACT_COLS},
    },
    state::AppState,
    util::{non_empty, normalize_phone, page_params, paged, Paged},
};

#[derive(Serialize, FromRow)]
pub struct MessageOut {
    pub id: Uuid,
    pub direction: String,
    pub author: String,
    pub author_name: Option<String>,
    pub channel: String,
    pub kind: String,
    pub body: String,
    pub attachments: Value,
    pub meta: Value,
    pub error: Option<String>,
    pub created_at: DateTime<Utc>,
}

const MSG_SELECT: &str = "SELECT m.id, m.direction, m.author, u.name AS author_name, m.channel, m.kind, m.body, m.attachments, m.meta, \
    m.error, m.created_at FROM conv_messages m LEFT JOIN users u ON u.id = m.author_user_id";

async fn messages_of(st: &AppState, conv_id: Uuid, since: Option<DateTime<Utc>>, customer_view: bool) -> AppResult<Vec<MessageOut>> {
    let sql = format!(
        "SELECT * FROM ({MSG_SELECT} WHERE m.conversation_id = $1 AND ($2::timestamptz IS NULL OR m.created_at > $2) \
         AND (NOT $3 OR m.direction <> 'internal') ORDER BY m.created_at DESC, m.id DESC LIMIT 200) t ORDER BY created_at ASC, id ASC"
    );
    Ok(sqlx::query_as(&sql).bind(conv_id).bind(since).bind(customer_view).fetch_all(&st.db).await?)
}

fn clean_text(t: &str, max: usize) -> AppResult<String> {
    let t = t.trim().to_string();
    if t.chars().count() > max {
        return Err(AppError::bad("VALIDATION_ERROR", format!("Message is too long (max {max} characters)")));
    }
    Ok(t)
}

// ===================== Customer: chat with us =====================

#[derive(Deserialize)]
pub struct SinceQuery {
    since: Option<DateTime<Utc>>,
}

#[derive(Serialize)]
pub struct MyInboxOut {
    conversation_id: Uuid,
    /// true while the agent is writing (show "typing…").
    typing: bool,
    messages: Vec<MessageOut>,
}

/// `GET /me/inbox?since=` — the customer's own chat with the business (AI + team).
pub async fn my_inbox(State(st): State<AppState>, me: AuthUser, Query(q): Query<SinceQuery>) -> AppResult<Json<MyInboxOut>> {
    let (_, conv_id) = inbox::for_user(&st.db, me.id).await?;
    let typing = st.agent_busy.lock().await.contains(&conv_id);
    Ok(Json(MyInboxOut { conversation_id: conv_id, typing, messages: messages_of(&st, conv_id, q.since, true).await? }))
}

#[derive(Deserialize)]
pub struct MySendIn {
    #[serde(default)]
    text: String,
    #[serde(default)]
    photo_urls: Vec<String>,
    /// Button tapped on a card / choice: "WANT:<service id>" or "CHOICE:<label>".
    payload: Option<String>,
}

/// `POST /me/inbox/messages` — customer writes (text, photos, or a button tap). The agent replies.
pub async fn my_send(State(st): State<AppState>, CustomerUser(me): CustomerUser, Json(b): Json<MySendIn>) -> AppResult<(StatusCode, Json<Value>)> {
    let mut text = clean_text(&b.text, 2000)?;
    if b.photo_urls.len() > 3 {
        return Err(AppError::bad("VALIDATION_ERROR", "At most 3 photos per message"));
    }
    let photos: Vec<String> = b.photo_urls.into_iter().filter(|u| u.starts_with("/v1/files/")).collect();
    let mut meta = json!({});
    if let Some(p) = b.payload.as_deref() {
        meta["payload"] = json!(p);
        text = payload_text(&st, p, &text).await?;
    }
    if text.is_empty() && photos.is_empty() {
        return Err(AppError::bad("VALIDATION_ERROR", "Write a message or add a photo"));
    }
    let (_, conv_id) = inbox::for_user(&st.db, me.id).await?;
    let attachments: Vec<Value> = photos.iter().map(|u| json!({ "type": "image", "url": u })).collect();
    let id = inbox::record_inbound(
        &st,
        conv_id,
        Inbound { channel: "app", body: text, attachments: json!(attachments), meta, external_id: None },
    )
    .await?;
    Ok((StatusCode::CREATED, Json(json!({ "id": id, "conversation_id": conv_id }))))
}

/// Turn a button tap into a readable customer message.
async fn payload_text(st: &AppState, payload: &str, fallback: &str) -> AppResult<String> {
    if let Some(id) = payload.strip_prefix("WANT:").and_then(|v| Uuid::parse_str(v).ok()) {
        let name: Option<(String, String)> = sqlx::query_as("SELECT name_bn, name_en FROM services WHERE id = $1")
            .bind(id)
            .fetch_optional(&st.db)
            .await?;
        if let Some((bn, en)) = name {
            return Ok(format!("আমি এটি নিতে চাই: {bn} / {en} (service_id {id})"));
        }
    }
    if let Some(choice) = payload.strip_prefix("CHOICE:") {
        return Ok(choice.to_string());
    }
    Ok(fallback.to_string())
}

// ===================== Team inbox =====================

#[derive(Serialize, FromRow)]
pub struct InboxRow {
    id: Uuid,
    contact_id: Uuid,
    contact_name: String,
    contact_phone: Option<String>,
    has_messenger: bool,
    ai_enabled: bool,
    status: String,
    snoozed_until: Option<DateTime<Utc>>,
    handler: String,
    human_until: Option<DateTime<Utc>>,
    needs_human: bool,
    handoff_reason: Option<String>,
    assigned_to: Option<Uuid>,
    assigned_name: Option<String>,
    last_channel: String,
    last_message_at: DateTime<Utc>,
    last_preview: String,
    unread: i32,
    open_tickets: i64,
}

#[derive(Deserialize)]
pub struct InboxQuery {
    /// open (default) | done | snoozed | all
    status: Option<String>,
    /// needs_human | mine | ai | human | unassigned
    filter: Option<String>,
    /// app | messenger | fb_comment
    channel: Option<String>,
    q: Option<String>,
    page: Option<i64>,
    per_page: Option<i64>,
}

const INBOX_SELECT: &str = "SELECT c.id, c.contact_id, k.name AS contact_name, k.phone AS contact_phone, (k.fb_psid IS NOT NULL) AS has_messenger, \
    k.ai_enabled, c.status, c.snoozed_until, c.handler, c.human_until, c.needs_human, c.handoff_reason, c.assigned_to, \
    au.name AS assigned_name, c.last_channel, c.last_message_at, c.last_preview, c.unread, \
    (SELECT COUNT(*) FROM support_tickets t WHERE t.conversation_id = c.id AND t.status <> 'resolved') AS open_tickets";

/// `GET /admin/inbox` — all chats; search by name, phone, booking code or anything said in the chat.
pub async fn list(State(st): State<AppState>, AdminUser(a): AdminUser, Query(q): Query<InboxQuery>) -> AppResult<Json<Paged<InboxRow>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let status = q.status.unwrap_or_else(|| "open".into());
    let sql = format!(
        "{INBOX_SELECT}, COUNT(*) OVER() AS total FROM conversations c JOIN contacts k ON k.id = c.contact_id \
         LEFT JOIN users au ON au.id = c.assigned_to \
         WHERE EXISTS (SELECT 1 FROM conv_messages m0 WHERE m0.conversation_id = c.id) \
         AND ($1 = 'all' OR c.status = $1) \
         AND ($2::text IS NULL \
              OR ($2 = 'needs_human' AND c.needs_human) OR ($2 = 'mine' AND c.assigned_to = $3) \
              OR ($2 = 'ai' AND c.handler = 'ai') OR ($2 = 'human' AND c.handler = 'human') \
              OR ($2 = 'unassigned' AND c.assigned_to IS NULL)) \
         AND ($4::text IS NULL OR c.last_channel = $4) \
         AND ($5::text IS NULL OR k.name ILIKE '%' || $5 || '%' OR k.phone LIKE '%' || $5 || '%' \
              OR EXISTS (SELECT 1 FROM conv_messages m WHERE m.conversation_id = c.id AND m.body ILIKE '%' || $5 || '%') \
              OR EXISTS (SELECT 1 FROM bookings b WHERE b.customer_id = k.user_id AND b.code ILIKE '%' || $5 || '%')) \
         ORDER BY c.needs_human DESC, c.last_message_at DESC LIMIT $6 OFFSET $7"
    );
    let rows = sqlx::query(&sql)
        .bind(&status)
        .bind(non_empty(q.filter))
        .bind(a.id)
        .bind(non_empty(q.channel))
        .bind(non_empty(q.q))
        .bind(per)
        .bind(offset)
        .fetch_all(&st.db)
        .await?;
    Ok(Json(paged(rows, page, per)?))
}

#[derive(Serialize)]
pub struct Counts {
    open: i64,
    needs_human: i64,
    mine: i64,
    unread: i64,
    open_tickets: i64,
    unanswered: i64,
}

/// `GET /admin/inbox/counts` — badges for the inbox tabs.
pub async fn counts(State(st): State<AppState>, AdminUser(a): AdminUser) -> AppResult<Json<Counts>> {
    let (open, needs_human, mine, unread): (i64, i64, i64, i64) = sqlx::query_as(
        "SELECT COUNT(*) FILTER (WHERE status = 'open'), COUNT(*) FILTER (WHERE status = 'open' AND needs_human), \
         COUNT(*) FILTER (WHERE status = 'open' AND assigned_to = $1), COALESCE(SUM(unread) FILTER (WHERE status = 'open'), 0)::bigint \
         FROM conversations c WHERE EXISTS (SELECT 1 FROM conv_messages m WHERE m.conversation_id = c.id)",
    )
    .bind(a.id)
    .fetch_one(&st.db)
    .await?;
    let open_tickets: i64 = sqlx::query_scalar("SELECT COUNT(*) FROM support_tickets WHERE status <> 'resolved'").fetch_one(&st.db).await?;
    let unanswered: i64 = sqlx::query_scalar("SELECT COUNT(*) FROM unanswered_questions WHERE NOT resolved").fetch_one(&st.db).await?;
    Ok(Json(Counts { open, needs_human, mine, unread, open_tickets, unanswered }))
}

#[derive(Serialize, FromRow)]
pub struct BookingBrief {
    id: Uuid,
    code: String,
    status: String,
    service: String,
    worker_name: Option<String>,
    final_amount: Option<Decimal>,
    created_at: DateTime<Utc>,
}

#[derive(Serialize, FromRow)]
pub struct TicketOut {
    id: Uuid,
    code: String,
    conversation_id: Option<Uuid>,
    contact_id: Option<Uuid>,
    contact_name: Option<String>,
    category: String,
    summary: String,
    status: String,
    assigned_to: Option<Uuid>,
    assigned_name: Option<String>,
    created_by_ai: bool,
    created_at: DateTime<Utc>,
    resolved_at: Option<DateTime<Utc>>,
}

const TICKET_SELECT: &str = "SELECT t.id, t.code, t.conversation_id, t.contact_id, k.name AS contact_name, t.category, t.summary, t.status, \
    t.assigned_to, u.name AS assigned_name, t.created_by_ai, t.created_at, t.resolved_at \
    FROM support_tickets t LEFT JOIN contacts k ON k.id = t.contact_id LEFT JOIN users u ON u.id = t.assigned_to";

#[derive(Serialize)]
pub struct ConversationDetail {
    conversation: Conversation,
    contact: Contact,
    typing: bool,
    messages: Vec<MessageOut>,
    bookings: Vec<BookingBrief>,
    tickets: Vec<TicketOut>,
    stats: Value,
}

/// `GET /admin/inbox/:id?since=` — the chat, the customer's file (bookings, tickets, notes). Marks it read.
pub async fn get_one(State(st): State<AppState>, _a: AdminUser, Path(id): Path<Uuid>, Query(q): Query<SinceQuery>) -> AppResult<Json<ConversationDetail>> {
    sqlx::query("UPDATE conversations SET unread = 0 WHERE id = $1 AND unread > 0").bind(id).execute(&st.db).await?;
    let conversation = inbox::get_conversation(&st.db, id).await?;
    let contact = inbox::get_contact(&st.db, conversation.contact_id).await?;
    let bookings = match contact.user_id {
        Some(u) => sqlx::query_as(
            "SELECT b.id, b.code, b.status::text AS status, s.name_en AS service, wu.name AS worker_name, b.final_amount, b.created_at \
             FROM bookings b JOIN services s ON s.id = b.service_id LEFT JOIN users wu ON wu.id = b.worker_id \
             WHERE b.customer_id = $1 ORDER BY b.created_at DESC LIMIT 10",
        )
        .bind(u)
        .fetch_all(&st.db)
        .await?,
        None => vec![],
    };
    let tickets = sqlx::query_as(&format!("{TICKET_SELECT} WHERE t.contact_id = $1 ORDER BY t.created_at DESC LIMIT 10"))
        .bind(contact.id)
        .fetch_all(&st.db)
        .await?;
    let stats: (i64, i64, i64) = match contact.user_id {
        Some(u) => sqlx::query_as(
            "SELECT COUNT(*), COUNT(*) FILTER (WHERE status = 'completed'), COUNT(*) FILTER (WHERE status = 'cancelled') FROM bookings WHERE customer_id = $1",
        )
        .bind(u)
        .fetch_one(&st.db)
        .await?,
        None => (0, 0, 0),
    };
    let typing = st.agent_busy.lock().await.contains(&id);
    Ok(Json(ConversationDetail {
        messages: messages_of(&st, id, q.since, false).await?,
        conversation,
        contact,
        typing,
        bookings,
        tickets,
        stats: json!({ "bookings": stats.0, "completed": stats.1, "cancelled": stats.2 }),
    }))
}

#[derive(Deserialize)]
pub struct StaffSendIn {
    text: String,
}

/// `POST /admin/inbox/:id/messages` — reply as the team. "." alone toggles the AI on/off for this chat.
pub async fn staff_send(State(st): State<AppState>, AdminUser(a): AdminUser, Path(id): Path<Uuid>, Json(b): Json<StaffSendIn>) -> AppResult<(StatusCode, Json<Value>)> {
    let text = clean_text(&b.text, 2000)?;
    if text.is_empty() {
        return Err(AppError::bad("VALIDATION_ERROR", "Write a message"));
    }
    let msg = inbox::staff_send(&st, id, a.id, &text).await?;
    let conv = inbox::get_conversation(&st.db, id).await?;
    Ok((StatusCode::CREATED, Json(json!({ "id": msg, "handler": conv.handler, "human_until": conv.human_until }))))
}

#[derive(Deserialize)]
pub struct NoteIn {
    text: String,
}

/// `POST /admin/inbox/:id/notes` — internal note in the chat (customer never sees it).
pub async fn add_note(State(st): State<AppState>, AdminUser(a): AdminUser, Path(id): Path<Uuid>, Json(b): Json<NoteIn>) -> AppResult<StatusCode> {
    let text = clean_text(&b.text, 2000)?;
    if text.is_empty() {
        return Err(AppError::bad("VALIDATION_ERROR", "Write a note"));
    }
    inbox::get_conversation(&st.db, id).await?;
    inbox::event(&st.db, id, "note", &text, Some(a.id)).await?;
    Ok(StatusCode::CREATED)
}

#[derive(Deserialize)]
pub struct HandlerIn {
    /// ai | human
    handler: String,
    /// For human: minutes until the AI returns; null = until handed back.
    minutes: Option<i32>,
}

/// `POST /admin/inbox/:id/handler` — take over from the AI, or hand the chat back.
pub async fn set_handler(State(st): State<AppState>, AdminUser(a): AdminUser, Path(id): Path<Uuid>, Json(b): Json<HandlerIn>) -> AppResult<Json<Conversation>> {
    if !matches!(b.handler.as_str(), "ai" | "human") {
        return Err(AppError::bad("VALIDATION_ERROR", "handler must be ai or human"));
    }
    if let Some(m) = b.minutes {
        if !(1..=1440).contains(&m) {
            return Err(AppError::bad("VALIDATION_ERROR", "minutes must be 1-1440"));
        }
    }
    inbox::get_conversation(&st.db, id).await?;
    inbox::set_handler(&st, id, &b.handler, if b.handler == "human" { b.minutes } else { None }, Some(a.id)).await?;
    if b.handler == "ai" {
        // If the customer is waiting for an answer, the agent picks it up now.
        if let Some((mid, dir)) = sqlx::query_as::<_, (Uuid, String)>(
            "SELECT id, direction FROM conv_messages WHERE conversation_id = $1 AND direction <> 'internal' ORDER BY created_at DESC LIMIT 1",
        )
        .bind(id)
        .fetch_optional(&st.db)
        .await?
        {
            if dir == "in" {
                agent::schedule(st.clone(), id, mid);
            }
        }
    }
    Ok(Json(inbox::get_conversation(&st.db, id).await?))
}

#[derive(Deserialize)]
pub struct ConvPatch {
    /// open | done | snoozed
    status: Option<String>,
    snoozed_until: Option<DateTime<Utc>>,
    /// Assign to a team member (admin user id); use `unassign: true` to clear.
    assigned_to: Option<Uuid>,
    #[serde(default)]
    unassign: bool,
    needs_human: Option<bool>,
}

/// `PATCH /admin/inbox/:id` — done, snooze until, assign, clear the attention flag.
pub async fn update(State(st): State<AppState>, AdminUser(a): AdminUser, Path(id): Path<Uuid>, Json(b): Json<ConvPatch>) -> AppResult<Json<Conversation>> {
    let before = inbox::get_conversation(&st.db, id).await?;
    if let Some(s) = &b.status {
        if !matches!(s.as_str(), "open" | "done" | "snoozed") {
            return Err(AppError::bad("VALIDATION_ERROR", "status must be open, done or snoozed"));
        }
        if s == "snoozed" && !b.snoozed_until.map(|t| t > Utc::now()).unwrap_or(false) {
            return Err(AppError::bad("VALIDATION_ERROR", "Choose a future snoozed_until time"));
        }
    }
    if let Some(u) = b.assigned_to {
        let is_admin: bool = sqlx::query_scalar("SELECT EXISTS (SELECT 1 FROM users WHERE id = $1 AND role = 'admin' AND status = 'active')")
            .bind(u)
            .fetch_one(&st.db)
            .await?;
        if !is_admin {
            return Err(AppError::bad("VALIDATION_ERROR", "Assign to an active team member (admin)"));
        }
    }
    sqlx::query(
        "UPDATE conversations SET status = COALESCE($2, status), \
         snoozed_until = CASE WHEN COALESCE($2, status) = 'snoozed' THEN COALESCE($3, snoozed_until) ELSE NULL END, \
         assigned_to = CASE WHEN $5 THEN NULL ELSE COALESCE($4, assigned_to) END, \
         needs_human = CASE WHEN COALESCE($2, status) = 'done' THEN false ELSE COALESCE($6, needs_human) END WHERE id = $1",
    )
    .bind(id)
    .bind(&b.status)
    .bind(b.snoozed_until)
    .bind(b.assigned_to)
    .bind(b.unassign)
    .bind(b.needs_human)
    .execute(&st.db)
    .await?;
    let after = inbox::get_conversation(&st.db, id).await?;
    if after.status != before.status {
        let text = match after.status.as_str() {
            "done" => "Marked done.".to_string(),
            "snoozed" => format!("Snoozed until {}.", after.snoozed_until.map(|t| t.to_rfc3339()).unwrap_or_default()),
            _ => "Reopened.".to_string(),
        };
        inbox::event(&st.db, id, "event", &text, Some(a.id)).await?;
    }
    if after.assigned_to != before.assigned_to {
        if let Some(u) = after.assigned_to {
            let name: Option<String> = sqlx::query_scalar("SELECT name FROM users WHERE id = $1").bind(u).fetch_one(&st.db).await?;
            inbox::event(&st.db, id, "event", &format!("Assigned to {}.", name.unwrap_or_else(|| "a team member".into())), Some(a.id)).await?;
            if u != a.id {
                inbox::notify_team(&st, id, "A chat was assigned to you", "Open the inbox to reply.", "আপনাকে একটি চ্যাট দেওয়া হয়েছে", "উত্তর দিতে ইনবক্স খুলুন।").await;
            }
        } else {
            inbox::event(&st.db, id, "event", "Unassigned.", Some(a.id)).await?;
        }
    }
    Ok(Json(after))
}

#[derive(Deserialize)]
pub struct AssistIn {
    /// summary | suggest | ask
    mode: String,
    question: Option<String>,
}

/// `POST /admin/inbox/:id/assist` — AI helper for the team: summary, suggested reply, or a question.
pub async fn assist(State(st): State<AppState>, _a: AdminUser, Path(id): Path<Uuid>, Json(b): Json<AssistIn>) -> AppResult<Json<Value>> {
    if !matches!(b.mode.as_str(), "summary" | "suggest" | "ask") {
        return Err(AppError::bad("VALIDATION_ERROR", "mode must be summary, suggest or ask"));
    }
    let question = non_empty(b.question);
    if b.mode == "ask" && question.is_none() {
        return Err(AppError::bad("VALIDATION_ERROR", "Write your question"));
    }
    inbox::get_conversation(&st.db, id).await?;
    let text = agent::assist(&st, id, &b.mode, question).await?;
    Ok(Json(json!({ "text": text })))
}

#[derive(Deserialize)]
pub struct ContactPatch {
    name: Option<String>,
    phone: Option<String>,
    salutation: Option<String>,
    notes: Option<String>,
    ai_enabled: Option<bool>,
    is_tester: Option<bool>,
}

/// `PATCH /admin/contacts/:id` — edit the customer's file; switch the AI off for spammers.
pub async fn update_contact(State(st): State<AppState>, AdminUser(a): AdminUser, Path(id): Path<Uuid>, Json(b): Json<ContactPatch>) -> AppResult<Json<Contact>> {
    let phone = match non_empty(b.phone) {
        Some(p) => Some(normalize_phone(&p).ok_or_else(|| AppError::bad("INVALID_PHONE", "Enter a valid Bangladeshi mobile number"))?),
        None => None,
    };
    let sal = non_empty(b.salutation);
    if let Some(s) = &sal {
        if !matches!(s.as_str(), "sir" | "madam" | "none") {
            return Err(AppError::bad("VALIDATION_ERROR", "salutation must be sir, madam or none"));
        }
    }
    let c: Contact = sqlx::query_as(&format!(
        "UPDATE contacts SET name = COALESCE($2, name), phone = COALESCE($3, phone), \
         salutation = CASE WHEN $4::text = 'none' THEN NULL ELSE COALESCE($4, salutation) END, \
         notes = COALESCE($5, notes), ai_enabled = COALESCE($6, ai_enabled), is_tester = COALESCE($7, is_tester) \
         WHERE id = $1 RETURNING {CONTACT_COLS}"
    ))
    .bind(id)
    .bind(non_empty(b.name))
    .bind(phone)
    .bind(sal)
    .bind(b.notes.map(|n| n.trim().to_string()))
    .bind(b.ai_enabled)
    .bind(b.is_tester)
    .fetch_optional(&st.db)
    .await?
    .ok_or_else(AppError::not_found)?;
    if let Some(enabled) = b.ai_enabled {
        let conv = inbox::conversation_for_contact(&st.db, id).await?;
        let text = if enabled { "AI switched ON for this contact." } else { "AI switched OFF for this contact (no AI cost for their messages)." };
        inbox::event(&st.db, conv, "event", text, Some(a.id)).await?;
    }
    Ok(Json(c))
}

// ===================== Tickets =====================

#[derive(Deserialize)]
pub struct TicketQuery {
    status: Option<String>,
    page: Option<i64>,
    per_page: Option<i64>,
}

/// `GET /admin/tickets?status=open|in_progress|resolved|active`
pub async fn tickets(State(st): State<AppState>, _a: AdminUser, Query(q): Query<TicketQuery>) -> AppResult<Json<Paged<TicketOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let sql = format!(
        "SELECT x.*, COUNT(*) OVER() AS total FROM ({TICKET_SELECT}) x \
         WHERE ($1::text IS NULL OR ($1 = 'active' AND x.status <> 'resolved') OR x.status = $1) \
         ORDER BY (x.status = 'resolved'), x.created_at DESC LIMIT $2 OFFSET $3"
    );
    let rows = sqlx::query(&sql).bind(non_empty(q.status)).bind(per).bind(offset).fetch_all(&st.db).await?;
    Ok(Json(paged(rows, page, per)?))
}

#[derive(Deserialize)]
pub struct TicketPatch {
    status: Option<String>,
    assigned_to: Option<Uuid>,
}

/// `PATCH /admin/tickets/:id`
pub async fn update_ticket(State(st): State<AppState>, AdminUser(a): AdminUser, Path(id): Path<Uuid>, Json(b): Json<TicketPatch>) -> AppResult<Json<TicketOut>> {
    if let Some(s) = &b.status {
        if !matches!(s.as_str(), "open" | "in_progress" | "resolved") {
            return Err(AppError::bad("VALIDATION_ERROR", "status must be open, in_progress or resolved"));
        }
    }
    let conv: Option<Option<Uuid>> = sqlx::query_scalar(
        "UPDATE support_tickets SET status = COALESCE($2, status), assigned_to = COALESCE($3, assigned_to), \
         resolved_at = CASE WHEN COALESCE($2, status) = 'resolved' THEN COALESCE(resolved_at, now()) ELSE NULL END \
         WHERE id = $1 RETURNING conversation_id",
    )
    .bind(id)
    .bind(&b.status)
    .bind(b.assigned_to)
    .fetch_optional(&st.db)
    .await?;
    let conv = conv.ok_or_else(AppError::not_found)?;
    if let (Some(c), Some(s)) = (conv, &b.status) {
        let code: String = sqlx::query_scalar("SELECT code FROM support_tickets WHERE id = $1").bind(id).fetch_one(&st.db).await?;
        inbox::event(&st.db, c, "event", &format!("Ticket {code} → {s}."), Some(a.id)).await?;
    }
    Ok(Json(sqlx::query_as(&format!("{TICKET_SELECT} WHERE t.id = $1")).bind(id).fetch_one(&st.db).await?))
}

// ===================== Agent: settings, knowledge, unanswered, usage, test =====================

/// `GET /admin/agent/settings`
pub async fn get_settings(State(st): State<AppState>, _a: AdminUser) -> AppResult<Json<Value>> {
    let s = agent::settings(&st.db).await?;
    Ok(Json(json!({
        "settings": s,
        "configured": !st.cfg.anthropic_api_key.is_empty(),
        "model": st.cfg.ai_model,
        "effort": st.cfg.ai_effort,
        "facebook_connected": !st.cfg.fb_page_access_token.is_empty(),
        "facebook_signature_check": !st.cfg.fb_app_secret.is_empty(),
    })))
}

#[derive(Deserialize)]
pub struct SettingsPatch {
    enabled: Option<bool>,
    practice_mode: Option<bool>,
    instructions: Option<String>,
    human_timeout_minutes: Option<i32>,
    comment_followup_minutes: Option<i32>,
}

/// `PATCH /admin/agent/settings` — switch the agent on/off, practice mode (test chats only),
/// the owner's instructions in plain language, takeover timeout, comment follow-up delay.
pub async fn update_settings(State(st): State<AppState>, AdminUser(a): AdminUser, Json(b): Json<SettingsPatch>) -> AppResult<Json<Value>> {
    if let Some(i) = &b.instructions {
        if i.chars().count() > 20_000 {
            return Err(AppError::bad("VALIDATION_ERROR", "Instructions are too long (max 20,000 characters)"));
        }
    }
    sqlx::query(
        "UPDATE ai_settings SET enabled = COALESCE($1, enabled), practice_mode = COALESCE($2, practice_mode), \
         instructions = COALESCE($3, instructions), human_timeout_minutes = COALESCE($4, human_timeout_minutes), \
         comment_followup_minutes = COALESCE($5, comment_followup_minutes), updated_by = $6, updated_at = now()",
    )
    .bind(b.enabled)
    .bind(b.practice_mode)
    .bind(b.instructions.map(|i| i.trim().to_string()))
    .bind(b.human_timeout_minutes)
    .bind(b.comment_followup_minutes)
    .bind(a.id)
    .execute(&st.db)
    .await?;
    get_settings(State(st), AdminUser(a)).await
}

#[derive(Serialize, FromRow)]
pub struct UnansweredOut {
    id: Uuid,
    question: String,
    times: i32,
    last_conversation_id: Option<Uuid>,
    last_seen_at: DateTime<Utc>,
}

/// `GET /admin/agent/unanswered` — questions the agent could not answer, most asked first.
pub async fn unanswered(State(st): State<AppState>, _a: AdminUser) -> AppResult<Json<Vec<UnansweredOut>>> {
    Ok(Json(
        sqlx::query_as(
            "SELECT id, question, times, last_conversation_id, last_seen_at FROM unanswered_questions WHERE NOT resolved \
             ORDER BY times DESC, last_seen_at DESC LIMIT 200",
        )
        .fetch_all(&st.db)
        .await?,
    ))
}

#[derive(Deserialize)]
pub struct TeachIn {
    /// The answer to teach (adds it to the knowledge book). Empty = just dismiss.
    answer: Option<String>,
    /// Knowledge-book category for the taught answer (default "General").
    category: Option<String>,
}

/// `POST /admin/agent/unanswered/:id/resolve` — teach the answer (or dismiss).
pub async fn resolve_unanswered(State(st): State<AppState>, AdminUser(a): AdminUser, Path(id): Path<Uuid>, Json(b): Json<TeachIn>) -> AppResult<StatusCode> {
    let q: String = sqlx::query_scalar("UPDATE unanswered_questions SET resolved = true WHERE id = $1 RETURNING question")
        .bind(id)
        .fetch_optional(&st.db)
        .await?
        .ok_or_else(AppError::not_found)?;
    if let Some(ans) = non_empty(b.answer) {
        let lang = crate::domain::knowledge::guess_language(&q);
        let (cat, q, ans, lang) = crate::domain::knowledge::validate(b.category.as_deref().unwrap_or(""), &q, &ans, lang)
            .map_err(|e| AppError::bad("VALIDATION_ERROR", e))?;
        sqlx::query(
            "INSERT INTO knowledge_entries (category, question, answer, language, source, created_by) VALUES ($1, $2, $3, $4, 'unanswered', $5)",
        )
        .bind(cat)
        .bind(q)
        .bind(ans)
        .bind(lang)
        .bind(a.id)
        .execute(&st.db)
        .await?;
    }
    Ok(StatusCode::NO_CONTENT)
}

#[derive(Deserialize)]
pub struct UsageQuery {
    from: Option<NaiveDate>,
    to: Option<NaiveDate>,
}

#[derive(Serialize, FromRow)]
pub struct RunOut {
    id: i64,
    conversation_id: Option<Uuid>,
    contact_name: Option<String>,
    purpose: String,
    model: String,
    status: String,
    api_calls: i32,
    input_tokens: i32,
    output_tokens: i32,
    cache_read_tokens: i32,
    cache_write_tokens: i32,
    cost_usd: Decimal,
    tools_used: Vec<String>,
    error: Option<String>,
    duration_ms: i32,
    created_at: DateTime<Utc>,
}

/// `GET /admin/agent/usage?from=&to=` — what the AI cost, line by line (billing page).
pub async fn usage(State(st): State<AppState>, _a: AdminUser, Query(q): Query<UsageQuery>) -> AppResult<Json<Value>> {
    let to = q.to.unwrap_or_else(|| Utc::now().date_naive());
    let from = q.from.unwrap_or(to - chrono::Duration::days(29));
    let totals: (i64, i64, i64, i64, Decimal, i64, i64, i64) = sqlx::query_as(
        "SELECT COUNT(*), COALESCE(SUM(input_tokens),0)::bigint, COALESCE(SUM(output_tokens),0)::bigint, COALESCE(SUM(cache_read_tokens),0)::bigint, \
         COALESCE(SUM(cost_usd),0)::numeric(12,6), COUNT(*) FILTER (WHERE status = 'handoff'), COUNT(*) FILTER (WHERE status IN ('error','refusal')), \
         COUNT(*) FILTER (WHERE purpose = 'reply') \
         FROM ai_runs WHERE created_at >= $1 AND created_at < $2::date + 1",
    )
    .bind(from)
    .bind(to)
    .fetch_one(&st.db)
    .await?;
    let customer_msgs: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM conv_messages WHERE direction = 'in' AND created_at >= $1 AND created_at < $2::date + 1",
    )
    .bind(from)
    .bind(to)
    .fetch_one(&st.db)
    .await?;
    let human_msgs: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM conv_messages WHERE direction = 'out' AND author = 'staff' AND created_at >= $1 AND created_at < $2::date + 1",
    )
    .bind(from)
    .bind(to)
    .fetch_one(&st.db)
    .await?;
    let ai_msgs: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM conv_messages WHERE direction = 'out' AND author = 'ai' AND created_at >= $1 AND created_at < $2::date + 1",
    )
    .bind(from)
    .bind(to)
    .fetch_one(&st.db)
    .await?;
    let chat_bookings: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM bookings WHERE customer_note LIKE '%by the AI agent%' AND created_at >= $1 AND created_at < $2::date + 1",
    )
    .bind(from)
    .bind(to)
    .fetch_one(&st.db)
    .await?;
    let runs: Vec<RunOut> = sqlx::query_as(
        "SELECT r.id, r.conversation_id, k.name AS contact_name, r.purpose, r.model, r.status, r.api_calls, r.input_tokens, r.output_tokens, \
         r.cache_read_tokens, r.cache_write_tokens, r.cost_usd, r.tools_used, r.error, r.duration_ms, r.created_at \
         FROM ai_runs r LEFT JOIN conversations c ON c.id = r.conversation_id LEFT JOIN contacts k ON k.id = c.contact_id \
         WHERE r.created_at >= $1 AND r.created_at < $2::date + 1 ORDER BY r.created_at DESC LIMIT 300",
    )
    .bind(from)
    .bind(to)
    .fetch_all(&st.db)
    .await?;
    let cost: f64 = totals.4.to_string().parse().unwrap_or(0.0);
    let replies = totals.7.max(1) as f64;
    Ok(Json(json!({
        "from": from, "to": to,
        "runs": totals.0, "input_tokens": totals.1, "output_tokens": totals.2, "cache_read_tokens": totals.3,
        "cost_usd": format!("{cost:.4}"),
        "cost_bdt": format!("{:.2}", cost * st.cfg.usd_to_bdt),
        "avg_cost_per_reply_bdt": format!("{:.2}", cost * st.cfg.usd_to_bdt / replies),
        "usd_to_bdt": st.cfg.usd_to_bdt,
        "handoffs": totals.5, "errors": totals.6,
        "customer_messages": customer_msgs, "ai_messages": ai_msgs, "team_messages": human_msgs,
        "bookings_by_ai": chat_bookings,
        "lines": runs,
    })))
}

/// `POST /admin/agent/test` — open the owner's own test chat (practice mode answers it).
pub async fn test_chat(State(st): State<AppState>, AdminUser(a): AdminUser) -> AppResult<Json<Value>> {
    // One test chat per admin, marked by its name.
    let name: String = sqlx::query_scalar("SELECT 'Test chat · ' || COALESCE(name, 'Admin') || ' · ' || right(phone, 4) FROM users WHERE id = $1")
        .bind(a.id)
        .fetch_one(&st.db)
        .await?;
    let existing: Option<Uuid> = sqlx::query_scalar("SELECT id FROM contacts WHERE is_tester AND name = $1 ORDER BY created_at LIMIT 1")
        .bind(&name)
        .fetch_optional(&st.db)
        .await?;
    let contact_id = match existing {
        Some(id) => id,
        None => sqlx::query_scalar("INSERT INTO contacts (name, is_tester) VALUES ($1, true) RETURNING id")
            .bind(&name)
            .fetch_one(&st.db)
            .await?,
    };
    let conv = inbox::conversation_for_contact(&st.db, contact_id).await?;
    Ok(Json(json!({ "conversation_id": conv, "contact_id": contact_id })))
}

#[derive(Deserialize)]
pub struct TestSendIn {
    #[serde(default)]
    text: String,
    #[serde(default)]
    photo_urls: Vec<String>,
    payload: Option<String>,
}

/// `POST /admin/agent/test/:conversation_id/messages` — the owner writes AS A CUSTOMER in their test chat.
pub async fn test_send(State(st): State<AppState>, _a: AdminUser, Path(conv_id): Path<Uuid>, Json(b): Json<TestSendIn>) -> AppResult<(StatusCode, Json<Value>)> {
    let conv = inbox::get_conversation(&st.db, conv_id).await?;
    let contact = inbox::get_contact(&st.db, conv.contact_id).await?;
    if !contact.is_tester {
        return Err(AppError::forbidden("NOT_A_TEST_CHAT", "You can only write as a customer in a test chat"));
    }
    let mut text = clean_text(&b.text, 2000)?;
    let mut meta = json!({ "test": true });
    if let Some(p) = b.payload.as_deref() {
        meta["payload"] = json!(p);
        text = payload_text(&st, p, &text).await?;
    }
    let photos: Vec<Value> = b.photo_urls.iter().filter(|u| u.starts_with("/v1/files/")).take(3).map(|u| json!({ "type": "image", "url": u })).collect();
    if text.is_empty() && photos.is_empty() {
        return Err(AppError::bad("VALIDATION_ERROR", "Write a message or add a photo"));
    }
    let id = inbox::record_inbound(&st, conv_id, Inbound { channel: "app", body: text, attachments: json!(photos), meta, external_id: None }).await?;
    Ok((StatusCode::CREATED, Json(json!({ "id": id }))))
}

// ===================== Facebook connection (admin) =====================

/// `GET /admin/facebook/status` — Page, token type, granted permissions, webhook fields, problems.
pub async fn facebook_status(State(st): State<AppState>, _a: AdminUser) -> AppResult<Json<Value>> {
    Ok(Json(facebook::connection_status(&st).await))
}

/// `POST /admin/facebook/subscribe` — connect the Page to the webhook (messages, postbacks, echoes, feed).
pub async fn facebook_subscribe(State(st): State<AppState>, _a: AdminUser) -> AppResult<Json<Value>> {
    facebook::subscribe_page(&st).await.map_err(|e| AppError::bad("FACEBOOK_ERROR", e))?;
    Ok(Json(facebook::connection_status(&st).await))
}

// ===================== Facebook webhook =====================

/// `GET /webhooks/facebook` — Meta's verification handshake.
pub async fn facebook_verify(State(st): State<AppState>, Query(q): Query<HubVerifyQuery>) -> AppResult<String> {
    facebook::verify_webhook(&st.cfg, &q)
}

/// `POST /webhooks/facebook` — Messenger messages, button taps, Page echoes and post comments.
/// Answers 200 quickly; the agent replies in the background.
pub async fn facebook_webhook(State(st): State<AppState>, headers: HeaderMap, body: Bytes) -> AppResult<Json<Value>> {
    let sig = headers.get("x-hub-signature-256").and_then(|v| v.to_str().ok());
    if !facebook::signature_ok(&st.cfg, sig, &body) {
        return Err(AppError::forbidden("BAD_SIGNATURE", "Invalid webhook signature"));
    }
    let payload: Value = serde_json::from_slice(&body).map_err(|_| AppError::bad("VALIDATION_ERROR", "Invalid JSON"))?;
    let events = facebook::parse_events(&payload);
    let n = events.len();
    let page_id = payload.pointer("/entry/0/id").and_then(Value::as_str).unwrap_or("").to_string();
    for ev in events {
        let st2 = st.clone();
        let page_id = page_id.clone();
        // Each event in the background so Facebook gets its 200 at once (it retries slow webhooks).
        tokio::spawn(async move {
            if let Err(e) = handle_fb_event(&st2, ev, &page_id).await {
                tracing::warn!(?e, "facebook event failed");
            }
        });
    }
    Ok(Json(json!({ "ok": true, "events": n })))
}

async fn handle_fb_event(st: &AppState, ev: FbEvent, page_id: &str) -> AppResult<()> {
    match ev {
        FbEvent::Message { psid, mid, text, image_urls, payload, reply_to_mid } => {
            let (_, conv_id) = inbox::for_psid(st, &psid).await?;
            let mut meta = json!({});
            let mut body = text.clone();
            if let Some(p) = payload.as_deref() {
                meta["payload"] = json!(p);
                body = payload_text(st, p, &text).await?;
            }
            if let Some(r) = reply_to_mid {
                let quoted: Option<String> = sqlx::query_scalar("SELECT body FROM conv_messages WHERE external_id = $1")
                    .bind(&r)
                    .fetch_optional(&st.db)
                    .await?;
                meta["reply_to"] = json!(r);
                if let Some(q) = quoted {
                    let short: String = q.chars().take(200).collect();
                    body = format!("(replying to: \"{short}\") {body}");
                }
            }
            let attachments: Vec<Value> = image_urls.iter().map(|u| json!({ "type": "image", "url": u })).collect();
            inbox::record_inbound(
                st,
                conv_id,
                Inbound { channel: "messenger", body, attachments: json!(attachments), meta, external_id: Some(mid) },
            )
            .await?;
        }
        FbEvent::Echo { psid, mid, text } => {
            inbox::record_page_echo(st, &psid, &mid, &text).await?;
        }
        FbEvent::Comment { comment_id, post_id, parent_id, from_id, from_name, text } => {
            let ours = (!st.cfg.fb_page_id.is_empty() && from_id == st.cfg.fb_page_id) || (!page_id.is_empty() && from_id == page_id);
            if ours {
                return Ok(());
            }
            let (_, conv_id) = inbox::for_commenter(&st.db, &from_id, &from_name).await?;
            inbox::record_inbound(
                st,
                conv_id,
                Inbound {
                    channel: "fb_comment",
                    body: text,
                    attachments: json!([]),
                    meta: json!({ "comment_id": comment_id, "post_id": post_id, "parent_id": parent_id }),
                    external_id: Some(format!("comment:{comment_id}")),
                },
            )
            .await?;
        }
    }
    Ok(())
}
