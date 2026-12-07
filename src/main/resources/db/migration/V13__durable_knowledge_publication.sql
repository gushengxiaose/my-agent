ALTER TABLE ai_generated_knowledge ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE ai_generated_knowledge ADD COLUMN publication_state VARCHAR(24) NOT NULL DEFAULT 'NOT_APPROVED';
ALTER TABLE ai_generated_knowledge ADD COLUMN publication_error VARCHAR(64) NULL;
UPDATE ai_generated_knowledge SET publication_state = 'RETRY_PENDING' WHERE status = 'APPROVED';
CREATE INDEX idx_knowledge_publication ON ai_generated_knowledge(status, publication_state, created_at);
