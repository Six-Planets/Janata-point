//! UC-14: admin reviews rent listings.

use axum::{
    extract::{Path, Query, State},
    http::HeaderMap,
    Json,
};
use serde::Deserialize;
use serde_json::json;
use uuid::Uuid;

use crate::{
    auth::AdminUser,
    error::{AppError, AppResult},
    models::ListingStatus,
    routes::rentals::{fetch, ListingOut, COLS, FROM},
    services::{
        audit,
        notify::{self, Msg},
    },
    state::AppState,
    util::{is_en, non_empty, page_params, paged, Paged},
};

#[derive(Deserialize)]
pub struct AdminRentalQuery {
    status: Option<ListingStatus>,
    page: Option<i64>,
    per_page: Option<i64>,
}

pub async fn list(
    State(st): State<AppState>,
    headers: HeaderMap,
    AdminUser(a): AdminUser,
    Query(q): Query<AdminRentalQuery>,
) -> AppResult<Json<Paged<ListingOut>>> {
    let (page, per, offset) = page_params(q.page, q.per_page);
    let sql = format!(
        "SELECT {COLS}, COUNT(*) OVER() AS total {FROM} WHERE ($4::listing_status IS NULL OR l.status = $4) \
         ORDER BY (l.status = 'pending') DESC, l.updated_at DESC LIMIT $5 OFFSET $6"
    );
    let rows = sqlx::query(&sql)
        .bind(is_en(&headers))
        .bind(a.id)
        .bind(true)
        .bind(q.status)
        .bind(per)
        .bind(offset)
        .fetch_all(&st.db)
        .await?;
    Ok(Json(paged(rows, page, per)?))
}

async fn review(st: &AppState, headers: &HeaderMap, a: &crate::auth::AuthUser, id: Uuid, approve: bool, reason: Option<String>) -> AppResult<ListingOut> {
    if !approve && reason.is_none() {
        return Err(AppError::bad("VALIDATION_ERROR", "Give a reason so the owner can fix the listing"));
    }
    let mut tx = st.db.begin().await?;
    let (owner, title, status): (Uuid, String, ListingStatus) =
        sqlx::query_as("SELECT owner_id, title, status FROM rent_listings WHERE id = $1 FOR UPDATE")
            .bind(id)
            .fetch_optional(&mut *tx)
            .await?
            .ok_or_else(AppError::not_found)?;
    if status != ListingStatus::Pending {
        return Err(AppError::conflict("LISTING_NOT_PENDING", "Only pending listings can be approved or rejected"));
    }
    let to = if approve { ListingStatus::Approved } else { ListingStatus::Rejected };
    sqlx::query("UPDATE rent_listings SET status = $2, rejection_reason = $3, reviewed_by = $4, reviewed_at = now() WHERE id = $1")
        .bind(id)
        .bind(to)
        .bind(&reason)
        .bind(a.id)
        .execute(&mut *tx)
        .await?;
    audit::log(&mut tx, a.id, if approve { "rental.approved" } else { "rental.rejected" }, "rent_listing", id, Some(json!({ "status": status })), Some(json!({ "status": to, "reason": reason }))).await?;
    let m = if approve {
        Msg::new(
            "rental.approved",
            "Your home is now listed",
            format!("\"{title}\" was approved and people can see it now."),
            "আপনার বাসার বিজ্ঞাপন প্রকাশিত",
            format!("\"{title}\" অনুমোদিত হয়েছে, এখন সবাই দেখতে পাবেন।"),
            json!({ "listing_id": id }),
        )
    } else {
        let r = reason.clone().unwrap_or_default();
        Msg::new(
            "rental.rejected",
            "Your listing needs changes",
            format!("\"{title}\": {r}"),
            "আপনার বিজ্ঞাপনে পরিবর্তন দরকার",
            format!("\"{title}\": {r}"),
            json!({ "listing_id": id }),
        )
    };
    notify::user(&mut tx, owner, &m).await?;
    tx.commit().await?;
    fetch(&st.db, is_en(headers), id, Some(a)).await?.ok_or_else(AppError::not_found)
}

pub async fn approve(State(st): State<AppState>, headers: HeaderMap, AdminUser(a): AdminUser, Path(id): Path<Uuid>) -> AppResult<Json<ListingOut>> {
    Ok(Json(review(&st, &headers, &a, id, true, None).await?))
}

#[derive(Deserialize)]
pub struct RejectIn {
    reason: Option<String>,
}

pub async fn reject(
    State(st): State<AppState>,
    headers: HeaderMap,
    AdminUser(a): AdminUser,
    Path(id): Path<Uuid>,
    Json(b): Json<RejectIn>,
) -> AppResult<Json<ListingOut>> {
    Ok(Json(review(&st, &headers, &a, id, false, non_empty(b.reason)).await?))
}
