package com.cyong.myagent.evaluation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.cyong.myagent.application.AgentRoute;
import com.cyong.myagent.application.AgentRouter;
import com.cyong.myagent.application.RagKnowledgeService;
import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.domain.ConversationMode;
import com.cyong.myagent.domain.InterviewQuestion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class AgentEvaluationTest {

    private static final String CASES_RESOURCE = "/evaluation/agent-evaluation-cases.json";
    private static final double MIN_RAG_POSITIVE_HIT_RATE = 0.80;
    private static final double MAX_RAG_BOUNDARY_FALSE_RECALL_RATE = 0.20;
    private static final double MIN_ROUTE_ACCURACY = 0.95;

    @Autowired
    private RagKnowledgeService ragKnowledgeService;

    @Autowired private org.springframework.ai.vectorstore.VectorStore vectorStore;
    @Autowired private org.springframework.ai.embedding.EmbeddingModel embeddingModel;
    @Autowired
    private AgentRouter agentRouter;

    @Autowired
    private QuestionRepository questionRepository;

    @Test
    void shouldMeetAgentQualityGateAndWriteReport() throws Exception {
        List<EvaluationCase> cases = loadCases();
        List<CaseResult> results = cases.stream()
                .map(this::evaluate)
                .toList();

        EvaluationMetrics metrics = EvaluationMetrics.from(results);
        EvaluationReport report = new EvaluationReport(
                "v3-20260928",
                questionRepository.findAll().size(),
                questionRepository.findAll().stream()
                        .map(InterviewQuestion::sourceFile)
                        .distinct()
                        .count(),
                categoryCounts(),
                Map.of("vectorStore", vectorStore.getClass().getName(),
                        "embeddingModel", embeddingModel.getClass().getName(),
                        "javaRuntime", System.getProperty("java.version"), "runDate", java.time.LocalDate.now().toString()),
                metrics,
                results
        );
        writeReport(report);
        printSummary(report);

        assertTrue(metrics.ragPositiveHitRate() >= MIN_RAG_POSITIVE_HIT_RATE,
                () -> "RAG 正例命中率低于质量门禁: " + metrics.ragPositiveHitRate());
        assertTrue(metrics.ragBoundaryFalseRecallRate() <= MAX_RAG_BOUNDARY_FALSE_RECALL_RATE,
                () -> "RAG 边界误召回率高于质量门禁: " + metrics.ragBoundaryFalseRecallRate());
        assertTrue(metrics.ragForbiddenHitRate() == 0, "禁止知识不得命中");
        assertTrue(results.stream().filter(CaseResult::critical).allMatch(CaseResult::passed),
                () -> "关键召回/首位排序失败: " + results.stream().filter(CaseResult::critical).filter(r -> !r.passed()).toList());
        assertTrue(metrics.routeAccuracy() >= MIN_ROUTE_ACCURACY,
                () -> "Agent 工具选择准确率低于质量门禁: " + metrics.routeAccuracy());
    }

    private CaseResult evaluate(EvaluationCase testCase) {
        if ("route".equals(testCase.kind())) {
            ConversationMode mode = ConversationMode.fromValue(testCase.mode());
            AgentRoute route = agentRouter.route(testCase.query(), mode);
            boolean passed = equalsNullable(testCase.expectedTool(), route.toolName());
            return CaseResult.route(testCase, route.toolName(), passed);
        }

        List<String> actualIds = ragKnowledgeService.retrieveQuestion(testCase.query()).stream()
                .map(InterviewQuestion::id)
                .toList();
        Set<String> expectedIds = new HashSet<>(testCase.expectedKnowledgeIds());
        Set<String> acceptedIds = new HashSet<>(expectedIds);
        acceptedIds.addAll(testCase.acceptableAlternativeIds());
        Set<String> forbiddenIds = new HashSet<>(testCase.forbiddenKnowledgeIds());
        Set<String> actualSet = new HashSet<>(actualIds);
        List<String> matchedExpected = actualIds.stream()
                .filter(acceptedIds::contains)
                .distinct()
                .toList();
        List<String> matchedForbidden = actualIds.stream()
                .filter(forbiddenIds::contains)
                .distinct()
                .toList();
        boolean passed = acceptedIds.isEmpty()
                ? actualIds.isEmpty() && matchedForbidden.isEmpty()
                : actualSet.containsAll(expectedIds) && matchedForbidden.isEmpty()
                    && (testCase.acceptableAlternativeIds().isEmpty()
                        || testCase.acceptableAlternativeIds().stream().anyMatch(actualSet::contains));
        if (testCase.expectedFirstId() != null) {
            passed &= !actualIds.isEmpty() && testCase.expectedFirstId().equals(actualIds.get(0));
        }
        return CaseResult.rag(testCase, actualIds, matchedExpected, matchedForbidden, passed);
    }

    private List<EvaluationCase> loadCases() throws IOException {
        try (InputStream input = getClass().getResourceAsStream(CASES_RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("评测数据不存在: " + CASES_RESOURCE);
            }
            return new ObjectMapper().readValue(input, new TypeReference<>() {
            });
        }
    }

    private Map<String, Long> categoryCounts() {
        return questionRepository.findAll().stream()
                .map(InterviewQuestion::category)
                .collect(Collectors.groupingBy(Function.identity(), HashMap::new, Collectors.counting()));
    }

    private void writeReport(EvaluationReport report) throws IOException {
        Path reportPath = Path.of("target", "evaluation", "agent-evaluation-report.json");
        Files.createDirectories(reportPath.getParent());
        new ObjectMapper()
                .writerWithDefaultPrettyPrinter()
                .writeValue(reportPath.toFile(), report);
        System.out.println("Agent evaluation report: " + reportPath.toAbsolutePath());
    }

    private void printSummary(EvaluationReport report) {
        EvaluationMetrics metrics = report.metrics();
        System.out.printf(
                "Agent evaluation: documents=%d, files=%d, positiveHitRate=%.3f, "
                        + "positiveRecallAt3=%.3f, positivePrecisionAt3=%.3f, "
                        + "boundaryFalseRecallRate=%.3f, forbiddenHitRate=%.3f, routeAccuracy=%.3f%n",
                report.documentCount(),
                report.fileCount(),
                metrics.ragPositiveHitRate(),
                metrics.ragPositiveRecallAt3(),
                metrics.ragPositivePrecisionAt3(),
                metrics.ragBoundaryFalseRecallRate(),
                metrics.ragForbiddenHitRate(),
                metrics.routeAccuracy()
        );
    }

    private boolean equalsNullable(String expected, String actual) {
        return expected == null ? actual == null : expected.equals(actual);
    }

    record EvaluationCase(
            String id,
            String kind,
            String query,
            String mode,
            List<String> expectedKnowledgeIds,
            List<String> forbiddenKnowledgeIds,
            String expectedTool,
            List<String> acceptableAlternativeIds,
            String expectedFirstId,
            boolean critical
    ) {
        EvaluationCase {
            acceptableAlternativeIds = acceptableAlternativeIds == null ? List.of() : List.copyOf(acceptableAlternativeIds);
            expectedKnowledgeIds = expectedKnowledgeIds == null ? List.of() : List.copyOf(expectedKnowledgeIds);
            forbiddenKnowledgeIds = forbiddenKnowledgeIds == null ? List.of() : List.copyOf(forbiddenKnowledgeIds);
        }
    }

    record CaseResult(
            String id,
            String kind,
            String query,
            List<String> actualKnowledgeIds,
            List<String> expectedKnowledgeIds,
            List<String> forbiddenKnowledgeIds,
            List<String> matchedExpectedKnowledgeIds,
            List<String> matchedForbiddenKnowledgeIds,
            String expectedTool,
            String actualTool,
            boolean passed,
            List<String> acceptableAlternativeIds,
            String expectedFirstId,
            boolean critical
    ) {
        static CaseResult rag(EvaluationCase testCase,
                              List<String> actualIds,
                              List<String> matchedExpected,
                              List<String> matchedForbidden,
                              boolean passed) {
            return new CaseResult(
                    testCase.id(), testCase.kind(), testCase.query(), actualIds,
                    testCase.expectedKnowledgeIds(), testCase.forbiddenKnowledgeIds(),
                    matchedExpected, matchedForbidden, null, null, passed,
                    testCase.acceptableAlternativeIds(), testCase.expectedFirstId(), testCase.critical()
            );
        }

        static CaseResult route(EvaluationCase testCase, String actualTool, boolean passed) {
            return new CaseResult(
                    testCase.id(), testCase.kind(), testCase.query(), List.of(),
                    List.of(), List.of(), List.of(), List.of(),
                    testCase.expectedTool(), actualTool, passed, List.of(), null, testCase.critical()
            );
        }
    }

    record EvaluationMetrics(
            double ragPositiveHitRate,
            double ragPositiveRecallAt3,
            double ragPositivePrecisionAt3,
            double ragBoundaryFalseRecallRate,
            double ragForbiddenHitRate,
            double routeAccuracy
    ) {
        static EvaluationMetrics from(List<CaseResult> results) {
            List<CaseResult> positive = results.stream()
                    .filter(result -> "rag_recall".equals(result.kind()))
                    .toList();
            List<CaseResult> boundary = results.stream()
                    .filter(result -> "rag_boundary".equals(result.kind()))
                    .toList();
            List<CaseResult> routes = results.stream()
                    .filter(result -> "route".equals(result.kind()))
                    .toList();

            long positiveHits = positive.stream()
                    .filter(result -> !result.matchedExpectedKnowledgeIds().isEmpty())
                    .count();
            long expectedTotal = positive.stream()
                    .mapToLong(result -> result.expectedKnowledgeIds().size() + (result.acceptableAlternativeIds().isEmpty() ? 0 : 1))
                    .sum();
            long matchedTotal = positive.stream()
                    .mapToLong(result -> result.matchedExpectedKnowledgeIds().size())
                    .sum();
            long recalledRequirements = positive.stream().mapToLong(result ->
                    result.matchedExpectedKnowledgeIds().stream().filter(result.expectedKnowledgeIds()::contains).count()
                    + (result.acceptableAlternativeIds().stream().anyMatch(result.actualKnowledgeIds()::contains) ? 1 : 0)).sum();
            long returnedTotal = positive.stream()
                    .mapToLong(result -> result.actualKnowledgeIds().size())
                    .sum();
            long boundaryFalseRecalls = boundary.stream()
                    .filter(result -> !result.actualKnowledgeIds().isEmpty())
                    .count();
            long forbiddenCases = results.stream()
                    .filter(result -> !result.forbiddenKnowledgeIds().isEmpty())
                    .count();
            long forbiddenHits = results.stream()
                    .filter(result -> !result.matchedForbiddenKnowledgeIds().isEmpty())
                    .count();
            long correctRoutes = routes.stream().filter(CaseResult::passed).count();

            return new EvaluationMetrics(
                    ratio(positiveHits, positive.size()),
                    ratio(recalledRequirements, expectedTotal),
                    ratio(matchedTotal, returnedTotal),
                    ratio(boundaryFalseRecalls, boundary.size()),
                    ratio(forbiddenHits, forbiddenCases),
                    ratio(correctRoutes, routes.size())
            );
        }

        private static double ratio(long numerator, long denominator) {
            return denominator == 0 ? 0.0 : (double) numerator / denominator;
        }
    }

    record EvaluationReport(
            String datasetVersion,
            int documentCount,
            long fileCount,
            Map<String, Long> categoryCounts,
            Map<String, String> environment,
            EvaluationMetrics metrics,
            List<CaseResult> cases
    ) {
    }
}
