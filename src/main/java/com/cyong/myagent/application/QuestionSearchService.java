package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class QuestionSearchService {
    private final QuestionRepository questionRepository;
    private static final int MIN_SCORE = 80;

    public QuestionSearchService(QuestionRepository questionRepository) {
        this.questionRepository = questionRepository;
    }

    public List<InterviewQuestion> search(String keyword){
        if(keyword == null || keyword.isBlank()){
            return questionRepository.findAll();
        }

        String[] terms = normalize(keyword).split("\\s+");

        return questionRepository.findAll()
                .stream()
                .map(question -> new ScoredQuestion(question, calculateScore(question, terms)))
                .filter(item -> item.score() >= MIN_SCORE)
                .sorted(Comparator.comparingInt(ScoredQuestion::score).reversed())
                .map(ScoredQuestion::question)
                .toList();
    }

    public Optional<InterviewQuestion> findById(String id){
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return questionRepository.findAll()
                .stream()
                .filter(question -> question.id().equals(id))
                .findFirst();
    }

    public Optional<InterviewQuestion> findById(Long id){
        return id == null ? Optional.empty() : findById(String.valueOf(id));
    }

    public int  calculateScore(InterviewQuestion question, String[] terms) {
        int score = 0;
        String title = normalize(question.title());
        String category = normalize(question.category());
        String tags = normalize(String.join(" ", question.tags()));
        String keywords = normalize(String.join(" ", question.keywords()));
        String questionText = normalize(question.shortAnswer() + " " + question.detailedAnswer());

        for(String term : terms) {
            if(title.contains(term)) {
                score += 120;
            }
            if (tags.contains(term) || keywords.contains(term)) {
                score += 80;
            }

            if (category.contains(term)) {
                score += 30;
            }

            if (questionText.contains(term)) {
                score += 5;
            }
        }
        return score;
    }
    private String normalize(String value) {
        return value
                .toLowerCase(Locale.ROOT)
                .replace("`", "")
                .trim();
    }

    private record ScoredQuestion(InterviewQuestion question, int score) {
    }
}
