package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.rag.InterviewQuestionDocumentMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.Optional;

@Service
public class RagKnowledgeService {

    private static final int CANDIDATE_TOP_K = 8;
    private static final int RESULT_LIMIT = 3;
    private static final double SIMILARITY_THRESHOLD = 0.5;
    private static final Pattern TECH_TERM_PATTERN = Pattern.compile("[a-z0-9+#.]{2,}");

    private final QuestionRepository questionRepository;
    private final InterviewQuestionDocumentMapper documentMapper;
    private final VectorStore vectorStore;

    public RagKnowledgeService(QuestionRepository questionRepository, InterviewQuestionDocumentMapper documentMapper, VectorStore vectorStore) {
        this.questionRepository = questionRepository;
        this.documentMapper = documentMapper;
        this.vectorStore = vectorStore;
    }

    @PostConstruct
    public void indexKnowledgeBase(){
        List<Document> documents = questionRepository.findAll()
                .stream()
                .map(documentMapper::toDocument)
                .toList();
        vectorStore.add(documents);
    }

    public List<Document> retrieve(String query){
        if(!isProbablyInsideKnowledgeBase(query)){
            return List.of();
        }

        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(CANDIDATE_TOP_K)
                .similarityThreshold(SIMILARITY_THRESHOLD)
                .build();
        List<Document> candidates = vectorStore.similaritySearch(request);
        int maxLexicalScore = candidates.stream()
                .mapToInt(document -> calculateLexicalScore(query, document))
                .max()
                .orElse(0);

        return candidates.stream()
                .map(document -> new RankedDocument(document, calculateLexicalScore(query, document)))
                .filter(item -> maxLexicalScore == 0 || item.lexicalScore() > 0)
                .sorted(Comparator
                        .comparingInt(RankedDocument::lexicalScore).reversed()
                        .thenComparing(item -> Objects.requireNonNullElse(item.document().getScore(), 0.0), Comparator.reverseOrder()))
                .limit(RESULT_LIMIT)
                .map(RankedDocument::document)
                .toList();
    }

    private int calculateLexicalScore(String query, Document document) {
        String title = metadataValue(document, "title");
        String tags = metadataValue(document, "tags");
        String keywords = metadataValue(document, "keywords");
        String category = metadataValue(document, "category");
        String text = normalize(document.getText());

        int score = 0;
        for (String term : extractQueryTerms(query)) {
            if (term.isBlank()) {
                continue;
            }
            if (title.contains(term)) {
                score += 120;
            }
            if (tags.contains(term) || keywords.contains(term)) {
                score += 80;
            }
            if (category.contains(term)) {
                score += 30;
            }
            if (text.contains(term)) {
                score += 5;
            }
        }
        return score;
    }

    private List<String> extractQueryTerms(String query) {
        String normalizedQuery = normalize(query);
        List<String> terms = new ArrayList<>();
        Matcher matcher = TECH_TERM_PATTERN.matcher(normalizedQuery);
        while (matcher.find()) {
            terms.add(matcher.group());
        }
        if (!terms.isEmpty()) {
            return terms;
        }
        return List.of(normalizedQuery.split("\\s+"));
    }

    private String metadataValue(Document document, String key) {
        return normalize(String.valueOf(document.getMetadata().getOrDefault(key, "")));
    }

    private String normalize(String value) {
        return value == null ? "" : value
                .toLowerCase(Locale.ROOT)
                .replace("`", "")
                .replaceAll("[^\\p{IsHan}a-z0-9+#.]+", " ")
                .trim();
    }

    private record RankedDocument(Document document, int lexicalScore) {
    }

    public List<InterviewQuestion> retrieveQuestion(String query){
        Map<Long, InterviewQuestion> questionMap = questionRepository.findAll()
                .stream()
                .collect(Collectors.toMap(InterviewQuestion::id, question -> question));
        return retrieve(query)
                .stream()
                .map(this::extractQuestionId)
                .flatMap(Optional::stream)
                .map(questionMap::get)
                .filter(Objects::nonNull)
                .toList();
    }

    public Optional<Long> extractQuestionId(Document document) {
        Object questionId = document.getMetadata().get("question");
        if(questionId instanceof Number number){
            return Optional.of(number.longValue());
        }
        if(questionId instanceof String text && !text.isBlank()){
            return Optional.of(Long.parseLong(text));
        }
        return Optional.empty();
    }

    private boolean isProbablyInsideKnowledgeBase(String query) {
        String normalizedQuery = normalize(query);

        return questionRepository.findAll()
                .stream()
                .flatMap(question -> buildKnowledgeTerms(question).stream())
                .anyMatch(term -> !term.isBlank() && normalizedQuery.contains(term));
    }
    private List<String> buildKnowledgeTerms(InterviewQuestion question) {
        List<String> terms = new ArrayList<>();

        terms.add(question.category());
        terms.addAll(question.tags());
        terms.addAll(question.keywords());

        return terms.stream()
                .map(this::normalize)
                .filter(term -> term.length() >= 2)
                .distinct()
                .toList();
    }
}
