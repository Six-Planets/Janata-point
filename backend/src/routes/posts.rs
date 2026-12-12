//! Management Facebook Page Post Suggestions & Publishing Routes.

use axum::{
    extract::{Path, Query, State},
    http::StatusCode,
    Json,
};
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sqlx::FromRow;
use uuid::Uuid;

use crate::{
    auth::AdminUser,
    error::{AppError, AppResult},
    integrations::facebook,
    state::AppState,
};

#[derive(Debug, Serialize, FromRow)]
pub struct FacebookPostOut {
    pub id: Uuid,
    pub category: String,
    pub occasion_type: Option<String>,
    pub title: String,
    pub caption_bn: String,
    pub caption_en: String,
    pub hashtags: String,
    pub image_url: Option<String>,
    pub status: String,
    pub fb_post_id: Option<String>,
    pub published_at: Option<DateTime<Utc>>,
    pub created_at: DateTime<Utc>,
    pub updated_at: DateTime<Utc>,
}

#[derive(Debug, Serialize)]
pub struct PostSuggestionOut {
    pub id: &'static str,
    pub category: &'static str,
    pub occasion_type: Option<&'static str>,
    pub badge_label: &'static str,
    pub title_en: String,
    pub title_bn: String,
    pub caption_en: String,
    pub caption_bn: String,
    pub hashtags: String,
}

#[derive(Debug, Deserialize)]
pub struct ListPostsQuery {
    pub status: Option<String>,
    pub category: Option<String>,
}

#[derive(Debug, Deserialize)]
pub struct CreatePostReq {
    pub category: String,
    pub occasion_type: Option<String>,
    pub title: Option<String>,
    pub caption_bn: Option<String>,
    pub caption_en: Option<String>,
    pub hashtags: Option<String>,
    pub image_url: Option<String>,
    #[serde(default)]
    pub publish_now: bool,
}

#[derive(Debug, Deserialize)]
pub struct UpdatePostReq {
    pub category: Option<String>,
    pub occasion_type: Option<String>,
    pub title: Option<String>,
    pub caption_bn: Option<String>,
    pub caption_en: Option<String>,
    pub hashtags: Option<String>,
    pub image_url: Option<String>,
    pub status: Option<String>,
    #[serde(default)]
    pub publish_now: bool,
}

fn clean_opt(v: Option<String>) -> Option<String> {
    v.map(|s| s.trim().to_string()).filter(|s| !s.is_empty())
}

fn valid_category(cat: &str) -> AppResult<&str> {
    match cat {
        "todays_order" | "custom" | "special_occasion" | "notice" | "new_deal" | "current_deal" | "promo"
        | "page_activity" => Ok(cat),
        _ => Err(AppError::bad("VALIDATION_ERROR", "Invalid post category")),
    }
}

fn combine_fb_message(caption_bn: &str, caption_en: &str, hashtags: &str) -> String {
    let mut parts = Vec::new();
    if !caption_bn.trim().is_empty() {
        parts.push(caption_bn.trim().to_string());
    }
    if !caption_en.trim().is_empty() {
        parts.push(caption_en.trim().to_string());
    }
    if !hashtags.trim().is_empty() {
        parts.push(hashtags.trim().to_string());
    }
    parts.join("\n\n")
}

/// `GET /v1/admin/post-suggestions` — Generates live Facebook Page post ideas from current activity.
pub async fn suggestions(
    State(st): State<AppState>,
    AdminUser(_admin): AdminUser,
) -> AppResult<Json<Value>> {
    let todays_bookings: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM bookings WHERE created_at >= date_trunc('day', now())",
    )
    .fetch_one(&st.db)
    .await
    .unwrap_or(0);

    let todays_msg_orders: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM message_orders WHERE created_at >= date_trunc('day', now())",
    )
    .fetch_one(&st.db)
    .await
    .unwrap_or(0);

    let todays_orders = todays_bookings + todays_msg_orders;

    let fb_messages_7d: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM message_orders WHERE source = 'facebook_page' AND created_at >= now() - interval '7 days'",
    )
    .fetch_one(&st.db)
    .await
    .unwrap_or(0);

    let total_messages_7d: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM message_orders WHERE created_at >= now() - interval '7 days'",
    )
    .fetch_one(&st.db)
    .await
    .unwrap_or(0);

    let active_workers: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM workers WHERE is_active = true",
    )
    .fetch_one(&st.db)
    .await
    .unwrap_or(0);

    let latest_worker_name: Option<String> = sqlx::query_scalar(
        "SELECT u.name FROM workers w JOIN users u ON u.id = w.user_id \
         WHERE w.is_active = true AND u.name IS NOT NULL \
         ORDER BY w.created_at DESC LIMIT 1",
    )
    .fetch_optional(&st.db)
    .await
    .unwrap_or(None)
    .flatten();

    let latest_review: Option<(i16, String)> = sqlx::query_as(
        "SELECT rating, COALESCE(comment, '') FROM reviews WHERE rating >= 4 AND is_visible = true ORDER BY created_at DESC LIMIT 1",
    )
    .fetch_optional(&st.db)
    .await
    .unwrap_or(None);

    let worker_display = latest_worker_name.unwrap_or_else(|| "our newest verified technician".to_string());
    let (rev_rating, rev_quote) = match latest_review {
        Some((r, q)) if !q.trim().is_empty() => (r, q),
        _ => (5, "Fast arrival, super clean AC servicing and very polite behavior!".to_string()),
    };

    let items = vec![
        PostSuggestionOut {
            id: "sug_todays_order",
            category: "todays_order",
            occasion_type: None,
            badge_label: "Today's Order",
            title_en: format!("Today's Orders Update ({todays_orders} active today)"),
            title_bn: format!("আজকের অর্ডার আপডেট (আজ মোট {todays_orders}টি অর্ডার)"),
            caption_en: format!(
                "📦 Busy day at Janata Service Point! {todays_orders} orders & bookings already placed today with {active_workers} verified experts on standby across town.\nNeed AC servicing, hot food delivery, or a monthly flat/office? Just message us right here!"
            ),
            caption_bn: format!(
                "📦 জনতা সার্ভিস পয়েন্টে আজ দারুণ ব্যস্ততা! আজই ইতোমধ্যে {todays_orders}টি অর্ডার ও বুকিং সম্পন্ন হয়েছে এবং {active_workers} জন দক্ষ কর্মী প্রস্তুত আছেন।\nএসি সার্ভিসিং, খাবার ডেলিভারি বা বাসা/অফিস ভাড়ার জন্য এখনই ইনবক্স করুন!"
            ),
            hashtags: "#JanataServicePoint #TodaysOrders #LocalService #HomeService".to_string(),
        },
        PostSuggestionOut {
            id: "sug_page_activity",
            category: "page_activity",
            occasion_type: None,
            badge_label: "FB Activity",
            title_en: format!("Facebook Page Inbox Spotlight ({fb_messages_7d} FB · {total_messages_7d} total msgs)"),
            title_bn: format!("ফেসবুক পেজ অ্যাক্টিভিটি ({fb_messages_7d}টি পেজ মেসেজ)"),
            caption_en: format!(
                "💬 Thank you for staying active on our Facebook Page ({fb_messages_7d} direct Page orders & {total_messages_7d} messages this week)!\nSend your order directly on Messenger or in our app's Floating Message Box — we dispatch in minutes!"
            ),
            caption_bn: format!(
                "💬 আমাদের ফেসবুক পেজে সক্রিয় থাকার জন্য ধন্যবাদ (এই সপ্তাহে {fb_messages_7d}টি পেজ অর্ডার ও {total_messages_7d}টি মেসেজ)!\nমেসেঞ্জারে বা আমাদের অ্যাপের ফ্লোটিং মেসেজ বক্সে আপনার অর্ডার লিখে পাঠালেই দ্রুত ডেলিভারি ও সেবা পৌঁছে যাবে!"
            ),
            hashtags: "#FacebookOrder #MessengerOrder #JanataServicePoint".to_string(),
        },
        PostSuggestionOut {
            id: "sug_new_deal",
            category: "new_deal",
            occasion_type: None,
            badge_label: "New Deal",
            title_en: "New Deal: AC Servicing + Deep Foam Cleaning Add-In".to_string(),
            title_bn: "নতুন ডিল: এসি সার্ভিসিং + ডিপ ফোম ক্লিনিং অ্যাড-ইন".to_string(),
            caption_en: "❄️ NEW DEAL: Beat the heat! Book AC Servicing and add Deep Foam Jet Cleaning or Gas Refill as a 1-tap add-in — our technician arrives 100% prepared with pressure pump & checklist.\nMessage \"AC servicing + foam\" to auto-order today!".to_string(),
            caption_bn: "❄️ নতুন ডিল: গরমে স্বস্তি! এসি সার্ভিসিং অর্ডারের সাথেই ১ ট্যাপে ডিপ ফোম ক্লিনিং বা গ্যাস রিফিল অ্যাড-ইন যোগ করুন — কর্মী সব যন্ত্রপাতি প্রস্তুত নিয়েই আসবেন।\nআজই মেসেজ করুন অথবা অ্যাপ থেকে অর্ডার করুন!".to_string(),
            hashtags: "#ACServicing #NewDeal #SummerReady #JanataServicePoint".to_string(),
        },
        PostSuggestionOut {
            id: "sug_current_deal",
            category: "current_deal",
            occasion_type: None,
            badge_label: "Current Deal",
            title_en: "Current Deal: Monthly Home & Office Rent (0% Platform Fee)".to_string(),
            title_bn: "চলমান ডিল: মাসিক বাসা ও অফিস ভাড়া (০% প্ল্যাটফর্ম ফি)".to_string(),
            caption_en: "🏢 CURRENT DEAL: Looking for a family flat, startup office, or shop on monthly basis? Book directly on Janata Service Point with ৳0 (0%) Platform Fee! Owners can also list free." .to_string(),
            caption_bn: "🏢 চলমান ডিল: মাসিক ভিত্তিতে ফ্যামিলি ফ্ল্যাট, অফিস বা দোকান খুঁজছেন? জনতা সার্ভিস পয়েন্টে বুক করুন সম্পূর্ণ ০% প্ল্যাটফর্ম ফি-তে (৳০ চার্জ)! মালিকরাও ফ্রি বিজ্ঞাপন দিতে পারবেন।".to_string(),
            hashtags: "#MonthlyRent #OfficeSpace #ZeroPlatformFee #HomeRent".to_string(),
        },
        PostSuggestionOut {
            id: "sug_promo",
            category: "promo",
            occasion_type: None,
            badge_label: "Promo",
            title_en: "Promo Code JANATA25 (25% OFF) & FREEDEL".to_string(),
            title_bn: "প্রোমো কোড JANATA25 (২৫% ছাড়) ও ফ্রি ডেলিভারি".to_string(),
            caption_en: "🎉 PROMO ALERT: Craving Kacchi Biryani, Burger, or Khichuri? Apply code JANATA25 for 25% OFF (up to ৳160) or FREEDEL for free delivery! Chat live with your assigned rider right inside the app 🛵".to_string(),
            caption_bn: "🎉 প্রোমো অফার: কাচ্চি বিরিয়ানি, বার্গার বা খিচুড়ি অর্ডারে ব্যবহার করুন JANATA25 (২৫% ছাড়, সর্বোচ্চ ৳১৬০) অথবা FREEDEL (ফ্রি ডেলিভারি)! রাইডারের সাথে অ্যাপেই লাইভ চ্যাট করুন 🛵".to_string(),
            hashtags: "#PromoCode #JANATA25 #FoodDelivery #FreeDelivery".to_string(),
        },
        PostSuggestionOut {
            id: "sug_special_joining",
            category: "special_occasion",
            occasion_type: Some("new_joining"),
            badge_label: "Special · New Joining",
            title_en: format!("Welcome New Joining: {worker_display}"),
            title_bn: format!("স্বাগতম নতুন সদস্য: {worker_display}"),
            caption_en: format!(
                "🌟 SPECIAL WELCOME: Please welcome {worker_display} to the Janata Service Point team! Now we have {active_workers} verified professionals ready to serve your neighborhood faster than ever."
            ),
            caption_bn: format!(
                "🌟 নতুন সদস্যের যোগদান: জনতা সার্ভিস পয়েন্ট টিমে স্বাগতম {worker_display}-কে! এখন মোট {active_workers} জন যাচাইকৃত কর্মী আপনার এলাকায় আরও দ্রুত সেবা দিতে প্রস্তুত।"
            ),
            hashtags: "#NewJoining #WelcomeToTheTeam #VerifiedExperts".to_string(),
        },
        PostSuggestionOut {
            id: "sug_special_customer",
            category: "special_occasion",
            occasion_type: Some("customer_response"),
            badge_label: "Special · Customer Response",
            title_en: "Customer Love & Review Spotlight".to_string(),
            title_bn: "গ্রাহকের ভালোবাসা ও রিভিউ".to_string(),
            caption_en: format!(
                "⭐ CUSTOMER RESPONSE ({rev_rating}/5):\n\"{rev_quote}\"\nThank you for trusting Janata Service Point! Your feedback keeps our town service standard high."
            ),
            caption_bn: format!(
                "⭐ গ্রাহকের মতামত ({rev_rating}/৫):\n\"{rev_quote}\"\nজনতা সার্ভিস পয়েন্টের প্রতি আপনার আস্থার জন্য আন্তরিক ধন্যবাদ!"
            ),
            hashtags: "#CustomerReview #5StarService #ThankYou".to_string(),
        },
        PostSuggestionOut {
            id: "sug_special_group",
            category: "special_occasion",
            occasion_type: Some("group_response"),
            badge_label: "Special · Group Response",
            title_en: "Town Community & Group Appreciation".to_string(),
            title_bn: "এলাকাবাসী ও গ্রুপের প্রতি কৃতজ্ঞতা".to_string(),
            caption_en: "🤝 COMMUNITY GRATITUDE: Huge thanks to our local town group members for referring neighbors, sharing honest reviews, and supporting our local technicians, riders, and property owners!".to_string(),
            caption_bn: "🤝 গ্রুপ ও এলাকাবাসীর প্রতি কৃতজ্ঞতা: আমাদের স্থানীয় গ্রুপে প্রতিবেশীদের রেফার করার জন্য এবং স্থানীয় কর্মী, রাইডার ও বাড়িওয়ালাদের পাশে থাকার জন্য সবাইকে অসংখ্য ধন্যবাদ!".to_string(),
            hashtags: "#TownCommunity #GroupSupport #JanataFamily".to_string(),
        },
        PostSuggestionOut {
            id: "sug_notice",
            category: "notice",
            occasion_type: None,
            badge_label: "Notice",
            title_en: "Important Service Hours & Booking Notice".to_string(),
            title_bn: "গুরুত্বপূর্ণ সেবা সময়সূচি বিজ্ঞপ্তি".to_string(),
            caption_en: "📢 IMPORTANT NOTICE: Our home repair, AC servicing, monthly rental desk, and food delivery teams operate daily from 8:00 AM – 10:30 PM. Emergency bookings can still be dropped anytime in our app or Facebook inbox!".to_string(),
            caption_bn: "📢 জরুরি বিজ্ঞপ্তি: আমাদের হোম সার্ভিস, এসি মেরামত, বাসা ভাড়া ও খাবার ডেলিভারি প্রতিদিন সকাল ৮:০০টা থেকে রাত ১০:৩০টা পর্যন্ত চালু থাকে। যেকোনো সময় অ্যাপ বা পেজ ইনবক্সে অর্ডার রেখে যেতে পারেন!".to_string(),
            hashtags: "#Notice #ServiceHours #JanataServicePoint".to_string(),
        },
        PostSuggestionOut {
            id: "sug_custom",
            category: "custom",
            occasion_type: None,
            badge_label: "Custom",
            title_en: "Custom Facebook Page Post".to_string(),
            title_bn: "কাস্টম ফেসবুক পোস্ট".to_string(),
            caption_en: "Write your own announcement, offer, or update for our town customers right here.".to_string(),
            caption_bn: "আপনার নিজস্ব ঘোষণা, অফার বা আপডেট এখানে লিখে ফেসবুক পেজে প্রকাশ করুন।".to_string(),
            hashtags: "#JanataServicePoint #TownUpdate".to_string(),
        },
    ];

    Ok(Json(json!({
        "signals": {
            "todays_orders": todays_orders,
            "fb_messages_7d": fb_messages_7d,
            "total_messages_7d": total_messages_7d,
            "active_workers": active_workers
        },
        "suggestions": items
    })))
}

/// `GET /v1/admin/posts` — List saved drafts and published Facebook Page posts.
pub async fn list_posts(
    State(st): State<AppState>,
    AdminUser(_admin): AdminUser,
    Query(q): Query<ListPostsQuery>,
) -> AppResult<Json<Value>> {
    let status = clean_opt(q.status);
    let category = clean_opt(q.category);

    let items: Vec<FacebookPostOut> = sqlx::query_as(
        "SELECT id, category, occasion_type, title, caption_bn, caption_en, hashtags, \
                image_url, status, fb_post_id, published_at, created_at, updated_at \
         FROM facebook_posts \
         WHERE ($1::text IS NULL OR status = $1) \
           AND ($2::text IS NULL OR category = $2) \
         ORDER BY created_at DESC LIMIT 100",
    )
    .bind(status)
    .bind(category)
    .fetch_all(&st.db)
    .await?;

    Ok(Json(json!({ "items": items })))
}

/// `POST /v1/admin/posts` — Create a draft post or immediately publish to Facebook Page.
pub async fn create_post(
    State(st): State<AppState>,
    AdminUser(admin): AdminUser,
    Json(req): Json<CreatePostReq>,
) -> AppResult<(StatusCode, Json<FacebookPostOut>)> {
    let category = valid_category(req.category.trim())?;
    let occasion_type = clean_opt(req.occasion_type);
    let title = req.title.unwrap_or_default().trim().to_string();
    let caption_bn = req.caption_bn.unwrap_or_default().trim().to_string();
    let caption_en = req.caption_en.unwrap_or_default().trim().to_string();
    let hashtags = req.hashtags.unwrap_or_default().trim().to_string();
    let image_url = clean_opt(req.image_url);

    if caption_bn.is_empty() && caption_en.is_empty() {
        return Err(AppError::bad("VALIDATION_ERROR", "Caption (Bangla or English) cannot be empty"));
    }

    let (status, fb_post_id, published_at) = if req.publish_now {
        let message = combine_fb_message(&caption_bn, &caption_en, &hashtags);
        let fid = facebook::publish_page_post(&st, &message, image_url.as_deref())
            .await
            .map_err(|e| AppError::bad("FACEBOOK_PUBLISH_FAILED", e))?;
        ("published", Some(fid), Some(Utc::now()))
    } else {
        ("draft", None, None)
    };

    let created: FacebookPostOut = sqlx::query_as(
        "INSERT INTO facebook_posts \
         (category, occasion_type, title, caption_bn, caption_en, hashtags, image_url, status, fb_post_id, published_at, created_by) \
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11) \
         RETURNING id, category, occasion_type, title, caption_bn, caption_en, hashtags, \
                   image_url, status, fb_post_id, published_at, created_at, updated_at",
    )
    .bind(category)
    .bind(occasion_type)
    .bind(&title)
    .bind(&caption_bn)
    .bind(&caption_en)
    .bind(&hashtags)
    .bind(image_url)
    .bind(status)
    .bind(fb_post_id)
    .bind(published_at)
    .bind(admin.id)
    .fetch_one(&st.db)
    .await?;

    Ok((StatusCode::CREATED, Json(created)))
}

/// `PATCH /v1/admin/posts/:id` — Update post content/category and optionally publish to Facebook Page.
pub async fn update_post(
    State(st): State<AppState>,
    AdminUser(_admin): AdminUser,
    Path(id): Path<Uuid>,
    Json(req): Json<UpdatePostReq>,
) -> AppResult<Json<FacebookPostOut>> {
    let category = match req.category.as_deref().map(str::trim).filter(|s| !s.is_empty()) {
        Some(c) => Some(valid_category(c)?),
        None => None,
    };
    if let Some(ref s) = req.status {
        if !matches!(s.as_str(), "draft" | "scheduled" | "published" | "failed") {
            return Err(AppError::bad("VALIDATION_ERROR", "Invalid post status"));
        }
    }

    let mut row: FacebookPostOut = sqlx::query_as(
        "UPDATE facebook_posts SET \
           category = COALESCE($2, category), \
           occasion_type = COALESCE($3, occasion_type), \
           title = COALESCE($4, title), \
           caption_bn = COALESCE($5, caption_bn), \
           caption_en = COALESCE($6, caption_en), \
           hashtags = COALESCE($7, hashtags), \
           image_url = COALESCE($8, image_url), \
           status = COALESCE($9, status), \
           updated_at = now() \
         WHERE id = $1 \
         RETURNING id, category, occasion_type, title, caption_bn, caption_en, hashtags, \
                   image_url, status, fb_post_id, published_at, created_at, updated_at",
    )
    .bind(id)
    .bind(category)
    .bind(clean_opt(req.occasion_type))
    .bind(clean_opt(req.title))
    .bind(clean_opt(req.caption_bn))
    .bind(clean_opt(req.caption_en))
    .bind(clean_opt(req.hashtags))
    .bind(clean_opt(req.image_url))
    .bind(clean_opt(req.status))
    .fetch_optional(&st.db)
    .await?
    .ok_or_else(AppError::not_found)?;

    if req.publish_now {
        let message = combine_fb_message(&row.caption_bn, &row.caption_en, &row.hashtags);
        let fid = facebook::publish_page_post(&st, &message, row.image_url.as_deref())
            .await
            .map_err(|e| AppError::bad("FACEBOOK_PUBLISH_FAILED", e))?;
        row = sqlx::query_as(
            "UPDATE facebook_posts SET status = 'published', fb_post_id = $2, published_at = now(), updated_at = now() \
             WHERE id = $1 \
             RETURNING id, category, occasion_type, title, caption_bn, caption_en, hashtags, \
                       image_url, status, fb_post_id, published_at, created_at, updated_at",
        )
        .bind(id)
        .bind(fid)
        .fetch_one(&st.db)
        .await?;
    }

    Ok(Json(row))
}

/// `POST /v1/admin/posts/:id/publish` — Publish an existing draft post to the connected Facebook Page.
pub async fn publish_post(
    State(st): State<AppState>,
    AdminUser(_admin): AdminUser,
    Path(id): Path<Uuid>,
) -> AppResult<Json<FacebookPostOut>> {
    let existing: FacebookPostOut = sqlx::query_as(
        "SELECT id, category, occasion_type, title, caption_bn, caption_en, hashtags, \
                image_url, status, fb_post_id, published_at, created_at, updated_at \
         FROM facebook_posts WHERE id = $1",
    )
    .bind(id)
    .fetch_optional(&st.db)
    .await?
    .ok_or_else(AppError::not_found)?;

    let message = combine_fb_message(&existing.caption_bn, &existing.caption_en, &existing.hashtags);
    let fid = facebook::publish_page_post(&st, &message, existing.image_url.as_deref())
        .await
        .map_err(|e| AppError::bad("FACEBOOK_PUBLISH_FAILED", e))?;

    let updated: FacebookPostOut = sqlx::query_as(
        "UPDATE facebook_posts SET status = 'published', fb_post_id = $2, published_at = now(), updated_at = now() \
         WHERE id = $1 \
         RETURNING id, category, occasion_type, title, caption_bn, caption_en, hashtags, \
                   image_url, status, fb_post_id, published_at, created_at, updated_at",
    )
    .bind(id)
    .bind(fid)
    .fetch_one(&st.db)
    .await?;

    Ok(Json(updated))
}
