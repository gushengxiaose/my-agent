package com.cyong.myagent.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentRunMetricsReportWriterTest {

    @TempDir
    Path tempDirectory;

    @Test
    void shouldWriteReadableRuntimeMetricsMarkdownAtomically() throws Exception {
        Path reportPath = tempDirectory.resolve("AI_EVALUATION_RUNTIME.md");
        AgentRunMetricsReportWriter writer = new AgentRunMetricsReportWriter(
                reportPath,
                Clock.fixed(Instant.parse("2026-08-22T04:00:00Z"), ZoneOffset.UTC)
        );

        writer.write(new AgentRunMetrics(
                10, 9, 1, 0.9,
                8, 6, 5, 0.8333,
                2, 0.25,
                6, 5, 0.8333,
                4, 3, 0.75,
                420
        ));

        String report = Files.readString(reportPath);
        assertTrue(report.contains("# AI Evaluation Runtime Snapshot"));
        assertTrue(report.contains("2026-08-22T04:00:00Z"));
        assertTrue(report.contains("Java 面试题库有依据率"));
        assertTrue(report.contains("0.8333"));
        assertTrue(Files.notExists(reportPath.resolveSibling("AI_EVALUATION_RUNTIME.md.tmp")));
    }
}
