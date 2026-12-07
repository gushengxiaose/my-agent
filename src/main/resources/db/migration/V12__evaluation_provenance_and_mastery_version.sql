ALTER TABLE interview_turns ADD COLUMN evaluation_source VARCHAR(24) NULL;
ALTER TABLE interview_turns ADD COLUMN fallback_reason VARCHAR(64) NULL;
ALTER TABLE interview_knowledge_mastery ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
