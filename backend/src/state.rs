use std::{collections::HashSet, sync::Arc};

use sqlx::PgPool;
use tokio::sync::Mutex;
use uuid::Uuid;

use crate::{config::Config, integrations::sms::Sms};

#[derive(Clone)]
pub struct AppState {
    pub db: PgPool,
    pub cfg: Arc<Config>,
    pub sms: Sms,
    /// Shared HTTP client (Claude API, Facebook Graph API).
    pub http: reqwest::Client,
    /// Conversations the agent is answering right now (one run per conversation at a time).
    pub agent_busy: Arc<Mutex<HashSet<Uuid>>>,
}
