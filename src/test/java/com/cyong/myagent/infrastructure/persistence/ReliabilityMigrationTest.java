package com.cyong.myagent.infrastructure.persistence;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ReliabilityMigrationTest {
    @Test void upgradesExistingV11RowsWithoutRewritingScoresAndQueuesApprovedKnowledge() throws Exception {
        String url = "jdbc:h2:mem:reliability-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (var connection = DriverManager.getConnection(url, "sa", ""); var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE interview_turns(id VARCHAR(36), total_score INT)");
            sql.execute("CREATE TABLE interview_knowledge_mastery(id BIGINT)");
            sql.execute("CREATE TABLE interview_sessions(id VARCHAR(36))");
            sql.execute("CREATE TABLE ai_generated_knowledge(id VARCHAR(36), status VARCHAR(32), created_at DATETIME(6))");
            sql.execute("INSERT INTO interview_turns VALUES ('old',85)");
            sql.execute("INSERT INTO ai_generated_knowledge VALUES ('approved','APPROVED',CURRENT_TIMESTAMP), ('pending','PENDING_REVIEW',CURRENT_TIMESTAMP)");
            Flyway.configure().dataSource(url, "sa", "").locations("classpath:db/migration")
                    .baselineOnMigrate(true).baselineVersion("11").target("14").load().migrate();
            try (var row = sql.executeQuery("SELECT total_score,evaluation_source,fallback_reason FROM interview_turns")) {
                assertTrue(row.next()); assertEquals(85, row.getInt(1)); assertNull(row.getString(2)); assertNull(row.getString(3));
            }
            try (var rows = sql.executeQuery("SELECT id,publication_state,version FROM ai_generated_knowledge ORDER BY id")) {
                assertTrue(rows.next()); assertEquals("RETRY_PENDING", rows.getString(2)); assertEquals(0, rows.getLong(3));
                assertTrue(rows.next()); assertEquals("NOT_APPROVED", rows.getString(2));
            }
            sql.execute("INSERT INTO interview_sessions(id,evaluation_token) VALUES ('session','lease')");
            sql.execute("INSERT INTO interview_knowledge_mastery(id,version) VALUES (1,0)");
        }
    }
}
