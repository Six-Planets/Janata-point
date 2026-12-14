use anyhow::{bail, Context};

use crate::util::normalize_phone;

pub struct Config {
    pub database_url: String,
    pub bind_addr: String,
    pub jwt_secret: String,
    pub otp_pepper: String,
    /// Phones that are always made admins at startup (bootstrap the first admin).
    pub admin_phones: Vec<String>,
    pub sms_provider: String,
    /// Empty = allow any origin (development only).
    pub cors_origins: Vec<String>,
    pub db_max_connections: u32,
    /// One-tap login as demo admin/worker/customer. Development only; requires SMS_PROVIDER=log.
    pub dev_login: bool,
    /// Where uploaded photos are stored (served at /v1/files/...).
    pub upload_dir: String,
    /// Facebook Page / Meta Messenger webhook verification token (`FB_VERIFY_TOKEN`).
    pub fb_verify_token: String,
    /// Facebook Page access token for outbound Messenger replies (`FB_PAGE_ACCESS_TOKEN`).
    pub fb_page_access_token: String,
    /// Meta App secret: verifies the `X-Hub-Signature-256` header on webhooks (`FB_APP_SECRET`).
    pub fb_app_secret: String,
    /// Our Facebook Page id, to ignore our own comments (`FB_PAGE_ID`, optional).
    pub fb_page_id: String,
    pub fb_graph_base: String,
    /// Meta App id (`FB_APP_ID`): with FB_APP_SECRET, lets the app check which permissions the token has.
    pub fb_app_id: String,
    /// AI agent (Claude). Empty key = agent off; chats go to the team.
    pub anthropic_api_key: String,
    pub anthropic_base_url: String,
    pub ai_model: String,
    /// low | medium | high | xhigh | max
    pub ai_effort: String,
    /// Wait this long after a customer message so several quick messages get one reply.
    pub ai_debounce_ms: u64,
    /// For showing AI cost in taka.
    pub usd_to_bdt: f64,
    /// Public https address of this server (e.g. https://janata.example.com), so Messenger can load
    /// service pictures. Empty = cards are sent without pictures.
    pub public_base_url: String,
}

fn var(key: &str) -> anyhow::Result<String> {
    std::env::var(key).with_context(|| format!("missing environment variable {key}"))
}

fn var_or(key: &str, default: &str) -> String {
    std::env::var(key).unwrap_or_else(|_| default.to_string())
}

fn list(key: &str) -> Vec<String> {
    var_or(key, "")
        .split(',')
        .map(|s| s.trim().to_string())
        .filter(|s| !s.is_empty())
        .collect()
}

impl Config {
    pub fn from_env() -> anyhow::Result<Self> {
        let jwt_secret = var("JWT_SECRET")?;
        if jwt_secret.len() < 32 {
            bail!("JWT_SECRET must be at least 32 characters");
        }
        let otp_pepper = var("OTP_PEPPER")?;
        if otp_pepper.len() < 16 {
            bail!("OTP_PEPPER must be at least 16 characters");
        }
        let mut admin_phones = Vec::new();
        for raw in list("ADMIN_PHONES") {
            match normalize_phone(&raw) {
                Some(p) => admin_phones.push(p),
                None => bail!("ADMIN_PHONES contains an invalid phone number: {raw}"),
            }
        }
        let sms_provider = var_or("SMS_PROVIDER", "log");
        let dev_login = matches!(var_or("DEV_LOGIN", "false").to_lowercase().as_str(), "true" | "1" | "yes");
        if dev_login && sms_provider != "log" {
            bail!("DEV_LOGIN=true is only allowed with SMS_PROVIDER=log (development). Turn it off in production.");
        }
        Ok(Self {
            dev_login,
            upload_dir: var_or("UPLOAD_DIR", "./uploads"),
            database_url: var("DATABASE_URL")?,
            bind_addr: std::env::var("BIND_ADDR").unwrap_or_else(|_| {
                let port = std::env::var("PORT").unwrap_or_else(|_| "8080".to_string());
                format!("0.0.0.0:{port}")
            }),
            jwt_secret,
            otp_pepper,
            admin_phones,
            sms_provider,
            cors_origins: list("CORS_ORIGINS"),
            db_max_connections: var_or("DB_MAX_CONNECTIONS", "10").parse().context("DB_MAX_CONNECTIONS")?,
            fb_verify_token: var_or("FB_VERIFY_TOKEN", "janata-fb-verify"),
            fb_page_access_token: var_or("FB_PAGE_ACCESS_TOKEN", ""),
            fb_app_secret: var_or("FB_APP_SECRET", ""),
            fb_page_id: var_or("FB_PAGE_ID", ""),
            fb_graph_base: var_or("FB_GRAPH_BASE", "https://graph.facebook.com/v21.0"),
            fb_app_id: var_or("FB_APP_ID", ""),
            anthropic_api_key: var_or("ANTHROPIC_API_KEY", ""),
            anthropic_base_url: var_or("ANTHROPIC_BASE_URL", "https://api.anthropic.com").trim_end_matches('/').to_string(),
            ai_model: var_or("AI_MODEL", "claude-opus-5-5"),
            ai_effort: {
                let e = var_or("AI_EFFORT", "low");
                if !matches!(e.as_str(), "low" | "medium" | "high" | "xhigh" | "max") {
                    bail!("AI_EFFORT must be low, medium, high, xhigh or max");
                }
                e
            },
            ai_debounce_ms: var_or("AI_DEBOUNCE_MS", "4000").parse().context("AI_DEBOUNCE_MS")?,
            usd_to_bdt: var_or("USD_TO_BDT", "122").parse().context("USD_TO_BDT")?,
            public_base_url: var_or("PUBLIC_BASE_URL", "").trim_end_matches('/').to_string(),
        })
    }
}
