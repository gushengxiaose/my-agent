ALTER TABLE ai_generated_knowledge
    ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW' AFTER created_at,
    ADD COLUMN reviewed_by VARCHAR(120) NULL AFTER status,
    ADD COLUMN reviewed_at DATETIME(6) NULL AFTER reviewed_by,
    ADD INDEX idx_ai_generated_knowledge_status (status);
