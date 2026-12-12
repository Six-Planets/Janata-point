//! UC-17: reports dashboard. `GET /admin/reports/{name}` with `?from=&to=` (dates, `to` inclusive,
//! default: last 30 days). Add `.csv` to the name to download a CSV file.

use axum::{
    extract::{Path, Query, State},
    http::{header, HeaderMap, HeaderValue, StatusCode},
    response::{IntoResponse, Response},
    Json,
};
use chrono::{Duration, NaiveDate, Utc};
use rust_decimal::Decimal;
use serde::{Deserialize, Serialize};
use serde_json::Value;
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::AdminUser,
    error::{AppError, AppResult},
    state::AppState,
    util::is_en,
};

#[derive(Deserialize)]
pub struct RangeQuery {
    from: Option<NaiveDate>,
    to: Option<NaiveDate>,
}

fn range(q: &RangeQuery) -> AppResult<(NaiveDate, NaiveDate)> {
    let to = q.to.unwrap_or_else(|| Utc::now().date_naive());
    let from = q.from.unwrap_or(to - Duration::days(29));
    if from > to {
        return Err(AppError::bad("VALIDATION_ERROR", "'from' must be on or before 'to'"));
    }
    if (to - from).num_days() > 366 * 3 {
        return Err(AppError::bad("VALIDATION_ERROR", "Choose a range of at most 3 years"));
    }
    Ok((from, to))
}

#[derive(Serialize, FromRow)]
pub struct Summary {
    from: NaiveDate,
    to: NaiveDate,
    bookings: i64,
    requested: i64,
    assigned: i64,
    on_the_way: i64,
    in_progress: i64,
    completed: i64,
    cancelled: i64,
    gross: Decimal,
    commission: Decimal,
    outstanding_dues: Decimal,
    new_customers: i64,
    open_complaints: i64,
    pending_listings: i64,
    avg_rating: Option<Decimal>,
}

const SUMMARY_SQL: &str = "SELECT $1::date AS \"from\", $2::date AS \"to\", \
    (SELECT COUNT(*) FROM bookings WHERE created_at >= $1 AND created_at < $2 + 1) AS bookings, \
    (SELECT COUNT(*) FROM bookings WHERE status = 'requested' AND created_at >= $1 AND created_at < $2 + 1) AS requested, \
    (SELECT COUNT(*) FROM bookings WHERE status = 'assigned' AND created_at >= $1 AND created_at < $2 + 1) AS assigned, \
    (SELECT COUNT(*) FROM bookings WHERE status = 'on_the_way' AND created_at >= $1 AND created_at < $2 + 1) AS on_the_way, \
    (SELECT COUNT(*) FROM bookings WHERE status = 'in_progress' AND created_at >= $1 AND created_at < $2 + 1) AS in_progress, \
    (SELECT COUNT(*) FROM bookings WHERE status = 'completed' AND completed_at >= $1 AND completed_at < $2 + 1) AS completed, \
    (SELECT COUNT(*) FROM bookings WHERE status = 'cancelled' AND cancelled_at >= $1 AND cancelled_at < $2 + 1) AS cancelled, \
    (SELECT COALESCE(SUM(final_amount), 0)::numeric(12,2) FROM bookings WHERE status = 'completed' AND completed_at >= $1 AND completed_at < $2 + 1) AS gross, \
    (SELECT COALESCE(SUM(commission_amount), 0)::numeric(12,2) FROM bookings WHERE status = 'completed' AND completed_at >= $1 AND completed_at < $2 + 1) AS commission, \
    (SELECT COALESCE(SUM(due) FILTER (WHERE due > 0), 0)::numeric(12,2) FROM worker_balances) AS outstanding_dues, \
    (SELECT COUNT(*) FROM users WHERE role = 'customer' AND created_at >= $1 AND created_at < $2 + 1) AS new_customers, \
    (SELECT COUNT(*) FROM complaints WHERE status IN ('open','in_progress')) AS open_complaints, \
    (SELECT COUNT(*) FROM rent_listings WHERE status = 'pending') AS pending_listings, \
    (SELECT ROUND(AVG(rating)::numeric, 2) FROM reviews WHERE NOT is_hidden AND created_at >= $1 AND created_at < $2 + 1) AS avg_rating";

#[derive(Serialize, FromRow)]
pub struct DayRow {
    day: NaiveDate,
    bookings: i64,
    completed: i64,
    gross: Decimal,
    commission: Decimal,
}

const DAILY_SQL: &str = "SELECT d::date AS day, \
    (SELECT COUNT(*) FROM bookings b WHERE b.created_at >= d AND b.created_at < d + interval '1 day') AS bookings, \
    (SELECT COUNT(*) FROM bookings b WHERE b.status = 'completed' AND b.completed_at >= d AND b.completed_at < d + interval '1 day') AS completed, \
    (SELECT COALESCE(SUM(final_amount), 0)::numeric(12,2) FROM bookings b WHERE b.status = 'completed' AND b.completed_at >= d AND b.completed_at < d + interval '1 day') AS gross, \
    (SELECT COALESCE(SUM(commission_amount), 0)::numeric(12,2) FROM bookings b WHERE b.status = 'completed' AND b.completed_at >= d AND b.completed_at < d + interval '1 day') AS commission \
    FROM generate_series($1::date, $2::date, interval '1 day') AS d ORDER BY d";

#[derive(Serialize, FromRow)]
pub struct ServiceRow {
    service_id: Uuid,
    service: String,
    bookings: i64,
    completed: i64,
    cancelled: i64,
    gross: Decimal,
    commission: Decimal,
    avg_rating: Decimal,
}

const SERVICES_SQL: &str = "SELECT s.id AS service_id, CASE WHEN $3 THEN s.name_en ELSE s.name_bn END AS service, \
    COUNT(b.id) AS bookings, \
    COUNT(b.id) FILTER (WHERE b.status = 'completed') AS completed, \
    COUNT(b.id) FILTER (WHERE b.status = 'cancelled') AS cancelled, \
    COALESCE(SUM(b.final_amount) FILTER (WHERE b.status = 'completed'), 0)::numeric(12,2) AS gross, \
    COALESCE(SUM(b.commission_amount) FILTER (WHERE b.status = 'completed'), 0)::numeric(12,2) AS commission, \
    s.avg_rating \
    FROM services s LEFT JOIN bookings b ON b.service_id = s.id AND b.created_at >= $1 AND b.created_at < $2 + 1 \
    GROUP BY s.id ORDER BY bookings DESC, gross DESC, service";

#[derive(Serialize, FromRow)]
pub struct WorkerRow {
    worker_id: Uuid,
    worker: Option<String>,
    phone: String,
    jobs_completed: i64,
    gross: Decimal,
    commission: Decimal,
    due: Decimal,
    avg_rating: Decimal,
    is_active: bool,
}

const WORKERS_SQL: &str = "SELECT w.user_id AS worker_id, u.name AS worker, u.phone, \
    COUNT(b.id) AS jobs_completed, \
    COALESCE(SUM(b.final_amount), 0)::numeric(12,2) AS gross, \
    COALESCE(SUM(b.commission_amount), 0)::numeric(12,2) AS commission, \
    COALESCE(wb.due, 0)::numeric(12,2) AS due, w.avg_rating, w.is_active \
    FROM workers w JOIN users u ON u.id = w.user_id \
    LEFT JOIN worker_balances wb ON wb.worker_id = w.user_id \
    LEFT JOIN bookings b ON b.worker_id = w.user_id AND b.status = 'completed' AND b.completed_at >= $1 AND b.completed_at < $2 + 1 \
    GROUP BY w.user_id, u.name, u.phone, wb.due \
    ORDER BY jobs_completed DESC, gross DESC, worker";

#[derive(Serialize, FromRow)]
pub struct CancelRow {
    cancelled_by: String,
    reason: String,
    count: i64,
}

const CANCELLATIONS_SQL: &str = "SELECT COALESCE(u.role::text, 'unknown') AS cancelled_by, \
    COALESCE(NULLIF(TRIM(b.cancel_reason), ''), '(no reason)') AS reason, COUNT(*) AS count \
    FROM bookings b LEFT JOIN users u ON u.id = b.cancelled_by \
    WHERE b.status = 'cancelled' AND b.cancelled_at >= $1 AND b.cancelled_at < $2 + 1 \
    GROUP BY 1, 2 ORDER BY count DESC";

fn to_values<T: Serialize>(rows: Vec<T>) -> AppResult<Vec<Value>> {
    rows.into_iter()
        .map(|r| serde_json::to_value(r).map_err(|e| AppError::Other(e.into())))
        .collect()
}

fn csv_cell(v: &Value) -> String {
    let s = match v {
        Value::Null => String::new(),
        Value::String(s) => s.clone(),
        other => other.to_string(),
    };
    if s.contains([',', '"', '\n', '\r']) {
        format!("\"{}\"", s.replace('"', "\"\""))
    } else {
        s
    }
}

fn to_csv(rows: &[Value]) -> String {
    let mut out = String::from("\u{feff}"); // BOM so Excel opens Bangla text correctly
    let Some(Value::Object(first)) = rows.first() else { return out };
    out.push_str(&first.keys().cloned().collect::<Vec<_>>().join(","));
    out.push_str("\r\n");
    for row in rows {
        if let Value::Object(m) = row {
            out.push_str(&m.values().map(csv_cell).collect::<Vec<_>>().join(","));
            out.push_str("\r\n");
        }
    }
    out
}

pub async fn report(
    State(st): State<AppState>,
    headers: HeaderMap,
    _a: AdminUser,
    Path(name): Path<String>,
    Query(q): Query<RangeQuery>,
) -> AppResult<Response> {
    let (from, to) = range(&q)?;
    let (base, csv) = match name.strip_suffix(".csv") {
        Some(b) => (b.to_string(), true),
        None => (name.clone(), false),
    };
    let en = is_en(&headers);
    let rows: Vec<Value> = match base.as_str() {
        "summary" => {
            let s: Summary = sqlx::query_as(SUMMARY_SQL).bind(from).bind(to).fetch_one(&st.db).await?;
            if !csv {
                return Ok(Json(s).into_response());
            }
            // key,value rows for CSV
            match serde_json::to_value(s).map_err(|e| AppError::Other(e.into()))? {
                Value::Object(m) => m
                    .into_iter()
                    .map(|(k, v)| serde_json::json!({ "metric": k, "value": v }))
                    .collect(),
                _ => vec![],
            }
        }
        "daily" => to_values(sqlx::query_as::<_, DayRow>(DAILY_SQL).bind(from).bind(to).fetch_all(&st.db).await?)?,
        "services" => to_values(sqlx::query_as::<_, ServiceRow>(SERVICES_SQL).bind(from).bind(to).bind(en).fetch_all(&st.db).await?)?,
        "workers" => to_values(sqlx::query_as::<_, WorkerRow>(WORKERS_SQL).bind(from).bind(to).fetch_all(&st.db).await?)?,
        "cancellations" => to_values(sqlx::query_as::<_, CancelRow>(CANCELLATIONS_SQL).bind(from).bind(to).fetch_all(&st.db).await?)?,
        _ => return Err(AppError::not_found()),
    };
    if !csv {
        return Ok(Json(rows).into_response());
    }
    let filename = format!("janata-{base}-{from}-to-{to}.csv");
    let mut resp = (StatusCode::OK, to_csv(&rows)).into_response();
    let h = resp.headers_mut();
    h.insert(header::CONTENT_TYPE, HeaderValue::from_static("text/csv; charset=utf-8"));
    if let Ok(v) = HeaderValue::from_str(&format!("attachment; filename=\"{filename}\"")) {
        h.insert(header::CONTENT_DISPOSITION, v);
    }
    Ok(resp)
}
