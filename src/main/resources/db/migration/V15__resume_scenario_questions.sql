ALTER TABLE interview_sessions ADD COLUMN resume_context LONGTEXT NULL;
ALTER TABLE interview_turns ADD COLUMN scenario_question_json LONGTEXT NULL;
