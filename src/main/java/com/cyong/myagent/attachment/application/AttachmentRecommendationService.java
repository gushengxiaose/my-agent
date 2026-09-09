package com.cyong.myagent.attachment.application;

import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AttachmentRecommendationService {

    private final QuestionRepository questionRepository;
    private final AttachmentProperties properties;

    public AttachmentRecommendationService(QuestionRepository questionRepository,
                                           AttachmentProperties properties) {
        this.questionRepository = questionRepository;
        this.properties = properties;
    }

    public List<AttachmentRecommendation> recommend(String extractedText, List<String> knowledgePoints) {
        String source = normalize(extractedText + " " + String.join(" ", safeList(knowledgePoints)));
        return questionRepository.findAll().stream()
                .map(question -> score(question, source, safeList(knowledgePoints)))
                .filter(item -> item.score() > 0)
                .sorted(Comparator.comparingInt(ScoredRecommendation::score).reversed()
                        .thenComparingInt(item -> item.question().displayOrder()))
                .limit(properties.getRecommendationLimit())
                .map(item -> new AttachmentRecommendation(
                        item.question().id(),
                        item.question().title(),
                        item.question().category(),
                        item.question().difficult(),
                        item.matches()
                ))
                .toList();
    }

    private ScoredRecommendation score(InterviewQuestion question,
                                       String source,
                                       List<String> knowledgePoints) {
        int score = 0;
        Set<String> matches = new LinkedHashSet<>();
        String title = normalize(question.title());
        String category = normalize(question.category());
        String searchable = normalize(String.join(" ", question.tags()) + " "
                + String.join(" ", question.keywords()) + " " + question.category() + " " + question.title());

        if (containsMeaningful(source, title)) {
            score += 100;
        }
        if (containsMeaningful(source, category)) {
            score += 30;
            matches.add(question.category());
        }
        for (String tag : question.tags()) {
            if (containsMeaningful(source, normalize(tag))) {
                score += 45;
                matches.add(tag);
            }
        }
        for (String keyword : question.keywords()) {
            if (containsMeaningful(source, normalize(keyword))) {
                score += 60;
                matches.add(keyword);
            }
        }
        for (String point : knowledgePoints) {
            String normalizedPoint = normalize(point);
            if (containsMeaningful(searchable, normalizedPoint)
                    || containsMeaningful(normalizedPoint, category)) {
                score += 100;
                matches.add(point);
            }
        }
        return new ScoredRecommendation(question, score, new ArrayList<>(matches));
    }

    private boolean containsMeaningful(String value, String term) {
        return term != null && term.length() >= 2 && value.contains(term);
    }

    private String normalize(String value) {
        return value == null
                ? ""
                : value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{IsHan}a-z0-9]+", "");
    }

    private List<String> safeList(List<String> values) {
        return values == null ? List.of() : values;
    }

    private record ScoredRecommendation(
            InterviewQuestion question,
            int score,
            List<String> matches
    ) {
    }
}
