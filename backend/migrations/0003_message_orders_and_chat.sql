-- Message-based order box (from Android App & Facebook Page Messenger webhook)
-- and live conversation messages between customers, riders, workers, and admins.

CREATE TABLE message_orders (
  id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  code                TEXT NOT NULL UNIQUE,
  source              TEXT NOT NULL CHECK (source IN ('app', 'facebook_page', 'whatsapp')),
  customer_id         UUID REFERENCES users(id) ON DELETE SET NULL,
  external_sender_id  TEXT,
  sender_name         TEXT NOT NULL DEFAULT '',
  sender_phone        TEXT NOT NULL DEFAULT '',
  category            TEXT NOT NULL DEFAULT 'general',
  message_text        TEXT NOT NULL,
  status              TEXT NOT NULL DEFAULT 'new' CHECK (status IN ('new', 'reviewing', 'converted', 'closed')),
  admin_reply         TEXT,
  raw_payload         JSONB,
  created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_message_orders_source_status ON message_orders (source, status, created_at DESC);
CREATE INDEX idx_message_orders_customer ON message_orders (customer_id, created_at DESC);

CREATE TABLE order_messages (
  id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  thread_type  TEXT NOT NULL CHECK (thread_type IN ('booking', 'food_delivery', 'service_work', 'message_order')),
  thread_id    TEXT NOT NULL,
  sender_id    UUID REFERENCES users(id) ON DELETE SET NULL,
  sender_role  TEXT NOT NULL CHECK (sender_role IN ('customer', 'worker', 'rider', 'admin', 'system')),
  sender_name  TEXT NOT NULL DEFAULT '',
  body         TEXT NOT NULL,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_order_messages_thread ON order_messages (thread_type, thread_id, created_at ASC);
