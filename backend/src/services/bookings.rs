//! Booking reads (shared by customer/worker/admin routes) and all booking state changes.

use chrono::{DateTime, Utc};
use rust_decimal::Decimal;
use serde::Serialize;
use serde_json::json;
use sqlx::{FromRow, PgConnection, PgPool};
use uuid::Uuid;

use crate::{
    auth::AuthUser,
    domain::{booking_state, pricing},
    error::{AppError, AppResult},
    models::{BookingStatus, CommissionType, PaymentStatus, PriceType, Role},
    services::{audit, notify, notify::Msg},
    state::AppState,
    util::LatLng,
};

// ---------- Reading ----------

/// Columns for `BookingRow`. `$1` must always be the "English?" boolean.
pub const COLS: &str = "b.id, b.code, b.status, b.customer_id, cu.name AS customer_name, cu.phone AS customer_phone, \
    b.service_id, CASE WHEN $1 THEN s.name_en ELSE s.name_bn END AS service_name, \
    b.worker_id, wu.name AS worker_name, wu.phone AS worker_phone, wu.photo_url AS worker_photo_url, w.avg_rating AS worker_rating, \
    b.area_id, CASE WHEN $1 THEN a.name_en ELSE a.name_bn END AS area_name, b.address, \
    ST_Y(b.location::geometry) AS lat, ST_X(b.location::geometry) AS lng, b.scheduled_for, b.customer_note, \
    b.price_type_snapshot AS price_type, b.price_min_snapshot AS price_min, b.price_max_snapshot AS price_max, \
    b.final_amount, b.commission_amount, b.payment_status, b.cancel_reason, b.created_at, b.completed_at";

pub const FROM: &str = "FROM bookings b \
    JOIN services s ON s.id = b.service_id \
    JOIN users cu ON cu.id = b.customer_id \
    JOIN areas a ON a.id = b.area_id \
    LEFT JOIN workers w ON w.user_id = b.worker_id \
    LEFT JOIN users wu ON wu.id = b.worker_id";

#[derive(Debug, FromRow)]
pub struct BookingRow {
    pub id: Uuid,
    pub code: String,
    pub status: BookingStatus,
    pub customer_id: Uuid,
    pub customer_name: Option<String>,
    pub customer_phone: String,
    pub service_id: Uuid,
    pub service_name: String,
    pub worker_id: Option<Uuid>,
    pub worker_name: Option<String>,
    pub worker_phone: Option<String>,
    pub worker_photo_url: Option<String>,
    pub worker_rating: Option<Decimal>,
    pub area_id: Uuid,
    pub area_name: String,
    pub address: String,
    pub lat: f64,
    pub lng: f64,
    pub scheduled_for: Option<DateTime<Utc>>,
    pub customer_note: Option<String>,
    pub price_type: PriceType,
    pub price_min: Decimal,
    pub price_max: Option<Decimal>,
    pub final_amount: Option<Decimal>,
    pub commission_amount: Decimal,
    pub payment_status: PaymentStatus,
    pub cancel_reason: Option<String>,
    pub created_at: DateTime<Utc>,
    pub completed_at: Option<DateTime<Utc>>,
}

#[derive(Serialize)]
pub struct Named {
    pub id: Uuid,
    pub name: String,
}

#[derive(Serialize)]
pub struct PersonCard {
    pub id: Uuid,
    pub name: Option<String>,
    pub phone: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub photo_url: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub avg_rating: Option<Decimal>,
}

#[derive(Serialize)]
pub struct PriceOut {
    #[serde(rename = "type")]
    pub kind: PriceType,
    pub min: Decimal,
    pub max: Option<Decimal>,
}

#[derive(Serialize, FromRow)]
pub struct HistoryOut {
    #[serde(rename = "from")]
    pub from_status: Option<BookingStatus>,
    #[serde(rename = "to")]
    pub to_status: BookingStatus,
    pub note: Option<String>,
    #[serde(rename = "at")]
    pub created_at: DateTime<Utc>,
}

#[derive(Serialize)]
pub struct BookingOut {
    pub id: Uuid,
    pub code: String,
    pub status: BookingStatus,
    pub service: Named,
    pub area: Named,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub worker: Option<PersonCard>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub customer: Option<PersonCard>,
    pub address: String,
    pub location: LatLng,
    pub scheduled_for: Option<DateTime<Utc>>,
    pub note: Option<String>,
    pub price: PriceOut,
    pub final_amount: Option<Decimal>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub commission_amount: Option<Decimal>,
    pub payment_status: PaymentStatus,
    pub cancel_reason: Option<String>,
    pub created_at: DateTime<Utc>,
    pub completed_at: Option<DateTime<Utc>>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub history: Option<Vec<HistoryOut>>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub photos: Option<Vec<String>>,
}

impl BookingRow {
    /// Shapes the booking for the viewer. Phones are only shared while the job is active (NFR-04).
    pub fn into_out(self, viewer: Role) -> BookingOut {
        let share_phone = viewer == Role::Admin || self.status.is_active();
        let worker = self.worker_id.filter(|_| viewer != Role::Worker).map(|id| PersonCard {
            id,
            name: self.worker_name.clone(),
            phone: self.worker_phone.clone().filter(|_| share_phone),
            photo_url: self.worker_photo_url.clone(),
            avg_rating: self.worker_rating,
        });
        let customer = (viewer != Role::Customer).then(|| PersonCard {
            id: self.customer_id,
            name: self.customer_name.clone(),
            phone: Some(self.customer_phone.clone()).filter(|_| share_phone),
            photo_url: None,
            avg_rating: None,
        });
        BookingOut {
            id: self.id,
            code: self.code,
            status: self.status,
            service: Named { id: self.service_id, name: self.service_name },
            area: Named { id: self.area_id, name: self.area_name },
            worker,
            customer,
            address: self.address,
            location: LatLng { lat: self.lat, lng: self.lng },
            scheduled_for: self.scheduled_for,
            note: self.customer_note,
            price: PriceOut { kind: self.price_type, min: self.price_min, max: self.price_max },
            final_amount: self.final_amount,
            commission_amount: (viewer != Role::Customer).then_some(self.commission_amount),
            payment_status: self.payment_status,
            cancel_reason: self.cancel_reason,
            created_at: self.created_at,
            completed_at: self.completed_at,
            history: None,
            photos: None,
        }
    }
}

pub async fn fetch(db: &PgPool, en: bool, id: Uuid) -> AppResult<Option<BookingRow>> {
    let sql = format!("SELECT {COLS} {FROM} WHERE b.id = $2");
    Ok(sqlx::query_as::<_, BookingRow>(&sql).bind(en).bind(id).fetch_optional(db).await?)
}

/// Booking + status history + photos.
pub async fn details(db: &PgPool, row: BookingRow, viewer: Role) -> AppResult<BookingOut> {
    let id = row.id;
    let mut out = row.into_out(viewer);
    out.history = Some(
        sqlx::query_as::<_, HistoryOut>(
            "SELECT from_status, to_status, note, created_at FROM booking_status_history WHERE booking_id = $1 ORDER BY id",
        )
        .bind(id)
        .fetch_all(db)
        .await?,
    );
    out.photos = Some(
        sqlx::query_scalar("SELECT url FROM booking_photos WHERE booking_id = $1 ORDER BY created_at")
            .bind(id)
            .fetch_all(db)
            .await?,
    );
    Ok(out)
}

// ---------- Writing ----------

pub const MAX_OPEN_BOOKINGS: i64 = 5;

pub struct NewBooking {
    pub service_id: Uuid,
    pub area_id: Uuid,
    pub address: String,
    pub location: LatLng,
    pub scheduled_for: Option<DateTime<Utc>>,
    pub note: Option<String>,
    pub photo_urls: Vec<String>,
}

/// UC-03 rules in one place, used by the app (`POST /bookings`) and the AI agent.
/// Returns (booking id, code).
pub async fn create_booking(st: &AppState, customer_id: Uuid, b: NewBooking) -> AppResult<(Uuid, String)> {
    b.location.validate()?;
    let address = crate::util::required(&b.address, "address")?;
    let mut tx = st.db.begin().await?;
    let svc_row: Option<(PriceType, Decimal, Option<Decimal>)> = sqlx::query_as(
        "SELECT s.price_type, s.price_min, s.price_max FROM services s \
         JOIN service_categories c ON c.id = s.category_id WHERE s.id = $1 AND s.is_active AND c.is_active",
    )
    .bind(b.service_id)
    .fetch_optional(&mut *tx)
    .await?;
    let (price_type, price_min, price_max) =
        svc_row.ok_or_else(|| AppError::bad("SERVICE_UNAVAILABLE", "This service is not available"))?;

    let inside: Option<bool> = sqlx::query_scalar(
        "SELECT boundary IS NULL OR ST_Covers(boundary, ST_SetSRID(ST_MakePoint($2, $3), 4326)::geography) \
         FROM areas WHERE id = $1 AND is_active",
    )
    .bind(b.area_id)
    .bind(b.location.lng)
    .bind(b.location.lat)
    .fetch_optional(&mut *tx)
    .await?;
    match inside {
        None => return Err(AppError::bad("INVALID_AREA", "Unknown area")),
        Some(false) => return Err(AppError::bad("OUT_OF_SERVICE_AREA", "This location is outside our service area")),
        Some(true) => {}
    }

    let open: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM bookings WHERE customer_id = $1 AND status IN ('requested','assigned','on_the_way','in_progress')",
    )
    .bind(customer_id)
    .fetch_one(&mut *tx)
    .await?;
    if open >= MAX_OPEN_BOOKINGS {
        return Err(AppError::conflict(
            "TOO_MANY_OPEN_BOOKINGS",
            format!("You can have at most {MAX_OPEN_BOOKINGS} open bookings"),
        ));
    }

    let (id, code): (Uuid, String) = sqlx::query_as(
        "INSERT INTO bookings (customer_id, service_id, area_id, address, location, scheduled_for, customer_note, \
         price_type_snapshot, price_min_snapshot, price_max_snapshot) \
         VALUES ($1, $2, $3, $4, ST_SetSRID(ST_MakePoint($5, $6), 4326)::geography, $7, $8, $9, $10, $11) RETURNING id, code",
    )
    .bind(customer_id)
    .bind(b.service_id)
    .bind(b.area_id)
    .bind(&address)
    .bind(b.location.lng)
    .bind(b.location.lat)
    .bind(b.scheduled_for)
    .bind(crate::util::non_empty(b.note))
    .bind(price_type)
    .bind(price_min)
    .bind(price_max)
    .fetch_one(&mut *tx)
    .await?;

    history(&mut tx, id, None, BookingStatus::Requested, customer_id, None).await?;
    for url in b.photo_urls.iter().filter(|u| !u.trim().is_empty()) {
        sqlx::query("INSERT INTO booking_photos (booking_id, url, uploaded_by) VALUES ($1, $2, $3)")
            .bind(id)
            .bind(url.trim())
            .bind(customer_id)
            .execute(&mut *tx)
            .await?;
    }
    notify::admins(
        &mut tx,
        customer_id,
        &Msg::new(
            "booking.created",
            format!("New booking {code}"),
            "A customer requested a service. Assign a worker.",
            format!("নতুন বুকিং {code}"),
            "একজন গ্রাহক সেবা চেয়েছেন। কর্মী নিয়োগ দিন।",
            json!({ "booking_id": id, "code": code }),
        ),
    )
    .await?;
    tx.commit().await?;
    Ok((id, code))
}

#[derive(FromRow)]
pub struct Locked {
    pub code: String,
    pub status: BookingStatus,
    pub customer_id: Uuid,
    pub worker_id: Option<Uuid>,
    pub service_id: Uuid,
    pub price_type: PriceType,
    pub price_min: Decimal,
    pub price_max: Option<Decimal>,
    pub final_amount: Option<Decimal>,
    pub commission_type: Option<CommissionType>,
    pub commission_value: Option<Decimal>,
    pub commission_amount: Decimal,
    pub payment_status: PaymentStatus,
}

/// `SELECT ... FOR UPDATE` and ownership check: customers see their own bookings,
/// workers only bookings assigned to them. Others get 404.
pub async fn lock(conn: &mut PgConnection, id: Uuid, actor: &AuthUser) -> AppResult<Locked> {
    let l: Locked = sqlx::query_as(
        "SELECT code, status, customer_id, worker_id, service_id, price_type_snapshot AS price_type, \
         price_min_snapshot AS price_min, price_max_snapshot AS price_max, final_amount, \
         commission_type_snapshot AS commission_type, commission_value_snapshot AS commission_value, \
         commission_amount, payment_status FROM bookings WHERE id = $1 FOR UPDATE",
    )
    .bind(id)
    .fetch_optional(conn)
    .await?
    .ok_or_else(AppError::not_found)?;
    let allowed = match actor.role {
        Role::Admin => true,
        Role::Customer => l.customer_id == actor.id,
        Role::Worker => l.worker_id == Some(actor.id),
    };
    if !allowed {
        return Err(AppError::not_found());
    }
    Ok(l)
}

pub async fn history(
    conn: &mut PgConnection,
    id: Uuid,
    from: Option<BookingStatus>,
    to: BookingStatus,
    by: Uuid,
    note: Option<&str>,
) -> AppResult<()> {
    sqlx::query(
        "INSERT INTO booking_status_history (booking_id, from_status, to_status, changed_by, note) VALUES ($1, $2, $3, $4, $5)",
    )
    .bind(id)
    .bind(from)
    .bind(to)
    .bind(by)
    .bind(note)
    .execute(conn)
    .await?;
    Ok(())
}

fn invalid_transition(from: BookingStatus, to: BookingStatus) -> AppError {
    AppError::conflict(
        "BOOKING_INVALID_TRANSITION",
        format!("Cannot move from {} to {}", from.as_str(), to.as_str()),
    )
}

/// on_the_way, in_progress or cancelled. Completion uses `complete`, assignment uses `assign`.
pub async fn transition(
    st: &AppState,
    id: Uuid,
    actor: &AuthUser,
    to: BookingStatus,
    note: Option<String>,
) -> AppResult<()> {
    let mut tx = st.db.begin().await?;
    let l = lock(&mut tx, id, actor).await?;

    if !booking_state::can_transition(l.status, to, actor.role) {
        if to == BookingStatus::Cancelled && actor.role == Role::Customer {
            return Err(AppError::conflict(
                "CANCEL_NOT_ALLOWED",
                "The worker is already on the way. Please call the admin to cancel.",
            ));
        }
        return Err(invalid_transition(l.status, to));
    }

    let data = json!({ "booking_id": id, "code": l.code });
    match to {
        BookingStatus::OnTheWay => {
            sqlx::query("UPDATE bookings SET status = $2, started_at = COALESCE(started_at, now()) WHERE id = $1")
                .bind(id)
                .bind(to)
                .execute(&mut *tx)
                .await?;
            let m = Msg::new(
                "booking.on_the_way",
                format!("Worker is on the way ({})", l.code),
                "Tap to track your worker on the map.",
                format!("কর্মী রওনা দিয়েছেন ({})", l.code),
                "ম্যাপে কর্মীকে দেখতে ট্যাপ করুন।",
                data,
            );
            notify::user(&mut tx, l.customer_id, &m).await?;
        }
        BookingStatus::InProgress => {
            sqlx::query("UPDATE bookings SET status = $2 WHERE id = $1").bind(id).bind(to).execute(&mut *tx).await?;
            let m = Msg::new(
                "booking.in_progress",
                format!("Work started ({})", l.code),
                "The worker has arrived and started the work.",
                format!("কাজ শুরু হয়েছে ({})", l.code),
                "কর্মী পৌঁছেছেন এবং কাজ শুরু করেছেন।",
                data,
            );
            notify::user(&mut tx, l.customer_id, &m).await?;
        }
        BookingStatus::Cancelled => {
            if actor.role == Role::Customer && note.is_none() {
                return Err(AppError::bad("VALIDATION_ERROR", "Please give a reason for cancelling"));
            }
            sqlx::query(
                "UPDATE bookings SET status = $2, cancelled_at = now(), cancelled_by = $3, cancel_reason = $4 WHERE id = $1",
            )
            .bind(id)
            .bind(to)
            .bind(actor.id)
            .bind(&note)
            .execute(&mut *tx)
            .await?;
            let m = Msg::new(
                "booking.cancelled",
                format!("Booking {} cancelled", l.code),
                note.clone().unwrap_or_else(|| "This booking was cancelled.".into()),
                format!("বুকিং {} বাতিল হয়েছে", l.code),
                note.clone().unwrap_or_else(|| "এই বুকিংটি বাতিল করা হয়েছে।".into()),
                data,
            );
            if actor.role != Role::Customer {
                notify::user(&mut tx, l.customer_id, &m).await?;
            }
            if let Some(w) = l.worker_id {
                notify::user(&mut tx, w, &m).await?;
            }
            notify::admins(&mut tx, actor.id, &m).await?;
        }
        _ => return Err(invalid_transition(l.status, to)),
    }

    history(&mut tx, id, Some(l.status), to, actor.id, note.as_deref()).await?;
    if actor.role == Role::Admin {
        audit::log(
            &mut tx,
            actor.id,
            "booking.status_changed",
            "booking",
            id,
            Some(json!({ "status": l.status })),
            Some(json!({ "status": to, "note": note })),
        )
        .await?;
    }
    tx.commit().await?;
    Ok(())
}

/// Worker (or admin) completes the job and records the cash collected (UC-07).
pub async fn complete(st: &AppState, id: Uuid, actor: &AuthUser, amount: Decimal) -> AppResult<()> {
    let mut tx = st.db.begin().await?;
    let l = lock(&mut tx, id, actor).await?;
    if !booking_state::can_transition(l.status, BookingStatus::Completed, actor.role) {
        return Err(invalid_transition(l.status, BookingStatus::Completed));
    }
    pricing::validate_amount(l.price_type, l.price_min, l.price_max, amount, actor.role == Role::Admin)
        .map_err(|m| AppError::bad("AMOUNT_OUT_OF_RANGE", m))?;

    let (ctype, cvalue): (CommissionType, Decimal) = sqlx::query_as(
        "SELECT c.commission_type, c.commission_value FROM services s \
         JOIN service_categories c ON c.id = s.category_id WHERE s.id = $1",
    )
    .bind(l.service_id)
    .fetch_one(&mut *tx)
    .await?;
    let commission = pricing::commission(ctype, cvalue, amount);

    sqlx::query(
        "UPDATE bookings SET status = 'completed', completed_at = now(), final_amount = $2, \
         commission_type_snapshot = $3, commission_value_snapshot = $4, commission_amount = $5, \
         payment_status = 'paid', paid_at = now() WHERE id = $1",
    )
    .bind(id)
    .bind(amount)
    .bind(ctype)
    .bind(cvalue)
    .bind(commission)
    .execute(&mut *tx)
    .await?;
    if let Some(w) = l.worker_id {
        sqlx::query("UPDATE workers SET completed_jobs = completed_jobs + 1 WHERE user_id = $1")
            .bind(w)
            .execute(&mut *tx)
            .await?;
    }
    history(&mut tx, id, Some(l.status), BookingStatus::Completed, actor.id, None).await?;
    let m = Msg::new(
        "booking.completed",
        format!("Job {} completed", l.code),
        format!("Paid in cash: ৳{amount}. Please rate your worker."),
        format!("কাজ {} সম্পন্ন", l.code),
        format!("নগদ পরিশোধ: ৳{amount}। অনুগ্রহ করে কর্মীকে রেটিং দিন।"),
        json!({ "booking_id": id, "code": l.code }),
    );
    notify::user(&mut tx, l.customer_id, &m).await?;
    tx.commit().await?;

    notify::sms_user(
        st,
        l.customer_id,
        &format!("Janata Service Point: job {} completed. Paid ৳{amount} in cash. Thank you!", l.code),
        &format!("জনতা সার্ভিস পয়েন্ট: কাজ {} সম্পন্ন। নগদ ৳{amount} পরিশোধিত। ধন্যবাদ!", l.code),
    )
    .await;
    Ok(())
}

/// Admin assigns or reassigns a worker (UC-04).
pub async fn assign(st: &AppState, id: Uuid, admin: &AuthUser, worker_id: Uuid) -> AppResult<()> {
    let mut tx = st.db.begin().await?;
    let l = lock(&mut tx, id, admin).await?;
    if !booking_state::can_assign(l.status) {
        return Err(invalid_transition(l.status, BookingStatus::Assigned));
    }
    if l.worker_id == Some(worker_id) {
        return Err(AppError::conflict("ALREADY_ASSIGNED", "This worker is already assigned"));
    }
    let eligible: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM workers w JOIN users u ON u.id = w.user_id \
         JOIN worker_skills ws ON ws.worker_id = w.user_id AND ws.service_id = $2 \
         WHERE w.user_id = $1 AND w.is_active AND u.status = 'active')",
    )
    .bind(worker_id)
    .bind(l.service_id)
    .fetch_one(&mut *tx)
    .await?;
    if !eligible {
        return Err(AppError::bad(
            "WORKER_NOT_ELIGIBLE",
            "This worker is inactive or does not have the skill for this service",
        ));
    }

    sqlx::query("UPDATE bookings SET worker_id = $2, status = 'assigned', assigned_at = now() WHERE id = $1")
        .bind(id)
        .bind(worker_id)
        .execute(&mut *tx)
        .await?;
    let note = if l.worker_id.is_some() { "Reassigned" } else { "Assigned" };
    history(&mut tx, id, Some(l.status), BookingStatus::Assigned, admin.id, Some(note)).await?;
    audit::log(
        &mut tx,
        admin.id,
        "booking.assigned",
        "booking",
        id,
        Some(json!({ "worker_id": l.worker_id, "status": l.status })),
        Some(json!({ "worker_id": worker_id, "status": "assigned" })),
    )
    .await?;

    let data = json!({ "booking_id": id, "code": l.code });
    notify::user(
        &mut tx,
        worker_id,
        &Msg::new(
            "job.assigned",
            format!("New job {}", l.code),
            "You have a new job. Open it to see the address.",
            format!("নতুন কাজ {}", l.code),
            "আপনার একটি নতুন কাজ আছে। ঠিকানা দেখতে খুলুন।",
            data.clone(),
        ),
    )
    .await?;
    notify::user(
        &mut tx,
        l.customer_id,
        &Msg::new(
            "booking.assigned",
            format!("Worker assigned ({})", l.code),
            "A worker has been assigned to your booking.",
            format!("কর্মী নিয়োগ হয়েছে ({})", l.code),
            "আপনার বুকিংয়ে একজন কর্মী নিয়োগ করা হয়েছে।",
            data.clone(),
        ),
    )
    .await?;
    if let Some(old) = l.worker_id {
        notify::user(
            &mut tx,
            old,
            &Msg::new(
                "job.unassigned",
                format!("Job {} removed", l.code),
                "This job has been given to another worker.",
                format!("কাজ {} সরানো হয়েছে", l.code),
                "এই কাজটি অন্য কর্মীকে দেওয়া হয়েছে।",
                data,
            ),
        )
        .await?;
    }
    tx.commit().await?;

    notify::sms_user(
        st,
        worker_id,
        &format!("Janata Service Point: new job {}. Open the app for details.", l.code),
        &format!("জনতা সার্ভিস পয়েন্ট: নতুন কাজ {}। বিস্তারিত অ্যাপে দেখুন।", l.code),
    )
    .await;
    notify::sms_user(
        st,
        l.customer_id,
        &format!("Janata Service Point: a worker has been assigned to booking {}.", l.code),
        &format!("জনতা সার্ভিস পয়েন্ট: বুকিং {} এ কর্মী নিয়োগ হয়েছে।", l.code),
    )
    .await;
    Ok(())
}

/// Admin corrects amount / payment status of a completed job. Commission is recalculated from the snapshot.
pub async fn correct_payment(
    st: &AppState,
    id: Uuid,
    admin: &AuthUser,
    final_amount: Option<Decimal>,
    payment_status: Option<PaymentStatus>,
) -> AppResult<()> {
    let mut tx = st.db.begin().await?;
    let l = lock(&mut tx, id, admin).await?;
    if l.status != BookingStatus::Completed {
        return Err(AppError::conflict("BOOKING_NOT_COMPLETED", "Only completed bookings can be corrected"));
    }
    let amount = final_amount.or(l.final_amount).unwrap_or(Decimal::ZERO);
    pricing::validate_amount(l.price_type, l.price_min, l.price_max, amount, true)
        .map_err(|m| AppError::bad("AMOUNT_OUT_OF_RANGE", m))?;
    let ctype = l.commission_type.unwrap_or(CommissionType::Percent);
    let cvalue = l.commission_value.unwrap_or(Decimal::ZERO);
    let commission = pricing::commission(ctype, cvalue, amount);
    let pay = payment_status.unwrap_or(l.payment_status);

    sqlx::query(
        "UPDATE bookings SET final_amount = $2, commission_amount = $3, payment_status = $4, \
         paid_at = CASE WHEN $4 = 'paid'::payment_status THEN COALESCE(paid_at, now()) ELSE NULL END WHERE id = $1",
    )
    .bind(id)
    .bind(amount)
    .bind(commission)
    .bind(pay)
    .execute(&mut *tx)
    .await?;
    audit::log(
        &mut tx,
        admin.id,
        "booking.payment_corrected",
        "booking",
        id,
        Some(json!({ "final_amount": l.final_amount, "commission_amount": l.commission_amount, "payment_status": l.payment_status })),
        Some(json!({ "final_amount": amount, "commission_amount": commission, "payment_status": pay })),
    )
    .await?;
    tx.commit().await?;
    Ok(())
}

/// Recalculate worker and service rating averages from visible reviews.
pub async fn recalc_ratings(conn: &mut PgConnection, worker_id: Uuid, service_id: Uuid) -> AppResult<()> {
    sqlx::query(
        "UPDATE workers SET (avg_rating, rating_count) = \
         (SELECT COALESCE(ROUND(AVG(rating)::numeric, 2), 0), COUNT(*) FROM reviews WHERE worker_id = $1 AND NOT is_hidden) \
         WHERE user_id = $1",
    )
    .bind(worker_id)
    .execute(&mut *conn)
    .await?;
    sqlx::query(
        "UPDATE services SET (avg_rating, rating_count) = \
         (SELECT COALESCE(ROUND(AVG(rating)::numeric, 2), 0), COUNT(*) FROM reviews WHERE service_id = $1 AND NOT is_hidden) \
         WHERE id = $1",
    )
    .bind(service_id)
    .execute(&mut *conn)
    .await?;
    Ok(())
}
