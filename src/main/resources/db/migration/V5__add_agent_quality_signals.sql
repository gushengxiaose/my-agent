ALTER TABLE agent_runs
    ADD COLUMN grounded_answer BOOLEAN NULL,
    ADD COLUMN ai_generated BOOLEAN NULL,
    ADD COLUMN feedback_score TINYINT NULL,
    ADD COLUMN feedback_at DATETIME(6) NULL;
