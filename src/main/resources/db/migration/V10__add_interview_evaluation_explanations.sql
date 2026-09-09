ALTER TABLE interview_turns
    ADD COLUMN score_reason LONGTEXT NULL AFTER suggestions_json,
    ADD COLUMN shortcomings_json LONGTEXT NULL AFTER score_reason,
    ADD COLUMN recommended_answer LONGTEXT NULL AFTER shortcomings_json;
