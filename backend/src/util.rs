use axum::http::{header::ACCEPT_LANGUAGE, HeaderMap};
use serde::{Deserialize, Serialize};
use sqlx::{postgres::PgRow, FromRow, Row};

use crate::error::{AppError, AppResult};

/// Accepts `01711000000`, `8801711000000` or `+8801711000000` (spaces/dashes allowed)
/// and returns E.164 `+8801711000000`. Returns None for anything else.
pub fn normalize_phone(raw: &str) -> Option<String> {
    let digits: String = raw.chars().filter(|c| c.is_ascii_digit()).collect();
    let local = digits.strip_prefix("88").unwrap_or(&digits);
    let b = local.as_bytes();
    if local.len() == 11 && local.starts_with("01") && (b'3'..=b'9').contains(&b[2]) {
        Some(format!("+88{local}"))
    } else {
        None
    }
}

/// True when the client asked for English (`Accept-Language: en`). Bangla is the default.
pub fn is_en(headers: &HeaderMap) -> bool {
    headers
        .get(ACCEPT_LANGUAGE)
        .and_then(|v| v.to_str().ok())
        .map(|v| v.trim().to_ascii_lowercase().starts_with("en"))
        .unwrap_or(false)
}

/// Trim, and turn empty strings into None.
pub fn non_empty(s: Option<String>) -> Option<String> {
    s.map(|x| x.trim().to_string()).filter(|x| !x.is_empty())
}

pub fn required(s: &str, field: &str) -> AppResult<String> {
    let t = s.trim();
    if t.is_empty() {
        return Err(AppError::bad("VALIDATION_ERROR", format!("{field} is required")));
    }
    Ok(t.to_string())
}

/// (page, per_page, offset). Default 20 per page, max 100.
pub fn page_params(page: Option<i64>, per_page: Option<i64>) -> (i64, i64, i64) {
    let page = page.unwrap_or(1).max(1);
    let per = per_page.unwrap_or(20).clamp(1, 100);
    (page, per, (page - 1) * per)
}

#[derive(Serialize)]
pub struct Paged<T> {
    pub data: Vec<T>,
    pub page: i64,
    pub per_page: i64,
    pub total: i64,
}

impl<T> Paged<T> {
    pub fn map<U>(self, f: impl FnMut(T) -> U) -> Paged<U> {
        Paged { data: self.data.into_iter().map(f).collect(), page: self.page, per_page: self.per_page, total: self.total }
    }
}

/// List queries select `COUNT(*) OVER() AS total`; this reads it and decodes each row as T.
pub fn paged<T>(rows: Vec<PgRow>, page: i64, per_page: i64) -> AppResult<Paged<T>>
where
    T: for<'r> FromRow<'r, PgRow>,
{
    let total = match rows.first() {
        Some(r) => r.try_get::<i64, _>("total")?,
        None => 0,
    };
    let data = rows.iter().map(|r| T::from_row(r)).collect::<Result<Vec<_>, _>>()?;
    Ok(Paged { data, page, per_page, total })
}

/// `#[serde(serialize_with = "crate::util::money")]`: always 2 decimals ("0.00", not "0").
pub fn money<S: serde::Serializer>(d: &rust_decimal::Decimal, s: S) -> Result<S::Ok, S::Error> {
    s.serialize_str(&format!("{d:.2}"))
}

#[derive(Debug, Clone, Copy, Serialize, Deserialize)]
pub struct LatLng {
    pub lat: f64,
    pub lng: f64,
}

impl LatLng {
    pub fn validate(&self) -> AppResult<()> {
        if (-90.0..=90.0).contains(&self.lat) && (-180.0..=180.0).contains(&self.lng) {
            Ok(())
        } else {
            Err(AppError::bad("VALIDATION_ERROR", "location is not a valid lat/lng"))
        }
    }
}

#[cfg(test)]
mod tests {
    use super::normalize_phone;

    #[test]
    fn phones() {
        assert_eq!(normalize_phone("01711000000").as_deref(), Some("+8801711000000"));
        assert_eq!(normalize_phone("+880 1711-000000").as_deref(), Some("+8801711000000"));
        assert_eq!(normalize_phone("8801911000000").as_deref(), Some("+8801911000000"));
        assert_eq!(normalize_phone("01211000000"), None); // invalid operator digit
        assert_eq!(normalize_phone("0171100000"), None); // too short
    }
}
