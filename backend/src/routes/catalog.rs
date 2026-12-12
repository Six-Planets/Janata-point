//! UC-02: public service catalog (the local guide). Language from `Accept-Language`.

use axum::{
    extract::{Path, Query, State},
    http::HeaderMap,
    Json,
};
use chrono::{DateTime, Utc};
use rust_decimal::Decimal;
use serde::{Deserialize, Serialize};
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    error::{AppError, AppResult},
    models::PriceType,
    state::AppState,
    util::{is_en, non_empty, page_params, paged, Paged},
};

#[derive(Serialize, FromRow)]
pub struct AreaOut {
    id: Uuid,
    name: String,
}

pub async fn areas(State(st): State<AppState>, headers: HeaderMap) -> AppResult<Json<Vec<AreaOut>>> {
    let rows = sqlx::query_as(
        "SELECT id, CASE WHEN $1 THEN name_en ELSE name_bn END AS name FROM areas WHERE is_active ORDER BY sort_order, name_en",
    )
    .bind(is_en(&headers))
    .fetch_all(&st.db)
    .await?;
    Ok(Json(rows))
}

#[derive(Serialize, FromRow)]
pub struct CategoryOut {
    id: Uuid,
    slug: String,
    name: String,
    icon_url: Option<String>,
    service_count: i64,
}

pub async fn categories(State(st): State<AppState>, headers: HeaderMap) -> AppResult<Json<Vec<CategoryOut>>> {
    let rows = sqlx::query_as(
        "SELECT c.id, c.slug, CASE WHEN $1 THEN c.name_en ELSE c.name_bn END AS name, c.icon_url, \
         (SELECT COUNT(*) FROM services s WHERE s.category_id = c.id AND s.is_active) AS service_count \
         FROM service_categories c WHERE c.is_active ORDER BY c.sort_order, c.name_en",
    )
    .bind(is_en(&headers))
    .fetch_all(&st.db)
    .await?;
    Ok(Json(rows))
}

const SERVICE_COLS: &str = "s.id, s.category_id, CASE WHEN $1 THEN s.name_en ELSE s.name_bn END AS name, \
    CASE WHEN $1 THEN s.description_en ELSE s.description_bn END AS description, \
    CASE WHEN $1 THEN s.included_en ELSE s.included_bn END AS included, \
    s.price_type, s.price_min, s.price_max, \
    CASE WHEN $1 THEN s.price_unit_en ELSE s.price_unit_bn END AS price_unit, \
    s.image_url, s.avg_rating, s.rating_count";

#[derive(Serialize, FromRow)]
pub struct ServiceOut {
    id: Uuid,
    category_id: Uuid,
    name: String,
    description: Option<String>,
    included: Vec<String>,
    price_type: PriceType,
    price_min: Decimal,
    price_max: Option<Decimal>,
    price_unit: Option<String>,
    image_url: Option<String>,
    avg_rating: Decimal,
    rating_count: i32,
}

#[derive(Deserialize)]
pub struct ServiceQuery {
    category_id: Option<Uuid>,
    q: Option<String>,
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn services(
    State(st): State<AppState>,
    headers: HeaderMap,
    Query(q): Query<ServiceQuery>,
) -> AppResult<Json<Paged<ServiceOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let sql = format!(
        "SELECT {SERVICE_COLS}, COUNT(*) OVER() AS total FROM services s \
         JOIN service_categories c ON c.id = s.category_id \
         WHERE s.is_active AND c.is_active AND ($2::uuid IS NULL OR s.category_id = $2) \
         AND ($3::text IS NULL OR s.name_bn ILIKE '%' || $3 || '%' OR s.name_en ILIKE '%' || $3 || '%') \
         ORDER BY c.sort_order, s.sort_order, s.name_en LIMIT $4 OFFSET $5"
    );
    let rows = sqlx::query(&sql)
        .bind(is_en(&headers))
        .bind(q.category_id)
        .bind(non_empty(q.q))
        .bind(per)
        .bind(offset)
        .fetch_all(&st.db)
        .await?;
    Ok(Json(paged(rows, page, per)?))
}

pub async fn service(State(st): State<AppState>, headers: HeaderMap, Path(id): Path<Uuid>) -> AppResult<Json<ServiceOut>> {
    let sql = format!(
        "SELECT {SERVICE_COLS} FROM services s JOIN service_categories c ON c.id = s.category_id \
         WHERE s.id = $2 AND s.is_active AND c.is_active"
    );
    let row = sqlx::query_as(&sql)
        .bind(is_en(&headers))
        .bind(id)
        .fetch_optional(&st.db)
        .await?
        .ok_or_else(AppError::not_found)?;
    Ok(Json(row))
}

#[derive(Serialize, FromRow)]
pub struct ReviewOut {
    id: Uuid,
    rating: i16,
    comment: Option<String>,
    customer_name: Option<String>,
    created_at: DateTime<Utc>,
}

#[derive(Deserialize)]
pub struct PageQuery {
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn service_reviews(
    State(st): State<AppState>,
    Path(id): Path<Uuid>,
    Query(q): Query<PageQuery>,
) -> AppResult<Json<Paged<ReviewOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let rows = sqlx::query(
        "SELECT r.id, r.rating, r.comment, u.name AS customer_name, r.created_at, COUNT(*) OVER() AS total \
         FROM reviews r JOIN users u ON u.id = r.customer_id \
         WHERE r.service_id = $1 AND NOT r.is_hidden ORDER BY r.created_at DESC LIMIT $2 OFFSET $3",
    )
    .bind(id)
    .bind(per)
    .bind(offset)
    .fetch_all(&st.db)
    .await?;
    Ok(Json(paged(rows, page, per)?))
}
