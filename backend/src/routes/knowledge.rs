//! Knowledge book (UC-25): a spreadsheet-style table the AI agent trusts.
//! List/add/edit/delete, CSV export + import, and JSONL export for AI training.

use axum::{
    extract::{Path, Query, State},
    http::{header, HeaderValue, StatusCode},
    response::{IntoResponse, Response},
    Json,
};
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::AdminUser,
    domain::knowledge::{self as kb, KbRow},
    error::{AppError, AppResult},
    state::AppState,
};

const COLS: &str = "id, category, question, answer, language, tags, active, source, updated_at";

/// System message used for every example in the JSONL training export.
const TRAINING_SYSTEM: &str = "You are the customer assistant of Janata Service Point, a local service \
marketplace (home repair, cleaning, paperwork help, monthly rent with 0% platform fee, food delivery). \
Answer briefly and politely in the customer's language (Bangla or English). Payment is cash.";

#[derive(Serialize, FromRow)]
pub struct KnowledgeOut {
    id: Uuid,
    category: String,
    question: String,
    answer: String,
    language: String,
    tags: Vec<String>,
    active: bool,
    source: String,
    updated_at: DateTime<Utc>,
}

impl From<KnowledgeOut> for KbRow {
    fn from(r: KnowledgeOut) -> Self {
        KbRow {
            id: r.id.to_string(),
            category: r.category,
            question: r.question,
            answer: r.answer,
            language: r.language,
            tags: r.tags,
            active: r.active,
            source: r.source,
            updated_at: r.updated_at.to_rfc3339_opts(chrono::SecondsFormat::Secs, true),
        }
    }
}

fn bad(msg: impl Into<String>) -> AppError {
    AppError::bad("VALIDATION_ERROR", msg.into())
}

/// `GET /admin/agent/knowledge` — every row, grouped by category.
pub async fn list(State(st): State<AppState>, _a: AdminUser) -> AppResult<Json<Vec<KnowledgeOut>>> {
    Ok(Json(
        sqlx::query_as(&format!("SELECT {COLS} FROM knowledge_entries ORDER BY lower(category), created_at, id"))
            .fetch_all(&st.db)
            .await?,
    ))
}

#[derive(Deserialize)]
pub struct KnowledgeIn {
    question: String,
    answer: String,
    category: Option<String>,
    language: Option<String>,
    tags: Option<Vec<String>>,
    active: Option<bool>,
}

fn clean_tags(t: Option<Vec<String>>) -> Vec<String> {
    kb::parse_tags(&t.unwrap_or_default().join(","))
}

/// `POST /admin/agent/knowledge`
pub async fn add(State(st): State<AppState>, AdminUser(a): AdminUser, Json(b): Json<KnowledgeIn>) -> AppResult<(StatusCode, Json<KnowledgeOut>)> {
    let lang = b.language.clone().unwrap_or_else(|| kb::guess_language(&b.question).to_string());
    let (cat, q, ans, lang) = kb::validate(b.category.as_deref().unwrap_or(""), &b.question, &b.answer, &lang).map_err(bad)?;
    let row = sqlx::query_as(&format!(
        "INSERT INTO knowledge_entries (category, question, answer, language, tags, active, source, created_by) \
         VALUES ($1, $2, $3, $4, $5, $6, 'manual', $7) RETURNING {COLS}"
    ))
    .bind(cat)
    .bind(q)
    .bind(ans)
    .bind(lang)
    .bind(clean_tags(b.tags))
    .bind(b.active.unwrap_or(true))
    .bind(a.id)
    .fetch_one(&st.db)
    .await?;
    Ok((StatusCode::CREATED, Json(row)))
}

#[derive(Deserialize)]
pub struct KnowledgePatch {
    question: Option<String>,
    answer: Option<String>,
    category: Option<String>,
    language: Option<String>,
    tags: Option<Vec<String>>,
    active: Option<bool>,
}

/// `PATCH /admin/agent/knowledge/:id` — change any cell.
pub async fn update(State(st): State<AppState>, _a: AdminUser, Path(id): Path<Uuid>, Json(b): Json<KnowledgePatch>) -> AppResult<Json<KnowledgeOut>> {
    let cur: KnowledgeOut = sqlx::query_as(&format!("SELECT {COLS} FROM knowledge_entries WHERE id = $1"))
        .bind(id)
        .fetch_optional(&st.db)
        .await?
        .ok_or_else(AppError::not_found)?;
    let (cat, q, ans, lang) = kb::validate(
        b.category.as_deref().unwrap_or(&cur.category),
        b.question.as_deref().unwrap_or(&cur.question),
        b.answer.as_deref().unwrap_or(&cur.answer),
        b.language.as_deref().unwrap_or(&cur.language),
    )
    .map_err(bad)?;
    let tags = if b.tags.is_some() { clean_tags(b.tags) } else { cur.tags };
    Ok(Json(
        sqlx::query_as(&format!(
            "UPDATE knowledge_entries SET category = $2, question = $3, answer = $4, language = $5, tags = $6, \
             active = COALESCE($7, active) WHERE id = $1 RETURNING {COLS}"
        ))
        .bind(id)
        .bind(cat)
        .bind(q)
        .bind(ans)
        .bind(lang)
        .bind(tags)
        .bind(b.active)
        .fetch_one(&st.db)
        .await?,
    ))
}

/// `DELETE /admin/agent/knowledge/:id`
pub async fn remove(State(st): State<AppState>, _a: AdminUser, Path(id): Path<Uuid>) -> AppResult<StatusCode> {
    let n = sqlx::query("DELETE FROM knowledge_entries WHERE id = $1").bind(id).execute(&st.db).await?.rows_affected();
    if n == 0 {
        return Err(AppError::not_found());
    }
    Ok(StatusCode::NO_CONTENT)
}

#[derive(Deserialize)]
pub struct ExportQuery {
    /// `csv` (default) or `jsonl`.
    format: Option<String>,
    /// `all` to include switched-off rows (default: only active rows for JSONL, all rows for CSV).
    rows: Option<String>,
}

/// `GET /admin/agent/knowledge/export?format=csv|jsonl&rows=all|active`
pub async fn export(State(st): State<AppState>, _a: AdminUser, Query(q): Query<ExportQuery>) -> AppResult<Response> {
    let format = q.format.as_deref().unwrap_or("csv");
    if format != "csv" && format != "jsonl" {
        return Err(bad("format must be csv or jsonl"));
    }
    let only_active = match q.rows.as_deref() {
        Some("all") => false,
        Some("active") => true,
        _ => format == "jsonl",
    };
    let rows: Vec<KnowledgeOut> = sqlx::query_as(&format!(
        "SELECT {COLS} FROM knowledge_entries WHERE ($1 = false OR active) ORDER BY lower(category), created_at, id"
    ))
    .bind(only_active)
    .fetch_all(&st.db)
    .await?;
    let rows: Vec<KbRow> = rows.into_iter().map(Into::into).collect();
    let date = Utc::now().format("%Y-%m-%d");
    let (body, ctype, name) = if format == "csv" {
        (kb::to_csv(&rows), "text/csv; charset=utf-8", format!("janata-knowledge-book-{date}.csv"))
    } else {
        (kb::to_jsonl(&rows, TRAINING_SYSTEM), "application/x-ndjson; charset=utf-8", format!("janata-knowledge-training-{date}.jsonl"))
    };
    let mut resp = (StatusCode::OK, body).into_response();
    let h = resp.headers_mut();
    h.insert(header::CONTENT_TYPE, HeaderValue::from_static(ctype));
    if let Ok(v) = HeaderValue::from_str(&format!("attachment; filename=\"{name}\"")) {
        h.insert(header::CONTENT_DISPOSITION, v);
    }
    Ok(resp)
}

#[derive(Deserialize)]
pub struct ImportIn {
    /// The CSV file's text.
    csv: String,
    /// `true` = only check the file and report what would happen.
    dry_run: Option<bool>,
}

#[derive(Serialize)]
pub struct ImportError {
    line: usize,
    message: String,
}

#[derive(Serialize)]
pub struct ImportOut {
    added: usize,
    updated: usize,
    errors: Vec<ImportError>,
    dry_run: bool,
}

/// `POST /admin/agent/knowledge/import` — rows with a known `id` are updated, others are added.
pub async fn import(State(st): State<AppState>, AdminUser(a): AdminUser, Json(b): Json<ImportIn>) -> AppResult<Json<ImportOut>> {
    if b.csv.len() > 2 * 1024 * 1024 {
        return Err(bad("The file is larger than 2 MB"));
    }
    let (rows, errs) = kb::rows_from_csv(&b.csv).map_err(bad)?;
    let dry_run = b.dry_run.unwrap_or(false);
    let mut errors: Vec<ImportError> = errs.into_iter().map(|(line, message)| ImportError { line, message }).collect();
    let (mut added, mut updated) = (0, 0);

    let mut tx = st.db.begin().await?;
    for r in rows {
        let id = match r.id.as_deref().map(Uuid::parse_str) {
            Some(Ok(id)) => Some(id),
            Some(Err(_)) => {
                errors.push(ImportError { line: r.line, message: "id is not valid; leave it empty to add a new row".into() });
                continue;
            }
            None => None,
        };
        let existing: Option<KnowledgeOut> = match id {
            Some(id) => sqlx::query_as(&format!("SELECT {COLS} FROM knowledge_entries WHERE id = $1")).bind(id).fetch_optional(&mut *tx).await?,
            None => None,
        };
        let lang = r.language.clone().unwrap_or_else(|| match &existing {
            Some(e) => e.language.clone(),
            None => kb::guess_language(&r.question).to_string(),
        });
        let cat = r.category.clone().or_else(|| existing.as_ref().map(|e| e.category.clone())).unwrap_or_default();
        let (cat, q, ans, lang) = match kb::validate(&cat, &r.question, &r.answer, &lang) {
            Ok(v) => v,
            Err(e) => {
                errors.push(ImportError { line: r.line, message: e });
                continue;
            }
        };
        match existing {
            Some(e) => {
                sqlx::query(
                    "UPDATE knowledge_entries SET category = $2, question = $3, answer = $4, language = $5, tags = $6, active = $7 WHERE id = $1",
                )
                .bind(e.id)
                .bind(cat)
                .bind(q)
                .bind(ans)
                .bind(lang)
                .bind(r.tags.unwrap_or(e.tags))
                .bind(r.active.unwrap_or(e.active))
                .execute(&mut *tx)
                .await?;
                updated += 1;
            }
            None => {
                sqlx::query(
                    "INSERT INTO knowledge_entries (category, question, answer, language, tags, active, source, created_by) \
                     VALUES ($1, $2, $3, $4, $5, $6, 'import', $7)",
                )
                .bind(cat)
                .bind(q)
                .bind(ans)
                .bind(lang)
                .bind(r.tags.unwrap_or_default())
                .bind(r.active.unwrap_or(true))
                .bind(a.id)
                .execute(&mut *tx)
                .await?;
                added += 1;
            }
        }
    }
    if dry_run {
        tx.rollback().await?;
    } else {
        tx.commit().await?;
    }
    errors.sort_by_key(|e| e.line);
    Ok(Json(ImportOut { added, updated, errors, dry_run }))
}
