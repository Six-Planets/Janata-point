# Database Design
**Engine:** PostgreSQL 16 + PostGIS 3  **Access:** SQLx (Rust)  **Migrations:** [`backend/migrations/`](../backend/migrations/) (the source of truth, run automatically when the API starts)

## 1. Conventions
- Primary keys are `UUID` (`gen_random_uuid()`). Bookings also get a short readable `code` (`JSP-24017`).
- Every table has `created_at TIMESTAMPTZ DEFAULT now()`. Mutable tables also have `updated_at`, which a trigger keeps current.
- Money is `NUMERIC(10,2)` in BDT. Never use floats for money.
- Locations are `GEOGRAPHY(POINT, 4326)` (longitude, latitude), with GiST indexes for distance queries.
- Bilingual text is stored as paired columns: `name_bn`, `name_en`.
- Enums are PostgreSQL `ENUM` types, mapped to Rust enums with `#[derive(sqlx::Type)]`.
- Rows are soft-deleted (`is_active` / `status`) when history depends on them.
- Photos are files, not database rows. They are stored on the `uploads` volume, and tables keep only their URL (`/v1/files/<uuid>.jpg`) in `users.photo_url`, `services.image_url`, `workers.nid_photo_url`, `booking_photos.url`, `complaints.photo_urls` and `rent_listing_photos.url`. Removing a photo from a record does not delete the file yet.

## 2. ER diagram

```mermaid
erDiagram
    users ||--o| workers : "is (if role=worker)"
    users ||--o{ bookings : "books (customer)"
    workers ||--o{ bookings : "assigned to"
    workers ||--o{ worker_skills : has
    services ||--o{ worker_skills : "skill of"
    service_categories ||--o{ services : contains
    services ||--o{ bookings : "booked as"
    areas ||--o{ bookings : in
    areas ||--o{ workers : "home area"
    areas ||--o{ rent_listings : in
    bookings ||--o{ booking_status_history : logs
    bookings ||--o{ booking_photos : has
    bookings ||--o| reviews : "rated by"
    bookings ||--o{ complaints : "about"
    bookings ||--o{ location_pings : "tracked by"
    workers ||--o| worker_locations : "last seen"
    workers ||--o{ commission_settlements : pays
    users ||--o{ rent_listings : owns
    rent_listings ||--o{ rent_listing_photos : has
    rent_listings ||--o{ rent_enquiries : receives
    users ||--o{ rent_enquiries : sends
    users ||--o{ device_tokens : has
    users ||--o{ notifications : receives
    users ||--o{ audit_log : performs
```

## 3. Tables

### 3.1 Identity and auth
**users**
| Column | Type | Notes |
|--------|------|-------|
| id | uuid PK | |
| phone | varchar(14) UNIQUE NOT NULL | E.164, `+8801XXXXXXXXX` |
| name | varchar(100) | Null until the profile is completed |
| role | user_role | `customer` \| `worker` \| `admin` |
| language | lang | `bn` (default) \| `en` |
| photo_url | text | |
| status | user_status | `active` \| `blocked` |
| last_login_at | timestamptz | |

**otp_codes:** `id`, `phone`, `code_hash` (SHA-256 of code + pepper), `expires_at`, `attempts` (max 5), `consumed_at`. Index on `(phone, created_at DESC)`.

**refresh_tokens:** `id`, `user_id` FK, `token_hash` UNIQUE, `expires_at`, `revoked_at`, `user_agent`. Rotated on every refresh.

**device_tokens:** `id`, `user_id` FK, `fcm_token` UNIQUE, `platform` (`android`/`web`), `updated_at`.

### 3.2 Catalog and areas
**areas:** `id`, `name_bn`, `name_en`, `boundary GEOGRAPHY(POLYGON)` (nullable), `is_active`, `sort_order`.

**service_categories**
| Column | Type | Notes |
|--------|------|-------|
| id | uuid PK | |
| slug | varchar(50) UNIQUE | `home-repair`, `cleaning`, `paperwork` |
| name_bn / name_en | varchar(100) | |
| icon_url | text | |
| commission_type | commission_type | `percent` \| `flat` |
| commission_value | numeric(10,2) | e.g. 10.00 (= 10%) or 50.00 (= ৳50) |
| is_active, sort_order | | |

**services**
| Column | Type | Notes |
|--------|------|-------|
| id | uuid PK | |
| category_id | uuid FK | |
| name_bn / name_en | varchar(150) | |
| description_bn / description_en | text | |
| included_bn / included_en | text[] | Bullet list of what is included |
| price_type | price_type | `fixed` \| `range` \| `inspection` |
| price_min | numeric(10,2) | fixed price, range minimum, or visit charge |
| price_max | numeric(10,2) | Only for `range` |
| price_unit_bn / price_unit_en | varchar(30) | "per visit", "per hour", "per sq ft" |
| image_url | text | |
| avg_rating, rating_count | numeric(3,2), int | Denormalised from reviews |
| is_active, sort_order | | |

### 3.3 Workers
**workers** (1:1 with users where role = worker)
| Column | Type | Notes |
|--------|------|-------|
| user_id | uuid PK FK users | |
| nid_number | varchar(20) UNIQUE | Visible to admin only |
| nid_photo_url | text | Optional |
| address | text | |
| home_area_id | uuid FK areas | |
| is_available | bool | The worker's own toggle |
| is_active | bool | The admin's switch. Inactive workers cannot be assigned |
| avg_rating, rating_count, completed_jobs | | Denormalised |
| notes | text | Admin-only notes |
| joined_at | date | |

**worker_skills:** `(worker_id, service_id)` composite PK.

**worker_locations:** `worker_id` PK, `location GEOGRAPHY(POINT)`, `accuracy_m`, `updated_at`. Holds the latest position, updated in place.

**location_pings:** `id BIGSERIAL`, `booking_id`, `worker_id`, `location`, `recorded_at`. The trail of a job, deleted 30 days after the job ends.

### 3.4 Bookings
**bookings**
| Column | Type | Notes |
|--------|------|-------|
| id | uuid PK | |
| code | varchar(12) UNIQUE | `JSP-` + sequence |
| customer_id | uuid FK users | |
| service_id | uuid FK services | |
| worker_id | uuid FK workers NULL | Set on assign |
| area_id | uuid FK areas | |
| address | text | House, road, landmark |
| location | geography(point) | Customer pin |
| scheduled_for | timestamptz NULL | Null = as soon as possible |
| customer_note | text | |
| status | booking_status | `requested` \| `assigned` \| `on_the_way` \| `in_progress` \| `completed` \| `cancelled` |
| price_type_snapshot, price_min_snapshot, price_max_snapshot | | Copied from the service at booking time |
| final_amount | numeric(10,2) | Entered at completion |
| commission_type_snapshot, commission_value_snapshot | | Copied at completion |
| commission_amount | numeric(10,2) | Calculated |
| payment_status | payment_status | `unpaid` \| `paid` |
| paid_at | timestamptz | |
| cancelled_by | uuid FK users | |
| cancel_reason | text | |
| assigned_at, started_at, completed_at, cancelled_at | timestamptz | |

Indexes: `(status, created_at)`, `(customer_id, created_at DESC)`, `(worker_id, status)`, GiST `(location)`.

**booking_status_history:** `id`, `booking_id`, `from_status`, `to_status`, `changed_by`, `note`, `created_at`.

**booking_photos:** `id`, `booking_id`, `url`, `uploaded_by`.

### 3.5 Reviews and complaints
**reviews:** `id`, `booking_id` UNIQUE, `customer_id`, `worker_id`, `service_id`, `rating` (1–5 CHECK), `comment`, `is_hidden`, `created_at`, `updated_at`.

**complaints:** `id`, `booking_id`, `customer_id`, `type` (`late`/`poor_work`/`overcharge`/`behaviour`/`other`), `description`, `photo_urls text[]`, `status` (`open`/`in_progress`/`resolved`/`rejected`), `resolution_note`, `resolved_by`, `resolved_at`.

### 3.6 Money
**commission_settlements:** `id`, `worker_id`, `amount` (positive = paid to admin, negative = reversal), `method` (`cash`/`bkash`/`nagad`/`bank`/`adjustment`), `reference`, `note`, `recorded_by`, `created_at`. Rows are never updated or deleted.

**View `worker_balances`:**
```
due = SUM(bookings.commission_amount WHERE status='completed' AND payment_status='paid')
    - SUM(commission_settlements.amount)
```

### 3.7 Home rent
**rent_listings**
| Column | Type | Notes |
|--------|------|-------|
| id | uuid PK | |
| owner_id | uuid FK users | |
| title | varchar(150) | |
| property_type | property_type | `flat` \| `house` \| `room` \| `sublet` \| `shop` \| `office` |
| tenant_type | tenant_type | `family` \| `bachelor` \| `any` |
| bedrooms, bathrooms | smallint | |
| size_sqft | int NULL | |
| rent_amount | numeric(10,2) | per month |
| advance_amount | numeric(10,2) | |
| available_from | date | |
| area_id, address, location | | |
| description | text | |
| contact_phone | varchar(14) | Defaults to the owner's phone |
| status | listing_status | `pending` \| `approved` \| `rejected` \| `rented` \| `archived` |
| rejection_reason | text | |
| reviewed_by, reviewed_at | | |
| view_count | int | |

**rent_listing_photos:** `id`, `listing_id`, `url`, `sort_order`.

**rent_enquiries:** `id`, `listing_id`, `customer_id`, `message`, `created_at`. UNIQUE `(listing_id, customer_id)`.

### 3.8 System
**notifications:** `id`, `user_id`, `type`, `title`, `body`, `data jsonb`, `read_at`, `created_at`.

**audit_log:** `id BIGSERIAL`, `actor_id`, `action` (e.g. `booking.amount_changed`), `entity`, `entity_id`, `before jsonb`, `after jsonb`, `created_at`.

## 4. Key queries

**Suggest workers for a booking** (UC-04):
```sql
SELECT w.user_id, u.name, w.avg_rating,
       ST_Distance(wl.location, b.location) AS distance_m,
       (SELECT count(*) FROM bookings x
         WHERE x.worker_id = w.user_id
           AND x.status IN ('assigned','on_the_way','in_progress')) AS open_jobs
FROM bookings b
JOIN worker_skills ws ON ws.service_id = b.service_id
JOIN workers w        ON w.user_id = ws.worker_id AND w.is_active AND w.is_available
JOIN users u          ON u.id = w.user_id AND u.status = 'active'
LEFT JOIN worker_locations wl ON wl.worker_id = w.user_id
WHERE b.id = $1
ORDER BY distance_m NULLS LAST, w.avg_rating DESC
LIMIT 20;
```

**Rent listings near me:**
```sql
SELECT * FROM rent_listings
WHERE status = 'approved'
  AND ST_DWithin(location, ST_MakePoint($lng,$lat)::geography, $radius_m)
ORDER BY created_at DESC LIMIT 20 OFFSET $off;
```

## 5. Data retention
| Data | Retention |
|------|-----------|
| otp_codes | Delete after 24 h |
| location_pings | Delete 30 days after the booking ends |
| notifications | Delete after 180 days |
| audit_log, bookings, settlements, message_orders, order_messages | Keep permanently |

## 6. Message Orders & Live Chat (`0003_message_orders_and_chat.sql`)

| Table | Purpose | Key columns |
|-------|---------|-------------|
| `message_orders` | Unified inbox for free-text order messages sent from the Android app (`source = 'app'`) or incoming Meta Messenger webhook events from the Facebook Page (`source = 'facebook_page'`) | `id`, `code` (`MSG-XXXXXX`), `source`, `customer_id`, `external_sender_id` (FB PSID), `sender_name`, `sender_phone`, `category`, `message_text`, `status` (`new\|reviewing\|converted\|closed`), `admin_reply`, `raw_payload` (JSONB), `created_at`, `updated_at` |
| `order_messages` | Live two-way conversation messages between customers, delivery riders, assigned workers, and admins | `id`, `thread_type` (`booking\|food_delivery\|service_work\|message_order`), `thread_id`, `sender_id`, `sender_role` (`customer\|worker\|rider\|admin\|system`), `sender_name`, `body`, `created_at` |

## 7. Management Facebook Page Posts (`0005_facebook_posts.sql`)

| Table | Purpose | Key columns |
|-------|---------|-------------|
| `facebook_posts` | Drafts and published Facebook Page posts created from Post Suggestions (`todays_order`, `custom`, `special_occasion`, `notice`, `new_deal`, `current_deal`, `promo`, `page_activity`) | `id`, `category`, `occasion_type` (`new_joining\|group_response\|customer_response\|other`), `title`, `caption_bn`, `caption_en`, `hashtags`, `image_url`, `status` (`draft\|scheduled\|published\|failed`), `fb_post_id`, `published_at`, `created_by`, `created_at`, `updated_at` |

## 8. Unified inbox & AI agent (`0004_ai_inbox.sql`)

| Table | Purpose | Key columns |
|-------|---------|-------------|
| `contacts` | One person across channels | `user_id` (app account, unique), `fb_psid` (Messenger id, unique), `fb_user_id` (comment author id, unique), `name`, `phone`, `salutation` (`sir`\|`madam`), `ai_enabled`, `is_tester` (owner's test chat), `notes` |
| `conversations` | One per contact | `status` (`open`\|`done`\|`snoozed`), `snoozed_until`, `handler` (`ai`\|`human`), `human_until` (AI returns then; NULL = until handed back), `needs_human`, `handoff_reason`, `assigned_to`, `last_channel` (`app`\|`messenger`\|`fb_comment`), `last_message_at`, `last_preview`, `unread`, `comment_followup_at` / `comment_followup_id` |
| `conv_messages` | Every message and internal line | `direction` (`in`\|`out`\|`internal`), `author` (`customer`\|`ai`\|`staff`\|`system`), `channel` (`app`\|`messenger`\|`fb_comment`\|`internal`), `kind` (`text`\|`cards`\|`choices`\|`bill`\|`comment_reply`\|`event`\|`note`), `body`, `attachments` (`[{type:"image",url}]`), `meta` (cards, options, booking code, comment/post ids, button payload), `external_id` (Messenger mid / `comment:<id>`, unique → duplicate webhooks ignored), `error` (delivery error) |
| `ai_settings` | Single row | `enabled`, `practice_mode` (default true), `instructions`, `human_timeout_minutes` (30), `comment_followup_minutes` (120) |
| `knowledge_entries` | Knowledge book (a table, exported/imported as CSV, exported as JSONL for AI training) | `category` (default `General`), `question`, `answer`, `language` (`bn`\|`en`\|`both`), `tags` (text[]), `active`, `source` (`manual`\|`unanswered`\|`import`), `created_by` |
| `unanswered_questions` | What the agent could not answer | `question`, `normalized` (unique), `times`, `last_conversation_id`, `resolved` |
| `support_tickets` | Hand-off tickets | `code` (`TKT-1001`…), `conversation_id`, `contact_id`, `booking_id`, `category` (`complaint`\|`refund`\|`return`\|`exchange`\|`angry`\|`spam`\|`order_change`\|`other`), `summary`, `status` (`open`\|`in_progress`\|`resolved`), `assigned_to`, `created_by_ai` |
| `ai_runs` | Every agent run (billing) | `purpose` (`reply`\|`assist`), `model`, `status` (`ok`\|`error`\|`refusal`\|`handoff`), `api_calls`, `input_tokens`, `output_tokens`, `cache_read_tokens`, `cache_write_tokens`, `cost_usd`, `tools_used[]`, `error`, `duration_ms` |

Joining people: an app user gets a contact on first chat; a Messenger sender by PSID; a commenter by their comment id. When the agent's private reply to a comment returns the commenter's PSID, the comment contact is **merged** into the Messenger contact (messages and tickets move). Bookings made by the agent for a Messenger/comment customer create (or reuse) a `customer` user by phone and link it to the contact.