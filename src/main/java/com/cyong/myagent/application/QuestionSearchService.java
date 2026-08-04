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
                .filter(item -> item.score() > 0)
                .sorted(Comparator.comparingInt(ScoredQuestion::score).reversed().thenComparing(item -> item.question().title()))
                .map(ScoredQuestion::question)
                .toList();
    }

    public Optional<InterviewQuestion> findById(Long id){
        return questionRepository.findAll()
                .stream()
                .filter(question -> question.id() == id)
                .findFirst();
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
                score += 100;
            }
            if (tags.contains(term) || keywords.contains(term)) {
                score += 60;
            }

            if (category.contains(term)) {
                score += 40;
            }

            if (questionText.contains(term)) {
                score += 10;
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
