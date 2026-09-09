CREATE TABLE interview_sessions (
    id VARCHAR(36) NOT NULL,
    target_role VARCHAR(120) NOT NULL,
    direction VARCHAR(120) NOT NULL,
    difficulty VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    current_question_id VARCHAR(120) NULL,
    current_question_title VARCHAR(500) NULL,
    current_turn_no INT NOT NULL,
    total_questions INT NOT NULL,
    started_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6) NULL,
    total_score DECIMAL(5,2) NULL,
    PRIMARY KEY (id),
    INDEX idx_interview_sessions_status_updated (status, updated_at)
);

CREATE TABLE interview_turns (
    id VARCHAR(36) NOT NULL,
    session_id VARCHAR(36) NOT NULL,
    sequence_no INT NOT NULL,
    knowledge_id VARCHAR(120) NOT NULL,
    question_title VARCHAR(500) NOT NULL,
    question_text LONGTEXT NOT NULL,
    category VARCHAR(120) NOT NULL,
    difficulty VARCHAR(32) NOT NULL,
    follow_up BOOLEAN NOT NULL DEFAULT FALSE,
    user_answer LONGTEXT NULL,
    status VARCHAR(32) NOT NULL,
    total_score INT NULL,
    correctness_score INT NULL,
    completeness_score INT NULL,
    principle_depth_score INT NULL,
    expression_score INT NULL,
    covered_knowledge_json LONGTEXT NULL,
    missing_knowledge_json LONGTEXT NULL,
    misconceptions_json LONGTEXT NULL,
    suggestions_json LONGTEXT NULL,
    needs_follow_up BOOLEAN NULL,
    follow_up_question LONGTEXT NULL,
    reference_ids_json LONGTEXT NULL,
    asked_at DATETIME(6) NOT NULL,
    answered_at DATETIME(6) NULL,
    evaluated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_interview_turn_session_sequence (session_id, sequence_no),
    INDEX idx_interview_turns_session_sequence (session_id, sequence_no),
    CONSTRAINT fk_interview_turns_session
        FOREIGN KEY (session_id) REFERENCES interview_sessions (id)
        ON DELETE CASCADE
);

CREATE TABLE interview_knowledge_mastery (
    id BIGINT NOT NULL AUTO_INCREMENT,
    knowledge_id VARCHAR(120) NOT NULL,
    knowledge_point VARCHAR(200) NOT NULL,
    attempt_count INT NOT NULL,
    average_score DECIMAL(5,2) NOT NULL,
    last_answered_at DATETIME(6) NOT NULL,
    error_types_json LONGTEXT NULL,
    mastery_level VARCHAR(32) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_interview_mastery_knowledge_point (knowledge_id, knowledge_point),
    INDEX idx_interview_mastery_level_score (mastery_level, average_score)
);

CREATE TABLE interview_reports (
    id VARCHAR(36) NOT NULL,
    session_id VARCHAR(36) NOT NULL,
    total_score DECIMAL(5,2) NOT NULL,
    domain_scores_json LONGTEXT NOT NULL,
    weak_knowledge_points_json LONGTEXT NOT NULL,
    common_errors_json LONGTEXT NOT NULL,
    review_order_json LONGTEXT NOT NULL,
    next_training_advice LONGTEXT NOT NULL,
    turns_json LONGTEXT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_interview_reports_session (session_id),
    CONSTRAINT fk_interview_reports_session
        FOREIGN KEY (session_id) REFERENCES interview_sessions (id)
        ON DELETE CASCADE
);
