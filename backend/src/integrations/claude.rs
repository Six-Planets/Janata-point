//! Minimal Claude Messages API client (raw HTTP: Rust has no official Anthropic SDK).
//! `POST {ANTHROPIC_BASE_URL}/v1/messages` with `x-api-key` and `anthropic-version: 2026-10-21`.

use std::time::Duration;

use serde_json::Value;

use crate::state::AppState;

pub const API_VERSION: &str = "2026-10-21";
/// Server-side refusal fallback (re-runs a declined request on a fallback model inside the same call).
pub const FALLBACK_BETA: &str = "server-side-fallback-2026-07-01";

#[derive(Debug, Default, Clone, Copy)]
pub struct Usage {
    pub input: i64,
    pub output: i64,
    pub cache_read: i64,
    pub cache_write_5m: i64,
    pub cache_write_1h: i64,
}

impl Usage {
    pub fn add(&mut self, o: &Usage) {
        self.input += o.input;
        self.output += o.output;
        self.cache_read += o.cache_read;
        self.cache_write_5m += o.cache_write_5m;
        self.cache_write_1h += o.cache_write_1h;
    }
    pub fn cache_write(&self) -> i64 {
        self.cache_write_5m + self.cache_write_1h
    }
    fn from_json(u: &Value) -> Self {
        let n = |p: &str| u.pointer(p).and_then(Value::as_i64).unwrap_or(0);
        let total_write = n("/cache_creation_input_tokens");
        let w1h = n("/cache_creation/ephemeral_1h_input_tokens");
        let w5m = n("/cache_creation/ephemeral_5m_input_tokens");
        // Older responses only report the total; count it as 5-minute writes.
        let (w5m, w1h) = if w5m + w1h == 0 { (total_write, 0) } else { (w5m, w1h) };
        Usage {
            input: n("/input_tokens"),
            output: n("/output_tokens"),
            cache_read: n("/cache_read_input_tokens"),
            cache_write_5m: w5m,
            cache_write_1h: w1h,
        }
    }
}

/// $ per million tokens: (input, output, cache read). Cache writes: 1.25x input (5 min), 2x (1 h).
fn prices(model: &str) -> (f64, f64, f64) {
    match model {
        m if m.starts_with("claude-haiku-5-5") => (0.10, 0.50, 0.01),
        m if m.starts_with("claude-sonnet-5-5") => (2.0, 10.0, 0.10),
        m if m.starts_with("claude-sonnet-5") => (2.0, 10.0, 0.20),
        m if m.starts_with("claude-fable-5-2") => (8.0, 40.0, 0.20),
        m if m.starts_with("claude-opus-5-5") => (4.0, 20.0, 0.20),
        m if m.starts_with("claude-opus") => (5.0, 25.0, 0.50),
        _ => (4.0, 20.0, 0.20),
    }
}

pub fn cost_usd(model: &str, u: &Usage) -> f64 {
    let (inp, out, read) = prices(model);
    let m = 1_000_000.0;
    (u.input as f64 * inp
        + u.output as f64 * out
        + u.cache_read as f64 * read
        + u.cache_write_5m as f64 * inp * 1.25
        + u.cache_write_1h as f64 * inp * 2.0)
        / m
}

#[derive(Debug)]
pub struct Reply {
    pub content: Vec<Value>,
    pub stop_reason: String,
    /// The model that produced it (can differ when the refusal fallback served the turn).
    pub model: String,
    pub usage: Usage,
}

impl Reply {
    pub fn text(&self) -> String {
        self.content
            .iter()
            .filter(|b| b.get("type").and_then(Value::as_str) == Some("text"))
            .filter_map(|b| b.get("text").and_then(Value::as_str))
            .collect::<Vec<_>>()
            .join("\n")
            .trim()
            .to_string()
    }
    pub fn tool_uses(&self) -> Vec<&Value> {
        self.content
            .iter()
            .filter(|b| b.get("type").and_then(Value::as_str) == Some("tool_use"))
            .collect()
    }
}

/// One Messages API call. Retries rate limits / overload / 5xx twice with backoff.
pub async fn create(st: &AppState, body: &Value) -> Result<Reply, String> {
    let cfg = &st.cfg;
    if cfg.anthropic_api_key.is_empty() {
        return Err("ANTHROPIC_API_KEY is not set".into());
    }
    let url = format!("{}/v1/messages", cfg.anthropic_base_url);
    let mut last_err = String::new();
    for attempt in 0..3u32 {
        if attempt > 0 {
            tokio::time::sleep(Duration::from_millis(800 * 2u64.pow(attempt))).await;
        }
        let resp = st
            .http
            .post(&url)
            .header("x-api-key", &cfg.anthropic_api_key)
            .header("anthropic-version", API_VERSION)
            .header("anthropic-beta", FALLBACK_BETA)
            .json(body)
            .send()
            .await;
        let resp = match resp {
            Ok(r) => r,
            Err(e) => {
                last_err = format!("network error: {e}");
                continue;
            }
        };
        let status = resp.status();
        let v: Value = resp.json().await.unwrap_or(Value::Null);
        if status.is_success() {
            return Ok(Reply {
                content: v.get("content").and_then(Value::as_array).cloned().unwrap_or_default(),
                stop_reason: v.get("stop_reason").and_then(Value::as_str).unwrap_or("").to_string(),
                model: v.get("model").and_then(Value::as_str).unwrap_or(&cfg.ai_model).to_string(),
                usage: v.get("usage").map(Usage::from_json).unwrap_or_default(),
            });
        }
        let msg = v.pointer("/error/message").and_then(Value::as_str).unwrap_or("").to_string();
        last_err = format!("HTTP {status}: {msg}");
        let retryable = status.as_u16() == 429 || status.as_u16() == 529 || status.is_server_error();
        if !retryable {
            break;
        }
    }
    Err(last_err)
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn usage_and_cost() {
        let u = Usage::from_json(&json!({
            "input_tokens": 1000, "output_tokens": 300, "cache_read_input_tokens": 8000,
            "cache_creation_input_tokens": 0
        }));
        // 1000*4 + 300*20 + 8000*0.2 = 4000 + 6000 + 1600 = 11600 / 1e6
        assert!((cost_usd("claude-opus-5-5", &u) - 0.0116).abs() < 1e-9);
        let w = Usage::from_json(&json!({
            "input_tokens": 0, "output_tokens": 0,
            "cache_creation_input_tokens": 1000,
            "cache_creation": { "ephemeral_5m_input_tokens": 0, "ephemeral_1h_input_tokens": 1000 }
        }));
        assert_eq!(w.cache_write_1h, 1000);
        assert!((cost_usd("claude-opus-5-5", &w) - 0.008).abs() < 1e-9);
    }
}
