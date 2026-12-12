-- Unified inbox + AI agent (docs/01-SRS.md UC-20..UC-25).
-- One conversation per contact across channels (app chat, Messenger, Page comments),
-- so the agent and the team always see the whole history.

CREATE TABLE contacts (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID UNIQUE REFERENCES users(id) ON DELETE SET NULL,
    fb_psid     TEXT UNIQUE,              -- Messenger page-scoped id
    fb_user_id  TEXT UNIQUE,              -- id seen on Page comments (different from the PSID)
    name        TEXT NOT NULL DEFAULT '',
    phone       VARCHAR(14),
    salutation  TEXT CHECK (salutation IN ('sir', 'madam')),
    ai_enabled  BOOLEAN NOT NULL DEFAULT true,
    is_tester   BOOLEAN NOT NULL DEFAULT false,
    notes       TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE conversations (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    contact_id             UUID NOT NULL UNIQUE REFERENCES contacts(id) ON DELETE CASCADE,
    status                 TEXT NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'done', 'snoozed')),
    snoozed_until          TIMESTAMPTZ,
    handler                TEXT NOT NULL DEFAULT 'ai' CHECK (handler IN ('ai', 'human')),
    human_until            TIMESTAMPTZ,      -- staff took over; AI returns after this (NULL = until staff hands back)
    needs_human            BOOLEAN NOT NULL DEFAULT false,
    handoff_reason         TEXT,
    assigned_to            UUID REFERENCES users(id) ON DELETE SET NULL,
    last_channel           TEXT NOT NULL DEFAULT 'app' CHECK (last_channel IN ('app', 'messenger', 'fb_comment')),
    last_message_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_inbound_at        TIMESTAMPTZ,
    last_preview           TEXT NOT NULL DEFAULT '',
    unread                 INT NOT NULL DEFAULT 0,
    comment_followup_at    TIMESTAMPTZ,      -- remind on the comment if they don't answer in the inbox
    comment_followup_id    TEXT,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_conversations_inbox ON conversations (status, last_message_at DESC);
CREATE INDEX idx_conversations_needs_human ON conversations (needs_human) WHERE needs_human;
CREATE INDEX idx_conversations_assigned ON conversations (assigned_to);

CREATE TABLE conv_messages (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id  UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    direction        TEXT NOT NULL CHECK (direction IN ('in', 'out', 'internal')),
    author           TEXT NOT NULL CHECK (author IN ('customer', 'ai', 'staff', 'system')),
    author_user_id   UUID REFERENCES users(id) ON DELETE SET NULL,
    channel          TEXT NOT NULL CHECK (channel IN ('app', 'messenger', 'fb_comment', 'internal')),
    kind             TEXT NOT NULL DEFAULT 'text' CHECK (kind IN ('text', 'cards', 'choices', 'bill', 'comment_reply', 'event', 'note')),
    body             TEXT NOT NULL DEFAULT '',
    attachments      JSONB NOT NULL DEFAULT '[]',   -- [{type:"image", url}]
    meta             JSONB NOT NULL DEFAULT '{}',   -- cards, choices, bill, post/comment ids
    external_id      TEXT UNIQUE,                   -- Messenger mid / comment id (dedupe)
    error            TEXT,                          -- delivery error, if any
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_conv_messages_conv ON conv_messages (conversation_id, created_at);

-- Single-row settings for the agent (editable by admins).
CREATE TABLE ai_settings (
    id                        BOOLEAN PRIMARY KEY DEFAULT true CHECK (id),
    enabled                   BOOLEAN NOT NULL DEFAULT true,
    practice_mode             BOOLEAN NOT NULL DEFAULT true,  -- only answer test contacts
    instructions              TEXT NOT NULL DEFAULT '',       -- the business's own rules, in plain language
    human_timeout_minutes     INT NOT NULL DEFAULT 30 CHECK (human_timeout_minutes BETWEEN 1 AND 1440),
    comment_followup_minutes  INT NOT NULL DEFAULT 120 CHECK (comment_followup_minutes BETWEEN 0 AND 4320),
    updated_by                UUID REFERENCES users(id) ON DELETE SET NULL,
    updated_at                TIMESTAMPTZ NOT NULL DEFAULT now()
);
INSERT INTO ai_settings DEFAULT VALUES;

CREATE TABLE knowledge_entries (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question    TEXT NOT NULL,
    answer      TEXT NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT true,
    created_by  UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE unanswered_questions (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question              TEXT NOT NULL,
    normalized            TEXT NOT NULL UNIQUE,
    times                 INT NOT NULL DEFAULT 1,
    last_conversation_id  UUID REFERENCES conversations(id) ON DELETE SET NULL,
    resolved              BOOLEAN NOT NULL DEFAULT false,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_seen_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE SEQUENCE ticket_code_seq START 1001;
CREATE TABLE support_tickets (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code             TEXT NOT NULL UNIQUE DEFAULT ('TKT-' || nextval('ticket_code_seq')),
    conversation_id  UUID REFERENCES conversations(id) ON DELETE SET NULL,
    contact_id       UUID REFERENCES contacts(id) ON DELETE SET NULL,
    booking_id       UUID REFERENCES bookings(id) ON DELETE SET NULL,
    category         TEXT NOT NULL CHECK (category IN ('complaint', 'refund', 'return', 'exchange', 'angry', 'spam', 'order_change', 'other')),
    summary          TEXT NOT NULL,
    status           TEXT NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'in_progress', 'resolved')),
    assigned_to      UUID REFERENCES users(id) ON DELETE SET NULL,
    created_by_ai    BOOLEAN NOT NULL DEFAULT false,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    resolved_at      TIMESTAMPTZ
);
CREATE INDEX idx_tickets_status ON support_tickets (status, created_at DESC);

-- Every agent run, with its exact token use and cost (billing transparency).
CREATE TABLE ai_runs (
    id                  BIGSERIAL PRIMARY KEY,
    conversation_id     UUID REFERENCES conversations(id) ON DELETE SET NULL,
    purpose             TEXT NOT NULL DEFAULT 'reply' CHECK (purpose IN ('reply', 'assist')),
    model               TEXT NOT NULL,
    status              TEXT NOT NULL CHECK (status IN ('ok', 'error', 'refusal', 'handoff')),
    api_calls           INT NOT NULL DEFAULT 0,
    input_tokens        INT NOT NULL DEFAULT 0,
    output_tokens       INT NOT NULL DEFAULT 0,
    cache_read_tokens   INT NOT NULL DEFAULT 0,
    cache_write_tokens  INT NOT NULL DEFAULT 0,
    cost_usd            NUMERIC(12,6) NOT NULL DEFAULT 0,
    tools_used          TEXT[] NOT NULL DEFAULT '{}',
    error               TEXT,
    duration_ms         INT NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ai_runs_created ON ai_runs (created_at DESC);

CREATE TRIGGER trg_contacts_upd      BEFORE UPDATE ON contacts          FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_conversations_upd BEFORE UPDATE ON conversations     FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_knowledge_upd     BEFORE UPDATE ON knowledge_entries FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_tickets_upd       BEFORE UPDATE ON support_tickets   FOR EACH ROW EXECUTE FUNCTION set_updated_at();
