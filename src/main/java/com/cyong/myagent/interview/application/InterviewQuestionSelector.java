package com.cyong.myagent.interview.application;

import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.application.RagKnowledgeService;
import com.cyong.myagent.domain.InterviewQuestion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class InterviewQuestionSelector {

    private static final Logger log = LoggerFactory.getLogger(InterviewQuestionSelector.class);
    private final QuestionRepository questionRepository;
    private final RagKnowledgeService ragKnowledgeService;
    private final InterviewKnowledgeMasteryService masteryService;

    public InterviewQuestionSelector(QuestionRepository questionRepository,
                                     RagKnowledgeService ragKnowledgeService,
                                     InterviewKnowledgeMasteryService masteryService) {
        this.questionRepository = questionRepository;
        this.ragKnowledgeService = ragKnowledgeService;
        this.masteryService = masteryService;
    }

    public List<InterviewQuestion> retrieveCandidates(SelectionCriteria criteria) {
        String query = criteria.missingKnowledgePoints().isEmpty()
                ? criteria.direction() + " " + criteria.targetRole() + " " + criteria.difficulty()
                : String.join(" ", criteria.missingKnowledgePoints());
        try {
            return ragKnowledgeService.retrieveQuestion(query);
        } catch (RuntimeException exception) {
            log.warn("面试选题的 RAG 检索失败，使用题库排序兜底: {}", exception.getMessage());
            return List.of();
        }
    }

    public InterviewQuestion select(SelectionCriteria criteria, List<InterviewQuestion> ragCandidates) {
        List<InterviewQuestion> allQuestions = questionRepository.findAll();
        Set<String> excluded = criteria.completedKnowledgeIds();
        List<MasterySnapshot> mastery = masteryService.findAll();
        List<InterviewQuestion> candidates = allQuestions.stream()
                .filter(question -> !excluded.contains(question.id()))
                .toList();
        if (candidates.isEmpty()) {
            throw new IllegalStateException("题库中没有可继续训练的题目");
        }

        List<String> ragIds = ragCandidates == null ? List.of() : ragCandidates.stream()
                .map(InterviewQuestion::id)
                .toList();
        return candidates.stream()
                .map(question -> new ScoredQuestion(question, score(question, criteria, ragIds, mastery)))
                .max(Comparator.comparingInt(ScoredQuestion::score)
                        .thenComparing(item -> item.question().sourceFile())
                        .thenComparingInt(item -> item.question().displayOrder()))
                .orElseThrow(() -> new IllegalStateException("无法选择下一道面试题"))
                .question();
    }

    private int score(InterviewQuestion question, SelectionCriteria criteria,
                      List<String> ragIds, List<MasterySnapshot> mastery) {
        if (ragIds.contains(question.id())) {
            return 10_000 - ragIds.indexOf(question.id()) * 100;
        }
        String searchable = searchable(question);
        int score = 0;
        for (String missing : criteria.missingKnowledgePoints()) {
            if (contains(searchable, missing)) {
                score += 5_000;
            }
        }
        for (MasterySnapshot item : mastery) {
            if (item.knowledgeId().equals(question.id())) {
                score += Math.max(0, 1_500 - item.averageScore().intValue() * 10);
                if ("WEAK".equals(item.masteryLevel())) {
                    score += 800;
                }
            }
            // Mastery is recorded per question and knowledge point. A weak
            // point should also influence sibling questions that cover the
            // same concept, otherwise adaptation is limited to repeats of
            // the exact question.
            if (contains(searchable, item.knowledgePoint())) {
                score += Math.max(0, 2_000 - item.averageScore().intValue() * 12);
                if ("WEAK".equals(item.masteryLevel())) {
                    score += 1_000;
                }
            }
        }
        if (contains(searchable, criteria.direction())) {
            score += 700;
        }
        if (contains(searchable, criteria.difficulty())) {
            score += 250;
        }
        if (contains(searchable, criteria.targetRole())) {
            score += 100;
        }
        return score;
    }

    private String searchable(InterviewQuestion question) {
        return normalize(String.join(" ", List.of(
                question.title(), question.category(), question.difficult(),
                String.join(" ", question.tags()), String.join(" ", question.keywords()))));
    }

    private boolean contains(String source, String value) {
        String normalized = normalize(value);
        return !normalized.isBlank() && source.contains(normalized);
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    public record SelectionCriteria(
            String targetRole,
            String direction,
            String difficulty,
            Set<String> completedKnowledgeIds,
            List<String> missingKnowledgePoints
    ) {
        public SelectionCriteria {
            targetRole = normalizeValue(targetRole);
            direction = normalizeValue(direction);
            difficulty = normalizeValue(difficulty);
            completedKnowledgeIds = completedKnowledgeIds == null
                    ? Set.of() : Set.copyOf(new HashSet<>(completedKnowledgeIds));
            missingKnowledgePoints = missingKnowledgePoints == null
                    ? List.of() : List.copyOf(new ArrayList<>(missingKnowledgePoints));
        }

        private static String normalizeValue(String value) {
            return value == null ? "" : value.trim();
        }
    }

    private record ScoredQuestion(InterviewQuestion question, int score) {
    }
}
