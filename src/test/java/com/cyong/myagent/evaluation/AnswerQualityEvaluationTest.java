package com.cyong.myagent.evaluation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.cyong.myagent.application.AnswerGenerator;
import com.cyong.myagent.application.AnswerQualityEvaluator;
import com.cyong.myagent.application.RagKnowledgeService;
import com.cyong.myagent.domain.InterviewQuestion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class AnswerQualityEvaluationTest {

    private static final String CASES_RESOURCE = "/evaluation/answer-evaluation-cases.json";
    private static final double MIN_CASE_PASS_RATE = 0.80;
    private static final double MIN_FACT_COVERAGE = 0.90;
    private static final double MIN_CITATION_CONSISTENCY = 0.90;
    private static final double MIN_FORMAT_PASS_RATE = 0.90;

    @Autowired
    private RagKnowledgeService ragKnowledgeService;

    @Autowired
    private AnswerGenerator answerGenerator;

    @Autowired
    private AnswerQualityEvaluator evaluator;

    @Test
    void shouldMeetAnswerQualityGateAndWriteReport() throws Exception {
        List<AnswerCase> cases = loadCases();
        List<AnswerCaseResult> results = cases.stream()
                .map(this::evaluate)
                .toList();
        AnswerQualityMetrics metrics = AnswerQualityMetrics.from(results);

        AnswerQualityReport report = new AnswerQualityReport("v1", cases.size(), metrics, results);
        writeReport(report);
        printSummary(report);

        assertTrue(metrics.casePassRate() >= MIN_CASE_PASS_RATE,
                () -> "答案用例通过率低于质量门禁: " + metrics.casePassRate());
        assertTrue(metrics.factCoverage() >= MIN_FACT_COVERAGE,
                () -> "答案事实点覆盖率低于质量门禁: " + metrics.factCoverage());
        assertTrue(metrics.citationConsistencyRate() >= MIN_CITATION_CONSISTENCY,
                () -> "答案引用一致性低于质量门禁: " + metrics.citationConsistencyRate());
        assertTrue(metrics.formatPassRate() >= MIN_FORMAT_PASS_RATE,
                () -> "答案结构通过率低于质量门禁: " + metrics.formatPassRate());
    }

    private AnswerCaseResult evaluate(AnswerCase testCase) {
        List<InterviewQuestion> questions = ragKnowledgeService.retrieveQuestion(testCase.query());
        assertTrue(!questions.isEmpty(), () -> "评测问题没有召回题库: " + testCase.id());

        String answer = answerGenerator.generate(testCase.query(), questions);
        List<String> referenceIds = questions.stream()
                .map(InterviewQuestion::id)
                .toList();
        AnswerQualityEvaluator.AnswerQualityResult result = evaluator.evaluate(
                answer,
                referenceIds,
                new AnswerQualityEvaluator.AnswerQualityCase(
                        testCase.id(),
                        testCase.query(),
                        testCase.expectedReferenceIds(),
                        testCase.forbiddenReferenceIds(),
                        testCase.expectedFacts()
                )
        );
        return new AnswerCaseResult(
                testCase.id(),
                testCase.query(),
                referenceIds,
                result.matchedFacts(),
                result.missingFacts(),
                result.formatPassed(),
                result.referencesPassed(),
                result.passed()
        );
    }

    private List<AnswerCase> loadCases() throws IOException {
        try (InputStream input = getClass().getResourceAsStream(CASES_RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("答案评测数据不存在: " + CASES_RESOURCE);
            }
            return new ObjectMapper().readValue(input, new TypeReference<>() {
            });
        }
    }

    private void writeReport(AnswerQualityReport report) throws IOException {
        Path reportPath = Path.of("target", "evaluation", "answer-quality-report.json");
        Files.createDirectories(reportPath.getParent());
        new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(reportPath.toFile(), report);
        System.out.println("Answer quality report: " + reportPath.toAbsolutePath());
    }

    private void printSummary(AnswerQualityReport report) {
        AnswerQualityMetrics metrics = report.metrics();
        System.out.printf(
                "Answer evaluation: cases=%d, passRate=%.3f, factCoverage=%.3f, "
                        + "citationConsistency=%.3f, formatPassRate=%.3f%n",
                report.caseCount(),
                metrics.casePassRate(),
                metrics.factCoverage(),
                metrics.citationConsistencyRate(),
                metrics.formatPassRate()
        );
    }

    record AnswerCase(String id,
                      String query,
                      List<String> expectedReferenceIds,
                      List<String> forbiddenReferenceIds,
                      List<String> expectedFacts) {
        AnswerCase {
            expectedReferenceIds = copy(expectedReferenceIds);
            forbiddenReferenceIds = copy(forbiddenReferenceIds);
            expectedFacts = copy(expectedFacts);
        }

        private static List<String> copy(List<String> values) {
            return values == null ? List.of() : List.copyOf(values);
        }
    }

    record AnswerCaseResult(String id,
                            String query,
                            List<String> actualReferenceIds,
                            List<String> matchedFacts,
                            List<String> missingFacts,
                            boolean formatPassed,
                            boolean citationConsistent,
                            boolean passed) {
        AnswerCaseResult {
            actualReferenceIds = copy(actualReferenceIds);
            matchedFacts = copy(matchedFacts);
            missingFacts = copy(missingFacts);
        }

        private static List<String> copy(List<String> values) {
            return values == null ? List.of() : List.copyOf(values);
        }
    }

    record AnswerQualityMetrics(double casePassRate,
                                double factCoverage,
                                double citationConsistencyRate,
                                double formatPassRate) {
        static AnswerQualityMetrics from(List<AnswerCaseResult> results) {
            long expectedFacts = results.stream()
                    .mapToLong(result -> result.matchedFacts().size() + result.missingFacts().size())
                    .sum();
            long matchedFacts = results.stream()
                    .mapToLong(result -> result.matchedFacts().size())
                    .sum();
            long passedCases = results.stream().filter(AnswerCaseResult::passed).count();
            long consistentCases = results.stream().filter(AnswerCaseResult::citationConsistent).count();
            long formattedCases = results.stream().filter(AnswerCaseResult::formatPassed).count();
            return new AnswerQualityMetrics(
                    ratio(passedCases, results.size()),
                    ratio(matchedFacts, expectedFacts),
                    ratio(consistentCases, results.size()),
                    ratio(formattedCases, results.size())
            );
        }

        private static double ratio(long numerator, long denominator) {
            return denominator == 0 ? 0.0 : (double) numerator / denominator;
        }
    }

    record AnswerQualityReport(String datasetVersion,
                               int caseCount,
                               AnswerQualityMetrics metrics,
                               List<AnswerCaseResult> cases) {
    }
}
