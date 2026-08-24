ALTER TABLE chat_messages
    ADD COLUMN run_id VARCHAR(36) NULL,
    ADD INDEX idx_chat_messages_run_id (run_id);
