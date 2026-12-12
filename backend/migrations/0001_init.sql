-- Janata Service Point: initial schema
-- PostgreSQL 16 + PostGIS 3. Run with: sqlx migrate run

CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ---------- Enums ----------
CREATE TYPE user_role        AS ENUM ('customer','worker','admin');
CREATE TYPE user_status      AS ENUM ('active','blocked');
CREATE TYPE lang             AS ENUM ('bn','en');
CREATE TYPE commission_type  AS ENUM ('percent','flat');
CREATE TYPE price_type       AS ENUM ('fixed','range','inspection');
CREATE TYPE booking_status   AS ENUM ('requested','assigned','on_the_way','in_progress','completed','cancelled');
CREATE TYPE payment_status   AS ENUM ('unpaid','paid');
CREATE TYPE complaint_type   AS ENUM ('late','poor_work','overcharge','behaviour','other');
CREATE TYPE complaint_status AS ENUM ('open','in_progress','resolved','rejected');
CREATE TYPE settlement_method AS ENUM ('cash','bkash','nagad','bank','adjustment');
CREATE TYPE property_type    AS ENUM ('flat','house','room','sublet','shop','office');
CREATE TYPE tenant_type      AS ENUM ('family','bachelor','any');
CREATE TYPE listing_status   AS ENUM ('pending','approved','rejected','rented','archived');
CREATE TYPE device_platform  AS ENUM ('android','web');

CREATE OR REPLACE FUNCTION set_updated_at() RETURNS trigger AS $$
BEGIN NEW.updated_at = now(); RETURN NEW; END; $$ LANGUAGE plpgsql;

-- ---------- Identity ----------
CREATE TABLE users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    phone         VARCHAR(14) NOT NULL UNIQUE CHECK (phone ~ '^\+8801[3-9][0-9]{8}$'),
    name          VARCHAR(100),
    role          user_role   NOT NULL DEFAULT 'customer',
    language      lang        NOT NULL DEFAULT 'bn',
    photo_url     TEXT,
    status        user_status NOT NULL DEFAULT 'active',
    last_login_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE otp_codes (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    phone       VARCHAR(14) NOT NULL,
    code_hash   TEXT NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    attempts    SMALLINT NOT NULL DEFAULT 0,
    consumed_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_otp_phone ON otp_codes (phone, created_at DESC);

CREATE TABLE refresh_tokens (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash  TEXT NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ,
    user_agent  TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE device_tokens (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    fcm_token  TEXT NOT NULL UNIQUE,
    platform   device_platform NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ---------- Catalog ----------
CREATE TABLE areas (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name_bn    VARCHAR(100) NOT NULL,
    name_en    VARCHAR(100) NOT NULL,
    boundary   GEOGRAPHY(POLYGON, 4326),
    is_active  BOOLEAN NOT NULL DEFAULT true,
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE service_categories (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug             VARCHAR(50) NOT NULL UNIQUE,
    name_bn          VARCHAR(100) NOT NULL,
    name_en          VARCHAR(100) NOT NULL,
    icon_url         TEXT,
    commission_type  commission_type NOT NULL DEFAULT 'percent',
    commission_value NUMERIC(10,2)   NOT NULL DEFAULT 10 CHECK (commission_value >= 0),
    is_active        BOOLEAN NOT NULL DEFAULT true,
    sort_order       INT NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE services (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id    UUID NOT NULL REFERENCES service_categories(id),
    name_bn        VARCHAR(150) NOT NULL,
    name_en        VARCHAR(150) NOT NULL,
    description_bn TEXT,
    description_en TEXT,
    included_bn    TEXT[] NOT NULL DEFAULT '{}',
    included_en    TEXT[] NOT NULL DEFAULT '{}',
    price_type     price_type NOT NULL,
    price_min      NUMERIC(10,2) NOT NULL CHECK (price_min >= 0),
    price_max      NUMERIC(10,2),
    price_unit_bn  VARCHAR(30),
    price_unit_en  VARCHAR(30),
    image_url      TEXT,
    avg_rating     NUMERIC(3,2) NOT NULL DEFAULT 0,
    rating_count   INT NOT NULL DEFAULT 0,
    is_active      BOOLEAN NOT NULL DEFAULT true,
    sort_order     INT NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (price_type <> 'range' OR (price_max IS NOT NULL AND price_max >= price_min))
);
CREATE INDEX idx_services_category ON services (category_id) WHERE is_active;

-- ---------- Workers ----------
CREATE TABLE workers (
    user_id        UUID PRIMARY KEY REFERENCES users(id) ON DELETE RESTRICT,
    nid_number     VARCHAR(20) UNIQUE,
    nid_photo_url  TEXT,
    address        TEXT,
    home_area_id   UUID REFERENCES areas(id),
    is_available   BOOLEAN NOT NULL DEFAULT true,
    is_active      BOOLEAN NOT NULL DEFAULT true,
    avg_rating     NUMERIC(3,2) NOT NULL DEFAULT 0,
    rating_count   INT NOT NULL DEFAULT 0,
    completed_jobs INT NOT NULL DEFAULT 0,
    notes          TEXT,
    joined_at      DATE NOT NULL DEFAULT CURRENT_DATE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE worker_skills (
    worker_id  UUID NOT NULL REFERENCES workers(user_id) ON DELETE CASCADE,
    service_id UUID NOT NULL REFERENCES services(id) ON DELETE CASCADE,
    PRIMARY KEY (worker_id, service_id)
);
CREATE INDEX idx_worker_skills_service ON worker_skills (service_id);

CREATE TABLE worker_locations (
    worker_id  UUID PRIMARY KEY REFERENCES workers(user_id) ON DELETE CASCADE,
    location   GEOGRAPHY(POINT, 4326) NOT NULL,
    accuracy_m REAL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_worker_locations_geo ON worker_locations USING GIST (location);

-- ---------- Bookings ----------
CREATE SEQUENCE booking_code_seq START 10001;

CREATE TABLE bookings (
    id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code                      VARCHAR(12) NOT NULL UNIQUE DEFAULT ('JSP-' || nextval('booking_code_seq')),
    customer_id               UUID NOT NULL REFERENCES users(id),
    service_id                UUID NOT NULL REFERENCES services(id),
    worker_id                 UUID REFERENCES workers(user_id),
    area_id                   UUID NOT NULL REFERENCES areas(id),
    address                   TEXT NOT NULL,
    location                  GEOGRAPHY(POINT, 4326) NOT NULL,
    scheduled_for             TIMESTAMPTZ,
    customer_note             TEXT,
    status                    booking_status NOT NULL DEFAULT 'requested',
    price_type_snapshot       price_type NOT NULL,
    price_min_snapshot        NUMERIC(10,2) NOT NULL,
    price_max_snapshot        NUMERIC(10,2),
    final_amount              NUMERIC(10,2) CHECK (final_amount >= 0),
    commission_type_snapshot  commission_type,
    commission_value_snapshot NUMERIC(10,2),
    commission_amount         NUMERIC(10,2) NOT NULL DEFAULT 0,
    payment_status            payment_status NOT NULL DEFAULT 'unpaid',
    paid_at                   TIMESTAMPTZ,
    cancelled_by              UUID REFERENCES users(id),
    cancel_reason             TEXT,
    assigned_at               TIMESTAMPTZ,
    started_at                TIMESTAMPTZ,
    completed_at              TIMESTAMPTZ,
    cancelled_at              TIMESTAMPTZ,
    created_at                TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at                TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (status IN ('requested','cancelled') OR worker_id IS NOT NULL),
    CHECK (status <> 'completed' OR final_amount IS NOT NULL)
);
CREATE INDEX idx_bookings_status   ON bookings (status, created_at DESC);
CREATE INDEX idx_bookings_customer ON bookings (customer_id, created_at DESC);
CREATE INDEX idx_bookings_worker   ON bookings (worker_id, status);
CREATE INDEX idx_bookings_geo      ON bookings USING GIST (location);

CREATE TABLE booking_status_history (
    id          BIGSERIAL PRIMARY KEY,
    booking_id  UUID NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    from_status booking_status,
    to_status   booking_status NOT NULL,
    changed_by  UUID REFERENCES users(id),
    note        TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_bsh_booking ON booking_status_history (booking_id, created_at);

CREATE TABLE booking_photos (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id  UUID NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    url         TEXT NOT NULL,
    uploaded_by UUID NOT NULL REFERENCES users(id),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE location_pings (
    id          BIGSERIAL PRIMARY KEY,
    booking_id  UUID NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    worker_id   UUID NOT NULL REFERENCES workers(user_id),
    location    GEOGRAPHY(POINT, 4326) NOT NULL,
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_pings_booking ON location_pings (booking_id, recorded_at DESC);

-- ---------- Reviews & complaints ----------
CREATE TABLE reviews (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id  UUID NOT NULL UNIQUE REFERENCES bookings(id),
    customer_id UUID NOT NULL REFERENCES users(id),
    worker_id   UUID NOT NULL REFERENCES workers(user_id),
    service_id  UUID NOT NULL REFERENCES services(id),
    rating      SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment     TEXT,
    is_hidden   BOOLEAN NOT NULL DEFAULT false,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_reviews_worker ON reviews (worker_id) WHERE NOT is_hidden;

CREATE TABLE complaints (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id      UUID NOT NULL REFERENCES bookings(id),
    customer_id     UUID NOT NULL REFERENCES users(id),
    type            complaint_type NOT NULL,
    description     TEXT NOT NULL,
    photo_urls      TEXT[] NOT NULL DEFAULT '{}',
    status          complaint_status NOT NULL DEFAULT 'open',
    resolution_note TEXT,
    resolved_by     UUID REFERENCES users(id),
    resolved_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_complaints_status ON complaints (status, created_at DESC);

-- ---------- Money ----------
CREATE TABLE commission_settlements (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    worker_id   UUID NOT NULL REFERENCES workers(user_id),
    amount      NUMERIC(10,2) NOT NULL CHECK (amount <> 0),
    method      settlement_method NOT NULL,
    reference   VARCHAR(100),
    note        TEXT,
    recorded_by UUID NOT NULL REFERENCES users(id),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_settlements_worker ON commission_settlements (worker_id, created_at DESC);

CREATE VIEW worker_balances AS
SELECT w.user_id AS worker_id,
       COALESCE(e.earned, 0)  AS commission_earned,
       COALESCE(s.settled, 0) AS settled,
       COALESCE(e.earned, 0) - COALESCE(s.settled, 0) AS due
FROM workers w
LEFT JOIN (SELECT worker_id, SUM(commission_amount) AS earned
           FROM bookings WHERE status = 'completed' AND payment_status = 'paid'
           GROUP BY worker_id) e ON e.worker_id = w.user_id
LEFT JOIN (SELECT worker_id, SUM(amount) AS settled
           FROM commission_settlements GROUP BY worker_id) s ON s.worker_id = w.user_id;

-- ---------- Home rent ----------
CREATE TABLE rent_listings (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id         UUID NOT NULL REFERENCES users(id),
    title            VARCHAR(150) NOT NULL,
    property_type    property_type NOT NULL,
    tenant_type      tenant_type NOT NULL DEFAULT 'any',
    bedrooms         SMALLINT NOT NULL DEFAULT 0,
    bathrooms        SMALLINT NOT NULL DEFAULT 0,
    size_sqft        INT,
    rent_amount      NUMERIC(10,2) NOT NULL CHECK (rent_amount > 0),
    advance_amount   NUMERIC(10,2) NOT NULL DEFAULT 0,
    available_from   DATE NOT NULL,
    area_id          UUID NOT NULL REFERENCES areas(id),
    address          TEXT NOT NULL,
    location         GEOGRAPHY(POINT, 4326) NOT NULL,
    description      TEXT,
    contact_phone    VARCHAR(14) NOT NULL,
    status           listing_status NOT NULL DEFAULT 'pending',
    rejection_reason TEXT,
    reviewed_by      UUID REFERENCES users(id),
    reviewed_at      TIMESTAMPTZ,
    view_count       INT NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_listings_status ON rent_listings (status, created_at DESC);
CREATE INDEX idx_listings_owner  ON rent_listings (owner_id);
CREATE INDEX idx_listings_geo    ON rent_listings USING GIST (location);

CREATE TABLE rent_listing_photos (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id UUID NOT NULL REFERENCES rent_listings(id) ON DELETE CASCADE,
    url        TEXT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0
);

CREATE TABLE rent_enquiries (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id  UUID NOT NULL REFERENCES rent_listings(id) ON DELETE CASCADE,
    customer_id UUID NOT NULL REFERENCES users(id),
    message     TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (listing_id, customer_id)
);

-- ---------- System ----------
CREATE TABLE notifications (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type       VARCHAR(50) NOT NULL,
    title      TEXT NOT NULL,
    body       TEXT NOT NULL,
    data       JSONB NOT NULL DEFAULT '{}',
    read_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_user ON notifications (user_id, created_at DESC);

CREATE TABLE audit_log (
    id         BIGSERIAL PRIMARY KEY,
    actor_id   UUID REFERENCES users(id),
    action     VARCHAR(100) NOT NULL,
    entity     VARCHAR(50)  NOT NULL,
    entity_id  TEXT NOT NULL,
    before     JSONB,
    after      JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_entity ON audit_log (entity, entity_id);

-- ---------- updated_at triggers ----------
CREATE TRIGGER trg_users_upd      BEFORE UPDATE ON users              FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_categories_upd BEFORE UPDATE ON service_categories FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_services_upd   BEFORE UPDATE ON services           FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_workers_upd    BEFORE UPDATE ON workers            FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_bookings_upd   BEFORE UPDATE ON bookings           FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_reviews_upd    BEFORE UPDATE ON reviews            FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_complaints_upd BEFORE UPDATE ON complaints         FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_listings_upd   BEFORE UPDATE ON rent_listings      FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ---------- Seed: launch categories ----------
INSERT INTO service_categories (slug, name_bn, name_en, commission_value, sort_order) VALUES
 ('home-repair', 'ঘর মেরামত',              'Home Repair',        10, 1),
 ('cleaning',    'পরিষ্কার ও গৃহস্থালি',      'Cleaning & Domestic', 10, 2),
 ('paperwork',   'সরকারি কাগজপত্র সহায়তা',   'Govt Paperwork Help', 10, 3);
