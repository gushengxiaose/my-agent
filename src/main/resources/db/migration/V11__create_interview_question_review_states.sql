CREATE TABLE interview_question_review_states (
    question_id VARCHAR(120) NOT NULL,
    repetitions INT NOT NULL DEFAULT 0,
    interval_days INT NOT NULL DEFAULT 0,
    ease_factor DECIMAL(4,2) NOT NULL DEFAULT 2.50,
    next_review_at DATETIME(6) NOT NULL,
    last_reviewed_at DATETIME(6) NOT NULL,
    last_quality INT NULL,
    lapse_count INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (question_id),
    INDEX idx_question_review_due (next_review_at),
    INDEX idx_question_review_due_lapses (next_review_at, lapse_count)
);

-- Historical averages cannot reconstruct SM-2 repetitions. Seed one conservative
-- review per stable question ID; keep the old mastery data untouched.
INSERT INTO interview_question_review_states
    (question_id, repetitions, interval_days, ease_factor, next_review_at, last_reviewed_at,
     last_quality, lapse_count, version)
SELECT knowledge_id, 0, 1, 2.50, TIMESTAMPADD(DAY, 1, MAX(last_answered_at)),
       MAX(last_answered_at), NULL, 0, 0
FROM interview_knowledge_mastery
GROUP BY knowledge_id;

ALTER TABLE interview_sessions
    ADD COLUMN review_question_ids_json LONGTEXT NULL;
ALTER TABLE interview_sessions
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
