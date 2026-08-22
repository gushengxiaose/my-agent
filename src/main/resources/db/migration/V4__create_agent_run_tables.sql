CREATE TABLE IF NOT EXISTS agent_runs (
    id VARCHAR(36) NOT NULL,
    conversation_id VARCHAR(36) NULL,
    mode VARCHAR(32) NOT NULL,
    user_message LONGTEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    started_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6) NULL,
    duration_ms BIGINT NULL,
    error_code VARCHAR(64) NULL,
    error_message LONGTEXT NULL,
    PRIMARY KEY (id),
    INDEX idx_agent_runs_conversation_started (conversation_id, started_at),
    CONSTRAINT fk_agent_runs_conversation
        FOREIGN KEY (conversation_id) REFERENCES chat_conversations (id)
        ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS agent_run_steps (
    id BIGINT NOT NULL AUTO_INCREMENT,
    run_id VARCHAR(36) NOT NULL,
    sequence_no INT NOT NULL,
    type VARCHAR(32) NOT NULL,
    name VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    started_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6) NULL,
    duration_ms BIGINT NULL,
    output_summary LONGTEXT NULL,
    error_message LONGTEXT NULL,
    PRIMARY KEY (id),
    INDEX idx_agent_run_steps_run_sequence (run_id, sequence_no),
    CONSTRAINT fk_agent_run_steps_run
        FOREIGN KEY (run_id) REFERENCES agent_runs (id)
        ON DELETE CASCADE
);
