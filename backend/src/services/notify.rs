//! In-app notifications (stored in `notifications`, in each user's language) and SMS.
//! TODO: push delivery through FCM using `device_tokens`.

use serde_json::Value;
use sqlx::PgConnection;
use uuid::Uuid;

use crate::{error::AppResult, models::Lang, state::AppState};

pub struct Msg {
    pub kind: &'static str,
    pub title_en: String,
    pub body_en: String,
    pub title_bn: String,
    pub body_bn: String,
    pub data: Value,
}

impl Msg {
    pub fn new(
        kind: &'static str,
        title_en: impl Into<String>,
        body_en: impl Into<String>,
        title_bn: impl Into<String>,
        body_bn: impl Into<String>,
        data: Value,
    ) -> Self {
        Self {
            kind,
            title_en: title_en.into(),
            body_en: body_en.into(),
            title_bn: title_bn.into(),
            body_bn: body_bn.into(),
            data,
        }
    }
}

const INSERT_FROM_USERS: &str = "INSERT INTO notifications (user_id, type, title, body, data) \
     SELECT id, $2, CASE WHEN language = 'en' THEN $3 ELSE $4 END, \
     CASE WHEN language = 'en' THEN $5 ELSE $6 END, $7 FROM users WHERE ";

async fn insert(conn: &mut PgConnection, filter: &str, id: Uuid, m: &Msg) -> AppResult<()> {
    let sql = format!("{INSERT_FROM_USERS}{filter}");
    sqlx::query(&sql)
        .bind(id)
        .bind(m.kind)
        .bind(&m.title_en)
        .bind(&m.title_bn)
        .bind(&m.body_en)
        .bind(&m.body_bn)
        .bind(&m.data)
        .execute(conn)
        .await?;
    Ok(())
}

/// Notify one user.
pub async fn user(conn: &mut PgConnection, user_id: Uuid, m: &Msg) -> AppResult<()> {
    insert(conn, "id = $1", user_id, m).await
}

/// Notify every active admin except `except` (the admin who did the action, if any).
pub async fn admins(conn: &mut PgConnection, except: Uuid, m: &Msg) -> AppResult<()> {
    insert(conn, "role = 'admin' AND status = 'active' AND id <> $1", except, m).await
}

/// Send an SMS in the user's language. Call after the transaction commits; failures are logged, not returned.
pub async fn sms_user(st: &AppState, user_id: Uuid, text_en: &str, text_bn: &str) {
    let row: Result<Option<(String, Lang)>, _> = sqlx::query_as("SELECT phone, language FROM users WHERE id = $1")
        .bind(user_id)
        .fetch_optional(&st.db)
        .await;
    match row {
        Ok(Some((phone, lang))) => {
            let text = if lang == Lang::En { text_en } else { text_bn };
            if let Err(e) = st.sms.send(&phone, text).await {
                tracing::warn!(error = %e, %user_id, "SMS failed");
            }
        }
        Ok(None) => {}
        Err(e) => tracing::warn!(error = %e, %user_id, "SMS lookup failed"),
    }
}
