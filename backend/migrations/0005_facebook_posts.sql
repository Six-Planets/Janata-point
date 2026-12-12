-- Management Facebook Page Post Suggestions & Published Posts

CREATE TABLE facebook_posts (
  id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  category          TEXT NOT NULL CHECK (category IN (
                      'todays_order', 'custom', 'special_occasion', 'notice',
                      'new_deal', 'current_deal', 'promo', 'page_activity'
                    )),
  occasion_type     TEXT,
  title             TEXT NOT NULL DEFAULT '',
  caption_bn        TEXT NOT NULL DEFAULT '',
  caption_en        TEXT NOT NULL DEFAULT '',
  hashtags          TEXT NOT NULL DEFAULT '',
  image_url         TEXT,
  source_context    JSONB,
  status            TEXT NOT NULL DEFAULT 'draft' CHECK (status IN ('draft', 'scheduled', 'published', 'failed')),
  fb_post_id        TEXT,
  scheduled_for     TIMESTAMPTZ,
  published_at      TIMESTAMPTZ,
  created_by        UUID REFERENCES users(id) ON DELETE SET NULL,
  created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_facebook_posts_status_created ON facebook_posts (status, created_at DESC);
CREATE INDEX idx_facebook_posts_category ON facebook_posts (category, created_at DESC);
