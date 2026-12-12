-- Knowledge book as a spreadsheet-style table that can be exported/imported as CSV
-- and exported as JSONL for AI training (UC-25).

ALTER TABLE knowledge_entries
    ADD COLUMN category TEXT    NOT NULL DEFAULT 'General',
    ADD COLUMN language TEXT    NOT NULL DEFAULT 'bn' CHECK (language IN ('bn', 'en', 'both')),
    ADD COLUMN tags     TEXT[]  NOT NULL DEFAULT '{}',
    ADD COLUMN source   TEXT    NOT NULL DEFAULT 'manual' CHECK (source IN ('manual', 'unanswered', 'import'));

-- Existing rows: guess the language from the script used in the question.
UPDATE knowledge_entries
SET language = CASE WHEN question ~ '[ঀ-৿]' THEN 'bn' ELSE 'en' END;

CREATE INDEX idx_knowledge_category ON knowledge_entries (category);
