//! UC-01: phone + OTP login, token refresh, profile.

use axum::{
    extract::State,
    http::StatusCode,
    response::{IntoResponse, Response},
    Json,
};
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::{jwt, otp, AuthUser},
    error::{AppError, AppResult},
    models::{DevicePlatform, Lang, Role, User, UserStatus, USER_COLS},
    state::AppState,
    util::{non_empty, normalize_phone},
};

fn parse_phone(raw: &str) -> AppResult<String> {
    normalize_phone(raw).ok_or_else(|| AppError::bad("INVALID_PHONE", "Enter a valid Bangladeshi mobile number"))
}

#[derive(Deserialize)]
pub struct OtpRequest {
    phone: String,
}

pub async fn request_otp(State(st): State<AppState>, Json(b): Json<OtpRequest>) -> AppResult<Response> {
    let phone = parse_phone(&b.phone)?;
    let recent: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM otp_codes WHERE phone = $1 AND created_at > now() - interval '15 minutes'",
    )
    .bind(&phone)
    .fetch_one(&st.db)
    .await?;
    if recent >= otp::OTP_MAX_PER_15_MIN {
        return Err(AppError::too_many("OTP_RATE_LIMITED", "Too many codes requested. Try again in 15 minutes."));
    }
    let code = otp::generate_code();
    sqlx::query("INSERT INTO otp_codes (phone, code_hash, expires_at) VALUES ($1, $2, now() + make_interval(mins => $3))")
        .bind(&phone)
        .bind(otp::hash(&code, &st.cfg.otp_pepper))
        .bind(otp::OTP_TTL_MINUTES)
        .execute(&st.db)
        .await?;
    st.sms
        .send(&phone, &format!("Janata Service Point code: {code}. Valid for {} minutes. Do not share it.", otp::OTP_TTL_MINUTES))
        .await?;
    if st.sms.is_dev() {
        // Development only (SMS_PROVIDER=log): no real SMS is sent, so hand the code to the client.
        return Ok(Json(serde_json::json!({ "dev_code": code })).into_response());
    }
    Ok(StatusCode::NO_CONTENT.into_response())
}

#[derive(Deserialize)]
pub struct DeviceIn {
    fcm_token: String,
    platform: DevicePlatform,
}

#[derive(Deserialize)]
pub struct OtpVerify {
    phone: String,
    code: String,
    device: Option<DeviceIn>,
}

#[derive(Serialize)]
pub struct TokenOut {
    access_token: String,
    refresh_token: String,
    expires_in: i64,
    user: User,
    is_new: bool,
}

#[derive(FromRow)]
struct OtpRow {
    id: Uuid,
    code_hash: String,
    expires_at: DateTime<Utc>,
    attempts: i16,
}

pub async fn verify_otp(State(st): State<AppState>, Json(b): Json<OtpVerify>) -> AppResult<Json<TokenOut>> {
    let phone = parse_phone(&b.phone)?;
    let row: Option<OtpRow> = sqlx::query_as(
        "SELECT id, code_hash, expires_at, attempts FROM otp_codes \
         WHERE phone = $1 AND consumed_at IS NULL ORDER BY created_at DESC LIMIT 1",
    )
    .bind(&phone)
    .fetch_optional(&st.db)
    .await?;
    let otp_row = match row {
        Some(r) if r.expires_at > Utc::now() => r,
        _ => return Err(AppError::bad("OTP_EXPIRED", "The code has expired. Request a new one.")),
    };
    if otp_row.attempts >= otp::OTP_MAX_ATTEMPTS {
        return Err(AppError::bad("OTP_TOO_MANY_ATTEMPTS", "Too many wrong attempts. Request a new code."));
    }
    if otp::hash(b.code.trim(), &st.cfg.otp_pepper) != otp_row.code_hash {
        sqlx::query("UPDATE otp_codes SET attempts = attempts + 1 WHERE id = $1")
            .bind(otp_row.id)
            .execute(&st.db)
            .await?;
        return Err(AppError::bad("OTP_INVALID", "Wrong code"));
    }
    sqlx::query("UPDATE otp_codes SET consumed_at = now() WHERE id = $1")
        .bind(otp_row.id)
        .execute(&st.db)
        .await?;

    // Unknown phone -> new customer. Workers and admins are only created by an admin / config.
    let existing: Option<User> = sqlx::query_as(&format!("SELECT {USER_COLS} FROM users WHERE phone = $1"))
        .bind(&phone)
        .fetch_optional(&st.db)
        .await?;
    let user = match existing {
        Some(u) => u,
        None => {
            sqlx::query_as(&format!("INSERT INTO users (phone) VALUES ($1) RETURNING {USER_COLS}"))
                .bind(&phone)
                .fetch_one(&st.db)
                .await?
        }
    };
    if user.status == UserStatus::Blocked {
        return Err(AppError::forbidden("USER_BLOCKED", "This account is blocked. Contact the admin."));
    }
    sqlx::query("UPDATE users SET last_login_at = now() WHERE id = $1").bind(user.id).execute(&st.db).await?;
    if let Some(d) = b.device {
        save_device(&st, user.id, &d.fcm_token, d.platform).await?;
    }
    let is_new = user.name.is_none();
    Ok(Json(issue_tokens(&st, user, is_new).await?))
}

// ---------- Development login ----------

pub const DEMO_WORKER_PHONE: &str = "+8801800000001";
pub const DEMO_CUSTOMER_PHONE: &str = "+8801900000001";
pub const DEMO_ADMIN_PHONE: &str = "+8801700000000";

#[derive(Serialize)]
pub struct MetaOut {
    dev_login: bool,
    sms_test_mode: bool,
}

/// Public: tells the app which development helpers are switched on.
pub async fn meta(State(st): State<AppState>) -> Json<MetaOut> {
    Json(MetaOut { dev_login: st.cfg.dev_login, sms_test_mode: st.sms.is_dev() })
}

#[derive(Deserialize)]
pub struct DevLoginIn {
    role: Role,
}

/// DEV_LOGIN=true only: log in as a demo account without OTP.
/// The demo worker is (re)given every active service as a skill so they can take any job.
pub async fn dev_login(State(st): State<AppState>, Json(b): Json<DevLoginIn>) -> AppResult<Json<TokenOut>> {
    if !st.cfg.dev_login {
        return Err(AppError::not_found());
    }
    let mut tx = st.db.begin().await?;
    let (phone, name) = match b.role {
        Role::Admin => (st.cfg.admin_phones.first().map(String::as_str).unwrap_or(DEMO_ADMIN_PHONE), "Admin"),
        Role::Worker => (DEMO_WORKER_PHONE, "Demo Worker"),
        Role::Customer => (DEMO_CUSTOMER_PHONE, "Demo Customer"),
    };
    let user: User = sqlx::query_as(&format!(
        "INSERT INTO users (phone, name, role) VALUES ($1, $2, $3) \
         ON CONFLICT (phone) DO UPDATE SET role = EXCLUDED.role, status = 'active', name = COALESCE(users.name, EXCLUDED.name) \
         RETURNING {USER_COLS}"
    ))
    .bind(phone)
    .bind(name)
    .bind(b.role)
    .fetch_one(&mut *tx)
    .await?;
    if b.role == Role::Worker {
        sqlx::query("INSERT INTO workers (user_id, notes) VALUES ($1, 'Demo worker (dev login)') ON CONFLICT (user_id) DO UPDATE SET is_active = true")
            .bind(user.id)
            .execute(&mut *tx)
            .await?;
        sqlx::query("INSERT INTO worker_skills (worker_id, service_id) SELECT $1, id FROM services WHERE is_active ON CONFLICT DO NOTHING")
            .bind(user.id)
            .execute(&mut *tx)
            .await?;
    }
    tx.commit().await?;
    tracing::warn!(role = ?b.role, %phone, "DEV LOGIN used");
    Ok(Json(issue_tokens(&st, user, false).await?))
}

async fn issue_tokens(st: &AppState, user: User, is_new: bool) -> AppResult<TokenOut> {
    let access_token = jwt::sign(&st.cfg.jwt_secret, user.id, user.role)?;
    let refresh_token = otp::random_token();
    sqlx::query(
        "INSERT INTO refresh_tokens (user_id, token_hash, expires_at) VALUES ($1, $2, now() + make_interval(days => $3))",
    )
    .bind(user.id)
    .bind(otp::hash(&refresh_token, &st.cfg.otp_pepper))
    .bind(jwt::REFRESH_TTL_DAYS)
    .execute(&st.db)
    .await?;
    Ok(TokenOut { access_token, refresh_token, expires_in: jwt::ACCESS_TTL_SECS, user, is_new })
}

#[derive(Deserialize)]
pub struct RefreshIn {
    refresh_token: String,
}

pub async fn refresh(State(st): State<AppState>, Json(b): Json<RefreshIn>) -> AppResult<Json<TokenOut>> {
    // Rotation: the old token is revoked in the same statement that validates it.
    let user_id: Option<Uuid> = sqlx::query_scalar(
        "UPDATE refresh_tokens SET revoked_at = now() \
         WHERE token_hash = $1 AND revoked_at IS NULL AND expires_at > now() RETURNING user_id",
    )
    .bind(otp::hash(&b.refresh_token, &st.cfg.otp_pepper))
    .fetch_optional(&st.db)
    .await?;
    let user_id = user_id.ok_or_else(AppError::unauthorized)?;
    let user: User = sqlx::query_as(&format!("SELECT {USER_COLS} FROM users WHERE id = $1"))
        .bind(user_id)
        .fetch_one(&st.db)
        .await?;
    if user.status == UserStatus::Blocked {
        return Err(AppError::forbidden("USER_BLOCKED", "This account is blocked. Contact the admin."));
    }
    Ok(Json(issue_tokens(&st, user, false).await?))
}

pub async fn logout(State(st): State<AppState>, me: AuthUser, Json(b): Json<RefreshIn>) -> AppResult<StatusCode> {
    sqlx::query("UPDATE refresh_tokens SET revoked_at = now() WHERE token_hash = $1 AND user_id = $2")
        .bind(otp::hash(&b.refresh_token, &st.cfg.otp_pepper))
        .bind(me.id)
        .execute(&st.db)
        .await?;
    Ok(StatusCode::NO_CONTENT)
}

#[derive(Serialize, FromRow)]
pub struct WorkerSelf {
    is_available: bool,
    is_active: bool,
    avg_rating: rust_decimal::Decimal,
    rating_count: i32,
    completed_jobs: i32,
    home_area_id: Option<Uuid>,
}

#[derive(Serialize)]
pub struct MeOut {
    #[serde(flatten)]
    user: User,
    #[serde(skip_serializing_if = "Option::is_none")]
    worker: Option<WorkerSelf>,
}

async fn load_me(st: &AppState, id: Uuid) -> AppResult<MeOut> {
    let user: User = sqlx::query_as(&format!("SELECT {USER_COLS} FROM users WHERE id = $1"))
        .bind(id)
        .fetch_optional(&st.db)
        .await?
        .ok_or_else(AppError::unauthorized)?;
    let worker = if user.role == Role::Worker {
        sqlx::query_as(
            "SELECT is_available, is_active, avg_rating, rating_count, completed_jobs, home_area_id FROM workers WHERE user_id = $1",
        )
        .bind(id)
        .fetch_optional(&st.db)
        .await?
    } else {
        None
    };
    Ok(MeOut { user, worker })
}

pub async fn me(State(st): State<AppState>, me: AuthUser) -> AppResult<Json<MeOut>> {
    Ok(Json(load_me(&st, me.id).await?))
}

#[derive(Deserialize)]
pub struct UpdateMe {
    name: Option<String>,
    language: Option<Lang>,
    photo_url: Option<String>,
}

pub async fn update_me(State(st): State<AppState>, me: AuthUser, Json(b): Json<UpdateMe>) -> AppResult<Json<MeOut>> {
    sqlx::query(
        // photo_url: omitted = keep, "" = remove, otherwise set.
        "UPDATE users SET name = COALESCE($2, name), language = COALESCE($3, language), \
         photo_url = CASE WHEN $4::text = '' THEN NULL ELSE COALESCE($4, photo_url) END WHERE id = $1",
    )
    .bind(me.id)
    .bind(non_empty(b.name))
    .bind(b.language)
    .bind(b.photo_url.map(|p| p.trim().to_string()))
    .execute(&st.db)
    .await?;
    Ok(Json(load_me(&st, me.id).await?))
}

async fn save_device(st: &AppState, user_id: Uuid, token: &str, platform: DevicePlatform) -> AppResult<()> {
    sqlx::query(
        "INSERT INTO device_tokens (user_id, fcm_token, platform) VALUES ($1, $2, $3) \
         ON CONFLICT (fcm_token) DO UPDATE SET user_id = EXCLUDED.user_id, platform = EXCLUDED.platform, updated_at = now()",
    )
    .bind(user_id)
    .bind(token)
    .bind(platform)
    .execute(&st.db)
    .await?;
    Ok(())
}

pub async fn put_device_token(State(st): State<AppState>, me: AuthUser, Json(d): Json<DeviceIn>) -> AppResult<StatusCode> {
    let token = crate::util::required(&d.fcm_token, "fcm_token")?;
    save_device(&st, me.id, &token, d.platform).await?;
    Ok(StatusCode::NO_CONTENT)
}
