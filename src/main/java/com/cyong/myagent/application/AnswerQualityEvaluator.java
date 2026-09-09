package com.cyong.myagent.application;

import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Evaluates an answer against a small, human-maintained golden case.
 * It deliberately reports contract signals separately instead of collapsing
 * them into a misleading single "accuracy" number.
 */
@Component
public class AnswerQualityEvaluator {

    private final AnswerFormatValidator answerFormatValidator;

    public AnswerQualityEvaluator(AnswerFormatValidator answerFormatValidator) {
        this.answerFormatValidator = answerFormatValidator;
    }

    public AnswerQualityResult evaluate(String answer,
                                        List<String> actualReferenceIds,
                                        AnswerQualityCase evaluationCase) {
        List<String> references = actualReferenceIds == null ? List.of() : List.copyOf(actualReferenceIds);
        List<String> expectedFacts = evaluationCase.expectedFacts();
        List<String> matchedFacts = expectedFacts.stream()
                .filter(fact -> containsNormalized(answer, fact))
                .toList();
        List<String> missingFacts = expectedFacts.stream()
                .filter(fact -> !matchedFacts.contains(fact))
                .toList();
        List<String> forbiddenReferences = references.stream()
                .filter(evaluationCase.forbiddenReferenceIds()::contains)
                .distinct()
                .toList();
        List<String> matchedReferences = references.stream()
                .filter(evaluationCase.expectedReferenceIds()::contains)
                .distinct()
                .toList();

        boolean formatPassed = answerFormatValidator.isValid(answer);
        boolean factsPassed = missingFacts.isEmpty();
        boolean referencesPassed = referencesContainExpectedReferences(references, evaluationCase)
                && forbiddenReferences.isEmpty();

        return new AnswerQualityResult(
                evaluationCase.id(),
                formatPassed,
                factsPassed,
                referencesPassed,
                matchedFacts,
                missingFacts,
                matchedReferences,
                forbiddenReferences,
                formatPassed && factsPassed && referencesPassed
        );
    }

    private boolean referencesContainExpectedReferences(List<String> actualReferences,
                                                         AnswerQualityCase evaluationCase) {
        if (evaluationCase.expectedReferenceIds().isEmpty()) {
            return actualReferences.isEmpty();
        }
        return actualReferences.containsAll(evaluationCase.expectedReferenceIds());
    }

    private boolean containsNormalized(String answer, String fact) {
        if (answer == null || answer.isBlank() || fact == null || fact.isBlank()) {
            return false;
        }
        return normalize(answer).contains(normalize(fact));
    }

    private String normalize(String value) {
        return value.toLowerCase(Locale.ROOT)
                .replace("`", "")
                .replaceAll("\\s+", "");
    }

    public record AnswerQualityCase(String id,
                                    String query,
                                    List<String> expectedReferenceIds,
                                    List<String> forbiddenReferenceIds,
                                    List<String> expectedFacts) {
        public AnswerQualityCase {
            expectedReferenceIds = immutable(expectedReferenceIds);
            forbiddenReferenceIds = immutable(forbiddenReferenceIds);
            expectedFacts = immutable(expectedFacts);
        }

        private static List<String> immutable(List<String> values) {
            return values == null ? List.of() : List.copyOf(values);
        }
    }

    public record AnswerQualityResult(String id,
                                      boolean formatPassed,
                                      boolean factsPassed,
                                      boolean referencesPassed,
                                      List<String> matchedFacts,
                                      List<String> missingFacts,
                                      List<String> matchedReferenceIds,
                                      List<String> forbiddenReferenceIds,
                                      boolean passed) {
        public AnswerQualityResult {
            matchedFacts = copy(matchedFacts);
            missingFacts = copy(missingFacts);
            matchedReferenceIds = copy(matchedReferenceIds);
            forbiddenReferenceIds = copy(forbiddenReferenceIds);
        }

        private static List<String> copy(List<String> values) {
            return values == null ? List.of() : List.copyOf(values);
        }
    }
}
