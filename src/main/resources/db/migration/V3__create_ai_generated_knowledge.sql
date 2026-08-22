ALTER TABLE chat_messages
    ADD COLUMN ai_generated BOOLEAN NOT NULL DEFAULT FALSE AFTER references_json;

CREATE TABLE IF NOT EXISTS ai_generated_knowledge (
    id VARCHAR(120) NOT NULL,
    title VARCHAR(500) NOT NULL,
    category VARCHAR(120) NOT NULL,
    difficulty VARCHAR(32) NOT NULL,
    source_file VARCHAR(200) NOT NULL,
    tags_csv VARCHAR(500) NOT NULL,
    keywords_csv VARCHAR(1000) NOT NULL,
    short_answer LONGTEXT NOT NULL,
    detailed_answer LONGTEXT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_ai_generated_knowledge_created_at (created_at)
);
