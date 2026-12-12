//! Unified inbox: one conversation per contact across the app, Messenger and Page comments.
//! Inbound messages are stored and handed to the agent; outbound messages go back on the
//! customer's channel. Also: staff takeover ("."), snooze wake-ups and comment follow-ups.

use std::time::Duration;

use chrono::{DateTime, Utc};
use serde::Serialize;
use serde_json::{json, Value};
use sqlx::{FromRow, PgPool};
use uuid::Uuid;

use crate::{
    error::{AppError, AppResult},
    integrations::facebook::{self, Card, Outgoing},
    services::{
        agent,
        notify::{self, Msg},
    },
    state::AppState,
};

#[derive(Debug, Clone, Serialize, FromRow)]
pub struct Contact {
    pub id: Uuid,
    pub user_id: Option<Uuid>,
    pub fb_psid: Option<String>,
    pub fb_user_id: Option<String>,
    pub name: String,
    pub phone: Option<String>,
    pub salutation: Option<String>,
    pub ai_enabled: bool,
    pub is_tester: bool,
    pub notes: Option<String>,
    pub created_at: DateTime<Utc>,
}
pub const CONTACT_COLS: &str =
    "id, user_id, fb_psid, fb_user_id, name, phone, salutation, ai_enabled, is_tester, notes, created_at";

#[derive(Debug, Clone, Serialize, FromRow)]
pub struct Conversation {
    pub id: Uuid,
    pub contact_id: Uuid,
    pub status: String,
    pub snoozed_until: Option<DateTime<Utc>>,
    pub handler: String,
    pub human_until: Option<DateTime<Utc>>,
    pub needs_human: bool,
    pub handoff_reason: Option<String>,
    pub assigned_to: Option<Uuid>,
    pub last_channel: String,
    pub last_message_at: DateTime<Utc>,
    pub last_inbound_at: Option<DateTime<Utc>>,
    pub last_preview: String,
    pub unread: i32,
    pub comment_followup_at: Option<DateTime<Utc>>,
    pub comment_followup_id: Option<String>,
    pub created_at: DateTime<Utc>,
}
pub const CONV_COLS: &str = "id, contact_id, status, snoozed_until, handler, human_until, needs_human, handoff_reason, \
    assigned_to, last_channel, last_message_at, last_inbound_at, last_preview, unread, comment_followup_at, \
    comment_followup_id, created_at";

// ---------- Contacts & conversations ----------

pub async fn conversation_for_contact(db: &PgPool, contact_id: Uuid) -> AppResult<Uuid> {
    Ok(sqlx::query_scalar(
        "INSERT INTO conversations (contact_id) VALUES ($1) \
         ON CONFLICT (contact_id) DO UPDATE SET contact_id = EXCLUDED.contact_id RETURNING id",
    )
    .bind(contact_id)
    .fetch_one(db)
    .await?)
}

pub async fn get_contact(db: &PgPool, id: Uuid) -> AppResult<Contact> {
    sqlx::query_as(&format!("SELECT {CONTACT_COLS} FROM contacts WHERE id = $1"))
        .bind(id)
        .fetch_optional(db)
        .await?
        .ok_or_else(AppError::not_found)
}

pub async fn get_conversation(db: &PgPool, id: Uuid) -> AppResult<Conversation> {
    sqlx::query_as(&format!("SELECT {CONV_COLS} FROM conversations WHERE id = $1"))
        .bind(id)
        .fetch_optional(db)
        .await?
        .ok_or_else(AppError::not_found)
}

/// The app user's contact + conversation (created on first use).
pub async fn for_user(db: &PgPool, user_id: Uuid) -> AppResult<(Contact, Uuid)> {
    let c: Contact = sqlx::query_as(&format!(
        "INSERT INTO contacts (user_id, name, phone) SELECT id, COALESCE(name, ''), phone FROM users WHERE id = $1 \
         ON CONFLICT (user_id) DO UPDATE SET name = CASE WHEN contacts.name = '' THEN EXCLUDED.name ELSE contacts.name END, \
         phone = COALESCE(contacts.phone, EXCLUDED.phone) RETURNING {CONTACT_COLS}"
    ))
    .bind(user_id)
    .fetch_optional(db)
    .await?
    .ok_or_else(AppError::not_found)?;
    let conv = conversation_for_contact(db, c.id).await?;
    Ok((c, conv))
}

pub async fn for_psid(st: &AppState, psid: &str) -> AppResult<(Contact, Uuid)> {
    let existing: Option<Contact> = sqlx::query_as(&format!("SELECT {CONTACT_COLS} FROM contacts WHERE fb_psid = $1"))
        .bind(psid)
        .fetch_optional(&st.db)
        .await?;
    let c = match existing {
        Some(c) => c,
        None => {
            let name = facebook::profile_name(st, psid).await.unwrap_or_else(|| "Facebook user".into());
            sqlx::query_as(&format!(
                "INSERT INTO contacts (fb_psid, name) VALUES ($1, $2) \
                 ON CONFLICT (fb_psid) DO UPDATE SET fb_psid = EXCLUDED.fb_psid RETURNING {CONTACT_COLS}"
            ))
            .bind(psid)
            .bind(name)
            .fetch_one(&st.db)
            .await?
        }
    };
    let conv = conversation_for_contact(&st.db, c.id).await?;
    Ok((c, conv))
}

pub async fn for_commenter(db: &PgPool, fb_user_id: &str, name: &str) -> AppResult<(Contact, Uuid)> {
    let c: Contact = sqlx::query_as(&format!(
        "INSERT INTO contacts (fb_user_id, name) VALUES ($1, $2) \
         ON CONFLICT (fb_user_id) DO UPDATE SET name = CASE WHEN contacts.name = '' THEN EXCLUDED.name ELSE contacts.name END \
         RETURNING {CONTACT_COLS}"
    ))
    .bind(fb_user_id)
    .bind(if name.trim().is_empty() { "Facebook user" } else { name.trim() })
    .fetch_one(db)
    .await?;
    let conv = conversation_for_contact(db, c.id).await?;
    Ok((c, conv))
}

/// After a private reply we learn the commenter's Messenger id. If another contact already
/// has it, the two are merged (the Messenger contact keeps everything). Returns the conversation to use.
pub async fn link_psid(db: &PgPool, contact_id: Uuid, psid: &str) -> AppResult<Uuid> {
    let other: Option<Uuid> = sqlx::query_scalar("SELECT id FROM contacts WHERE fb_psid = $1 AND id <> $2")
        .bind(psid)
        .bind(contact_id)
        .fetch_optional(db)
        .await?;
    let Some(dst) = other else {
        sqlx::query("UPDATE contacts SET fb_psid = $2 WHERE id = $1 AND fb_psid IS NULL")
            .bind(contact_id)
            .bind(psid)
            .execute(db)
            .await?;
        return conversation_for_contact(db, contact_id).await;
    };
    merge_contacts(db, contact_id, dst).await
}

/// Move everything from `src` into `dst` and delete `src`. Returns dst's conversation.
pub async fn merge_contacts(db: &PgPool, src: Uuid, dst: Uuid) -> AppResult<Uuid> {
    let dst_conv = conversation_for_contact(db, dst).await?;
    let mut tx = db.begin().await?;
    let s: Contact = sqlx::query_as(&format!("SELECT {CONTACT_COLS} FROM contacts WHERE id = $1 FOR UPDATE"))
        .bind(src)
        .fetch_one(&mut *tx)
        .await?;
    if let Some(src_conv) = sqlx::query_scalar::<_, Uuid>("SELECT id FROM conversations WHERE contact_id = $1")
        .bind(src)
        .fetch_optional(&mut *tx)
        .await?
    {
        sqlx::query("UPDATE conv_messages SET conversation_id = $2 WHERE conversation_id = $1")
            .bind(src_conv)
            .bind(dst_conv)
            .execute(&mut *tx)
            .await?;
        sqlx::query("UPDATE support_tickets SET conversation_id = $2 WHERE conversation_id = $1")
            .bind(src_conv)
            .bind(dst_conv)
            .execute(&mut *tx)
            .await?;
    }
    sqlx::query("UPDATE support_tickets SET contact_id = $2 WHERE contact_id = $1")
        .bind(src)
        .bind(dst)
        .execute(&mut *tx)
        .await?;
    sqlx::query("UPDATE contacts SET fb_user_id = NULL, user_id = NULL, fb_psid = NULL WHERE id = $1")
        .bind(src)
        .execute(&mut *tx)
        .await?;
    sqlx::query(
        "UPDATE contacts SET fb_user_id = COALESCE(fb_user_id, $2), user_id = COALESCE(user_id, $3), \
         fb_psid = COALESCE(fb_psid, $4), phone = COALESCE(phone, $5), \
         name = CASE WHEN name IN ('', 'Facebook user') THEN $6 ELSE name END, \
         notes = CASE WHEN $7::text IS NULL THEN notes ELSE COALESCE(notes || E'\\n', '') || $7 END WHERE id = $1",
    )
    .bind(dst)
    .bind(&s.fb_user_id)
    .bind(s.user_id)
    .bind(&s.fb_psid)
    .bind(&s.phone)
    .bind(&s.name)
    .bind(&s.notes)
    .execute(&mut *tx)
    .await?;
    sqlx::query("DELETE FROM contacts WHERE id = $1").bind(src).execute(&mut *tx).await?;
    sqlx::query(
        "UPDATE conversations SET last_message_at = COALESCE((SELECT MAX(created_at) FROM conv_messages WHERE conversation_id = $1), last_message_at) WHERE id = $1",
    )
    .bind(dst_conv)
    .execute(&mut *tx)
    .await?;
    tx.commit().await?;
    Ok(dst_conv)
}

// ---------- Inbound ----------

pub struct Inbound {
    pub channel: &'static str,
    pub body: String,
    pub attachments: Value,
    pub meta: Value,
    pub external_id: Option<String>,
}

/// Store a customer message and wake the agent. Returns None for a duplicate (Facebook retries).
pub async fn record_inbound(st: &AppState, conv_id: Uuid, inb: Inbound) -> AppResult<Option<Uuid>> {
    let id: Option<Uuid> = sqlx::query_scalar(
        "INSERT INTO conv_messages (conversation_id, direction, author, channel, body, attachments, meta, external_id) \
         VALUES ($1, 'in', 'customer', $2, $3, $4, $5, $6) ON CONFLICT (external_id) DO NOTHING RETURNING id",
    )
    .bind(conv_id)
    .bind(inb.channel)
    .bind(&inb.body)
    .bind(&inb.attachments)
    .bind(&inb.meta)
    .bind(&inb.external_id)
    .fetch_optional(&st.db)
    .await?;
    let Some(id) = id else { return Ok(None) };
    let preview = if inb.body.trim().is_empty() { "📷 Photo".to_string() } else { preview_of(&inb.body) };
    sqlx::query(
        "UPDATE conversations SET last_channel = $2, last_message_at = now(), last_inbound_at = now(), last_preview = $3, \
         unread = unread + 1, status = 'open', snoozed_until = NULL, \
         comment_followup_at = CASE WHEN $2 = 'fb_comment' THEN comment_followup_at ELSE NULL END WHERE id = $1",
    )
    .bind(conv_id)
    .bind(inb.channel)
    .bind(preview)
    .execute(&st.db)
    .await?;
    agent::schedule(st.clone(), conv_id, id);
    Ok(Some(id))
}

fn preview_of(s: &str) -> String {
    let one_line = s.split_whitespace().collect::<Vec<_>>().join(" ");
    let mut p: String = one_line.chars().take(120).collect();
    if one_line.chars().count() > 120 {
        p.push('…');
    }
    p
}

// ---------- Outbound ----------

pub struct OutMsg {
    /// ai | staff | system
    pub author: &'static str,
    pub author_user_id: Option<Uuid>,
    /// text | cards | choices | bill
    pub kind: &'static str,
    pub body: String,
    pub meta: Value,
}

fn plain_text_of(out: &OutMsg) -> String {
    match out.kind {
        "cards" => {
            let mut t = out.body.clone();
            for c in out.meta.get("cards").and_then(Value::as_array).into_iter().flatten() {
                let title = c.get("title").and_then(Value::as_str).unwrap_or("");
                let sub = c.get("subtitle").and_then(Value::as_str).unwrap_or("");
                t.push_str(&format!("\n• {title} — {sub}"));
            }
            t.trim().to_string()
        }
        "choices" => {
            let mut t = out.body.clone();
            for (i, o) in out.meta.get("options").and_then(Value::as_array).into_iter().flatten().enumerate() {
                t.push_str(&format!("\n{}. {}", i + 1, o.as_str().unwrap_or("")));
            }
            t
        }
        _ => out.body.clone(),
    }
}

async fn send_messenger(st: &AppState, psid: &str, out: &OutMsg) -> Result<Vec<String>, String> {
    match out.kind {
        "cards" => {
            let cards: Vec<Card> = out
                .meta
                .get("cards")
                .and_then(Value::as_array)
                .into_iter()
                .flatten()
                .map(|c| Card {
                    title: c.get("title").and_then(Value::as_str).unwrap_or("").to_string(),
                    subtitle: c.get("subtitle").and_then(Value::as_str).unwrap_or("").to_string(),
                    image_url: c.get("image_url").and_then(Value::as_str).map(str::to_string),
                    want_payload: format!("WANT:{}", c.get("service_id").and_then(Value::as_str).unwrap_or("")),
                    details_url: None,
                })
                .collect();
            let mut ids = Vec::new();
            if !out.body.trim().is_empty() {
                ids.extend(facebook::send(st, psid, Outgoing::Text(&out.body)).await?);
            }
            ids.extend(facebook::send(st, psid, Outgoing::Cards(&cards)).await?);
            Ok(ids)
        }
        "choices" => {
            let options: Vec<String> = out
                .meta
                .get("options")
                .and_then(Value::as_array)
                .into_iter()
                .flatten()
                .filter_map(|o| o.as_str().map(str::to_string))
                .collect();
            facebook::send(st, psid, Outgoing::Choices { text: &out.body, options: &options }).await
        }
        _ => facebook::send(st, psid, Outgoing::Text(&out.body)).await,
    }
}

/// Store an outgoing message and send it on the customer's current channel.
/// Returns the stored message id (delivery errors are kept on the row, not returned).
pub async fn deliver(st: &AppState, conv_id: Uuid, out: OutMsg) -> AppResult<Uuid> {
    let conv = get_conversation(&st.db, conv_id).await?;
    let mut contact = get_contact(&st.db, conv.contact_id).await?;
    let mut conv_id = conv_id;
    let mut channel = conv.last_channel.as_str();
    let mut result: Result<Vec<String>, String> = Ok(vec![]);

    if channel == "fb_comment" && contact.fb_psid.is_none() {
        // First contact after a comment: a private reply opens their Messenger inbox.
        let comment_id: Option<String> = sqlx::query_scalar(
            "SELECT meta->>'comment_id' FROM conv_messages WHERE conversation_id = $1 AND direction = 'in' \
             AND channel = 'fb_comment' ORDER BY created_at DESC LIMIT 1",
        )
        .bind(conv_id)
        .fetch_optional(&st.db)
        .await?
        .flatten();
        let already: bool = sqlx::query_scalar(
            "SELECT EXISTS (SELECT 1 FROM conv_messages WHERE conversation_id = $1 AND direction = 'out' \
             AND meta->>'private_reply_to' = $2)",
        )
        .bind(conv_id)
        .bind(&comment_id)
        .fetch_one(&st.db)
        .await?;
        match comment_id {
            Some(cid) if !already => {
                result = facebook::private_reply(st, &cid, &plain_text_of(&out)).await.map(|(mid, psid)| {
                    if let Some(p) = psid {
                        contact.fb_psid = Some(p);
                    }
                    mid.into_iter().collect()
                });
                channel = "messenger";
                let mut out_meta = out.meta.clone();
                out_meta["private_reply_to"] = json!(cid);
                let id = store_out(st, conv_id, channel, &OutMsg { meta: out_meta, ..out }, &result).await?;
                if let Some(p) = contact.fb_psid.clone() {
                    conv_id = link_psid(&st.db, contact.id, &p).await?;
                    sqlx::query("UPDATE conversations SET last_channel = 'messenger' WHERE id = $1").bind(conv_id).execute(&st.db).await?;
                }
                return Ok(id);
            }
            _ => {
                result = Err("This person has not messaged the Page yet; reply on the comment instead".into());
            }
        }
    } else if channel == "fb_comment" || channel == "messenger" {
        channel = "messenger";
        match contact.fb_psid.as_deref() {
            Some(psid) => result = send_messenger(st, psid, &out).await,
            None => result = Err("No Messenger thread for this contact".into()),
        }
    } else {
        channel = "app";
    }
    store_out(st, conv_id, channel, &out, &result).await
}

async fn store_out(st: &AppState, conv_id: Uuid, channel: &str, out: &OutMsg, result: &Result<Vec<String>, String>) -> AppResult<Uuid> {
    let (external_id, extra, error) = match result {
        Ok(ids) => (ids.first().cloned(), ids.iter().skip(1).cloned().collect::<Vec<_>>(), None),
        Err(e) => (None, vec![], Some(e.clone())),
    };
    let mut meta = out.meta.clone();
    if !extra.is_empty() {
        meta["extra_ids"] = json!(extra);
    }
    let id: Uuid = sqlx::query_scalar(
        "INSERT INTO conv_messages (conversation_id, direction, author, author_user_id, channel, kind, body, meta, external_id, error) \
         VALUES ($1, 'out', $2, $3, $4, $5, $6, $7, $8, $9) RETURNING id",
    )
    .bind(conv_id)
    .bind(out.author)
    .bind(out.author_user_id)
    .bind(channel)
    .bind(out.kind)
    .bind(&out.body)
    .bind(&meta)
    .bind(&external_id)
    .bind(&error)
    .fetch_one(&st.db)
    .await?;
    let preview = preview_of(&plain_text_of(out));
    sqlx::query(
        "UPDATE conversations SET last_message_at = now(), last_preview = $2, \
         unread = CASE WHEN $3 = 'staff' THEN 0 ELSE unread END, \
         needs_human = CASE WHEN $3 = 'staff' THEN false ELSE needs_human END WHERE id = $1",
    )
    .bind(conv_id)
    .bind(preview)
    .bind(out.author)
    .execute(&st.db)
    .await?;
    Ok(id)
}

/// An internal line in the conversation (never sent to the customer).
pub async fn event(db: &PgPool, conv_id: Uuid, kind: &'static str, text: &str, by: Option<Uuid>) -> AppResult<()> {
    sqlx::query(
        "INSERT INTO conv_messages (conversation_id, direction, author, author_user_id, channel, kind, body) \
         VALUES ($1, 'internal', $2, $3, 'internal', $4, $5)",
    )
    .bind(conv_id)
    .bind(if by.is_some() { "staff" } else { "system" })
    .bind(by)
    .bind(kind)
    .bind(text)
    .execute(db)
    .await?;
    Ok(())
}

// ---------- Staff control ----------

pub async fn human_timeout(db: &PgPool) -> i32 {
    sqlx::query_scalar("SELECT human_timeout_minutes FROM ai_settings").fetch_one(db).await.unwrap_or(30)
}

/// `human` pauses the AI (for `minutes`, or until handed back when None); `ai` gives the chat back.
pub async fn set_handler(st: &AppState, conv_id: Uuid, handler: &str, minutes: Option<i32>, by: Option<Uuid>) -> AppResult<()> {
    sqlx::query(
        "UPDATE conversations SET handler = $2, \
         human_until = CASE WHEN $2 = 'human' AND $3::int IS NOT NULL THEN now() + make_interval(mins => $3) ELSE NULL END, \
         needs_human = CASE WHEN $2 = 'ai' THEN false ELSE needs_human END WHERE id = $1",
    )
    .bind(conv_id)
    .bind(handler)
    .bind(minutes)
    .execute(&st.db)
    .await?;
    let text = if handler == "human" {
        match minutes {
            Some(m) => format!("AI paused — a team member is replying (AI returns in {m} min unless handed back)."),
            None => "AI paused — a team member is handling this chat.".to_string(),
        }
    } else {
        "AI resumed — the agent is answering again.".to_string()
    };
    event(&st.db, conv_id, "event", &text, by).await
}

/// "." toggles the AI; any other text is a staff reply and pauses the AI for the timeout.
pub async fn staff_send(st: &AppState, conv_id: Uuid, staff_id: Uuid, text: &str) -> AppResult<Option<Uuid>> {
    let conv = get_conversation(&st.db, conv_id).await?;
    let timeout = human_timeout(&st.db).await;
    if text.trim() == "." {
        let next = if conv.handler == "ai" { "human" } else { "ai" };
        set_handler(st, conv_id, next, (next == "human").then_some(timeout), Some(staff_id)).await?;
        return Ok(None);
    }
    if conv.handler == "ai" {
        set_handler(st, conv_id, "human", Some(timeout), Some(staff_id)).await?;
    } else {
        // Keep the pause going while staff keeps talking.
        sqlx::query("UPDATE conversations SET human_until = CASE WHEN human_until IS NULL THEN NULL ELSE now() + make_interval(mins => $2) END WHERE id = $1")
            .bind(conv_id)
            .bind(timeout)
            .execute(&st.db)
            .await?;
    }
    let id = deliver(
        st,
        conv_id,
        OutMsg { author: "staff", author_user_id: Some(staff_id), kind: "text", body: text.trim().to_string(), meta: json!({}) },
    )
    .await?;
    Ok(Some(id))
}

/// A message the Page sent that we did not send through the API: a staff member typed in
/// Meta Business Suite / Messenger. "." toggles the AI there too.
pub async fn record_page_echo(st: &AppState, psid: &str, mid: &str, text: &str) -> AppResult<()> {
    let ours: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM conv_messages WHERE external_id = $1 OR meta->'extra_ids' ? $1)",
    )
    .bind(mid)
    .fetch_one(&st.db)
    .await?;
    if ours {
        return Ok(());
    }
    // Facebook may deliver the echo before our insert finishes: give it a moment, then check again.
    tokio::time::sleep(Duration::from_millis(1500)).await;
    let ours: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM conv_messages WHERE external_id = $1 OR meta->'extra_ids' ? $1)",
    )
    .bind(mid)
    .fetch_one(&st.db)
    .await?;
    if ours {
        return Ok(());
    }
    let (_, conv_id) = for_psid(st, psid).await?;
    let conv = get_conversation(&st.db, conv_id).await?;
    let timeout = human_timeout(&st.db).await;
    if text.trim() == "." {
        let next = if conv.handler == "ai" { "human" } else { "ai" };
        return set_handler(st, conv_id, next, (next == "human").then_some(timeout), None).await;
    }
    sqlx::query(
        "INSERT INTO conv_messages (conversation_id, direction, author, channel, kind, body, external_id, meta) \
         VALUES ($1, 'out', 'staff', 'messenger', 'text', $2, $3, '{\"via\":\"business_suite\"}') ON CONFLICT (external_id) DO NOTHING",
    )
    .bind(conv_id)
    .bind(text)
    .bind(mid)
    .execute(&st.db)
    .await?;
    sqlx::query("UPDATE conversations SET last_message_at = now(), last_preview = $2, unread = 0, needs_human = false WHERE id = $1")
        .bind(conv_id)
        .bind(preview_of(text))
        .execute(&st.db)
        .await?;
    if conv.handler == "ai" {
        set_handler(st, conv_id, "human", Some(timeout), None).await?;
    }
    Ok(())
}

/// Tell the assigned team member, or every admin, about this chat.
pub async fn notify_team(st: &AppState, conv_id: Uuid, title_en: &str, body_en: &str, title_bn: &str, body_bn: &str) {
    let r: AppResult<()> = async {
        let conv = get_conversation(&st.db, conv_id).await?;
        let mut conn = st.db.acquire().await?;
        let m = Msg::new("inbox.attention", title_en, body_en, title_bn, body_bn, json!({ "conversation_id": conv_id }));
        match conv.assigned_to {
            Some(u) => notify::user(&mut conn, u, &m).await,
            None => notify::admins(&mut conn, Uuid::nil(), &m).await,
        }
    }
    .await;
    if let Err(e) = r {
        tracing::warn!(?e, "notify_team failed");
    }
}

// ---------- Background jobs (every 30 s) ----------

pub async fn background_loop(st: AppState) {
    let mut tick = tokio::time::interval(Duration::from_secs(30));
    loop {
        tick.tick().await;
        if let Err(e) = background_once(&st).await {
            tracing::warn!(?e, "inbox background job failed");
        }
    }
}

async fn background_once(st: &AppState) -> AppResult<()> {
    // 1. Snoozed chats come back at the chosen time.
    let woke: Vec<(Uuid, String)> = sqlx::query_as(
        "UPDATE conversations c SET status = 'open', snoozed_until = NULL FROM contacts k \
         WHERE c.status = 'snoozed' AND c.snoozed_until <= now() AND k.id = c.contact_id RETURNING c.id, k.name",
    )
    .fetch_all(&st.db)
    .await?;
    for (id, name) in woke {
        event(&st.db, id, "event", "Snooze over — this chat is back in the inbox.", None).await?;
        notify_team(st, id, &format!("Reminder: chat with {name}"), "You asked to be reminded about this chat.", &format!("মনে করিয়ে দিচ্ছি: {name}"), "এই চ্যাটটি দেখার কথা ছিল।").await;
    }

    // 2. Staff forgot to hand back: the AI returns after the timeout.
    let back: Vec<Uuid> = sqlx::query_scalar(
        "UPDATE conversations SET handler = 'ai', human_until = NULL WHERE handler = 'human' AND human_until <= now() RETURNING id",
    )
    .fetch_all(&st.db)
    .await?;
    for id in back {
        event(&st.db, id, "event", "AI resumed automatically (the team member's time ran out).", None).await?;
    }

    // 3. Commented but never answered in the inbox: one reminder on the comment.
    let due: Vec<(Uuid, String)> = sqlx::query_as(
        "UPDATE conversations SET comment_followup_at = NULL WHERE comment_followup_at <= now() AND comment_followup_id IS NOT NULL \
         RETURNING id, comment_followup_id",
    )
    .fetch_all(&st.db)
    .await?;
    for (conv_id, comment_id) in due {
        let text = "আপনার ইনবক্সে বিস্তারিত পাঠানো হয়েছে 📩 একবার দেখে নিন, কোনো প্রশ্ন থাকলে সেখানেই জানাবেন।";
        let res = facebook::reply_to_comment(st, &comment_id, text).await;
        sqlx::query(
            "INSERT INTO conv_messages (conversation_id, direction, author, channel, kind, body, meta, external_id, error) \
             VALUES ($1, 'out', 'system', 'fb_comment', 'comment_reply', $2, $3, $4, $5)",
        )
        .bind(conv_id)
        .bind(text)
        .bind(json!({ "comment_id": comment_id, "followup": true }))
        .bind(res.as_ref().ok().cloned().flatten())
        .bind(res.err())
        .execute(&st.db)
        .await?;
    }
    Ok(())
}
