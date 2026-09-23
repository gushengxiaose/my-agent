package com.cyong.myagent.infrastructure.persistence;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.sql.DriverManager;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InterviewReviewMigrationTest {
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void migratesV11AndSeedsOneConservativeReviewPerQuestion(boolean withHistory) throws Exception {
        String url = "jdbc:h2:mem:migration-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (var connection = DriverManager.getConnection(url, "sa", ""); var statement = connection.createStatement()) {
            // The relevant pre-V11 columns; no production database is touched.
            statement.execute("CREATE TABLE interview_sessions (id VARCHAR(36) PRIMARY KEY)");
            statement.execute("CREATE TABLE interview_knowledge_mastery (knowledge_id VARCHAR(120), "
                    + "knowledge_point VARCHAR(200), average_score DECIMAL(5,2), last_answered_at DATETIME(6))");
            if (withHistory) {
                statement.execute("INSERT INTO interview_knowledge_mastery VALUES "
                        + "('q1','数组',80,'2026-09-15 03:00:00'), ('q1','链表',80,'2026-09-16 03:00:00')");
            }
            Flyway.configure().dataSource(url, "sa", "").locations("classpath:db/migration")
                    .baselineOnMigrate(true).baselineVersion("10").target("11").load().migrate();
            try (var rows = statement.executeQuery("SELECT * FROM interview_question_review_states")) {
                assertEquals(withHistory, rows.next());
                if (withHistory) {
                    assertEquals("q1", rows.getString("question_id"));
                    assertEquals(0, rows.getInt("repetitions"));
                    assertEquals(1, rows.getInt("interval_days"));
                    assertNull(rows.getObject("last_quality"));
                    assertEquals("2026-09-17T03:00", rows.getTimestamp("next_review_at").toLocalDateTime().toString());
                    assertFalse(rows.next(), "multiple knowledge points must not create duplicate review cards");
                }
            }
            try (var rows = statement.executeQuery("SELECT COUNT(*) FROM interview_knowledge_mastery")) {
                rows.next();
                assertEquals(withHistory ? 2 : 0, rows.getInt(1));
            }
            statement.execute("INSERT INTO interview_sessions(id) VALUES ('session')");
            try (var rows = statement.executeQuery("SELECT review_question_ids_json, version FROM interview_sessions")) {
                rows.next();
                assertNull(rows.getString(1));
                assertEquals(0, rows.getLong(2));
            }
        }
    }
}
