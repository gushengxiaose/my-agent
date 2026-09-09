package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.rag.InterviewQuestionDocumentMapper;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.JsonWithInt;
import io.qdrant.client.grpc.Points;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.Optional;

@Service
public class RagKnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(RagKnowledgeService.class);
    // Oversample before lexical reranking so a semantically related topic
    // cannot occupy the entire candidate pool and hide an exact title match.
    private static final int CANDIDATE_TOP_K = 20;
    private static final int RESULT_LIMIT = 3;
    private static final int LEXICAL_CANDIDATE_MIN_SCORE = 80;
    private static final int EMBEDDING_BATCH_SIZE = 10;
    private static final int QDRANT_SCROLL_PAGE_SIZE = 100;
    private static final int QDRANT_DELETE_BATCH_SIZE = 100;
    private static final long QDRANT_OPERATION_TIMEOUT_SECONDS = 30;
    private static final double SIMILARITY_THRESHOLD = 0.5;
    private static final Pattern TECH_TERM_PATTERN = Pattern.compile("[a-z0-9+#.]{2,}");
    /**
     * These terms identify a knowledge-base domain, but do not identify a
     * particular question.  A vector hit based only on one of these terms is
     * too broad to use as grounded answer context.
     */
    private static final Set<String> GENERIC_DOMAIN_TERMS = Set.of(
            "java", "jvm", "spring", "spring boot", "springboot", "mysql", "redis",
            "分布式", "微服务", "设计模式", "集合", "并发", "缓存", "面试", "题目"
    );
    private static final List<String> SUPPORTED_DOMAIN_TERMS = List.of(
            "java", "jvm", "spring", "spring boot", "springboot", "mysql", "redis",
            "分布式", "微服务", "设计模式", "单例", "工厂模式", "观察者模式", "策略模式",
            "hashmap", "concurrenthashmap", "arraylist", "linkedlist", "stringbuilder",
            "stringbuffer", "线程池", "juc", "synchronized", "reentrantlock", "volatile",
            "threadlocal", "垃圾回收", "内存区域", "类加载", "事务隔离", "mvcc", "索引",
            "缓存击穿", "缓存穿透", "缓存雪崩", "消息队列", "分布式锁", "限流", "秒杀"
    );
    private static final List<String> UNSUPPORTED_DOMAIN_TERMS = List.of(
            "操作系统", "linux", "unix", "python", "golang", "go语言", "c++", "javascript",
            "typescript", "前端", "html", "css"
    );

    private final QuestionRepository questionRepository;
    private final InterviewQuestionDocumentMapper documentMapper;
    private final VectorStore vectorStore;
    private final String qdrantCollectionName;

    public RagKnowledgeService(QuestionRepository questionRepository,
                               InterviewQuestionDocumentMapper documentMapper,
                               VectorStore vectorStore,
                               @Value("${spring.ai.vectorstore.qdrant.collection-name:my-agent-knowledge}")
                               String qdrantCollectionName) {
        this.questionRepository = questionRepository;
        this.documentMapper = documentMapper;
        this.vectorStore = vectorStore;
        this.qdrantCollectionName = qdrantCollectionName;
    }

    @PostConstruct
    public void indexKnowledgeBase(){
        List<InterviewQuestion> questions = questionRepository.findAll();
        List<Document> documents = questions
                .stream()
                .map(documentMapper::toDocument)
                .toList();
        for (int start = 0; start < documents.size(); start += EMBEDDING_BATCH_SIZE) {
            int end = Math.min(start + EMBEDDING_BATCH_SIZE, documents.size());
            vectorStore.add(documents.subList(start, end));
        }

        Set<String> currentKnowledgeIds = questions.stream()
                .map(InterviewQuestion::id)
                .collect(Collectors.toUnmodifiableSet());
        int deletedPoints = deleteStaleQdrantPoints(currentKnowledgeIds);
        log.info("RAG knowledge base synchronized: documents={}, stalePointsDeleted={}",
                documents.size(), deletedPoints);
    }

    public void indexQuestion(InterviewQuestion question) {
        vectorStore.add(List.of(documentMapper.toDocument(question)));
        log.info("AI generated knowledge indexed: knowledgeId={}", question.id());
    }

    /**
     * VectorStore.add performs an upsert, but it cannot discover documents that
     * were removed from Markdown. Qdrant's native scroll/delete APIs close that
     * gap while keeping tests backed by SimpleVectorStore provider-neutral.
     */
    private int deleteStaleQdrantPoints(Set<String> currentKnowledgeIds) {
        Optional<QdrantClient> qdrantClient = vectorStore.getNativeClient();
        if (qdrantClient.isEmpty()) {
            return 0;
        }

        List<Points.PointId> stalePointIds = new ArrayList<>();
        Points.PointId offset = null;
        try {
            do {
                Points.ScrollPoints.Builder request = Points.ScrollPoints.newBuilder()
                        .setCollectionName(qdrantCollectionName)
                        .setLimit(QDRANT_SCROLL_PAGE_SIZE)
                        .setWithPayload(Points.WithPayloadSelector.newBuilder()
                                .setInclude(Points.PayloadIncludeSelector.newBuilder()
                                        .addFields("knowledgeId")
                                        .build())
                                .build());
                if (offset != null) {
                    request.setOffset(offset);
                }

                Points.ScrollResponse response = qdrantClient.get()
                        .scrollAsync(request.build())
                        .get(QDRANT_OPERATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                for (Points.RetrievedPoint point : response.getResultList()) {
                    String knowledgeId = payloadText(point.getPayloadMap().get("knowledgeId"));
                    if (!currentKnowledgeIds.contains(knowledgeId)) {
                        stalePointIds.add(point.getId());
                    }
                }
                offset = response.hasNextPageOffset()
                        ? response.getNextPageOffset()
                        : null;
            } while (offset != null);

            for (int start = 0; start < stalePointIds.size(); start += QDRANT_DELETE_BATCH_SIZE) {
                int end = Math.min(start + QDRANT_DELETE_BATCH_SIZE, stalePointIds.size());
                qdrantClient.get()
                        .deleteAsync(qdrantCollectionName, stalePointIds.subList(start, end))
                        .get(QDRANT_OPERATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
            return stalePointIds.size();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Qdrant 索引同步被中断", exception);
        } catch (TimeoutException | java.util.concurrent.ExecutionException exception) {
            throw new IllegalStateException("Qdrant 索引同步失败", exception);
        }
    }

    private String payloadText(JsonWithInt.Value value) {
        if (value == null) {
            return null;
        }
        if (value.hasStringValue()) {
            return value.getStringValue();
        }
        if (value.hasIntegerValue()) {
            return String.valueOf(value.getIntegerValue());
        }
        if (value.hasDoubleValue()) {
            return String.valueOf(value.getDoubleValue());
        }
        if (value.hasBoolValue()) {
            return String.valueOf(value.getBoolValue());
        }
        return null;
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
        List<Document> vectorCandidates = vectorStore.similaritySearch(request);
        Map<String, Document> candidateMap = new LinkedHashMap<>();
        vectorCandidates.forEach(document -> candidateMap.put(documentKey(document), document));
        questionRepository.findAll().stream()
                .map(documentMapper::toDocument)
                .filter(document -> calculateLexicalScore(query, document) >= LEXICAL_CANDIDATE_MIN_SCORE)
                .forEach(document -> candidateMap.putIfAbsent(documentKey(document), document));

        List<Document> candidates = new ArrayList<>(candidateMap.values());

        return candidates.stream()
                .map(document -> new RankedDocument(
                        document,
                        calculateLexicalScore(query, document),
                        calculateSpecificLexicalScore(query, document)
                ))
                // Domain-only matches (for example, just "Redis") are not
                // sufficient evidence that this document answers the user's
                // concrete question.  Let ConversationService use its AI
                // fallback when no specific knowledge signal is present.
                .filter(item -> item.specificLexicalScore() > 0)
                .sorted(Comparator
                        .comparingInt(RankedDocument::lexicalScore).reversed()
                        .thenComparing(item -> Objects.requireNonNullElse(item.document().getScore(), 0.0), Comparator.reverseOrder()))
                .limit(RESULT_LIMIT)
                .map(RankedDocument::document)
                .toList();
    }

    private String documentKey(Document document) {
        Object knowledgeId = document.getMetadata().get("knowledgeId");
        return knowledgeId == null ? document.getId() : String.valueOf(knowledgeId);
    }

    private int calculateLexicalScore(String query, Document document) {
        return calculateLexicalScore(query, document, false);
    }

    private int calculateSpecificLexicalScore(String query, Document document) {
        return calculateLexicalScore(query, document, true);
    }

    private int calculateLexicalScore(String query, Document document, boolean specificOnly) {
        String title = metadataValue(document, "title");
        String tags = metadataValue(document, "tags");
        String keywords = metadataValue(document, "keywords");
        String category = metadataValue(document, "category");
        String text = normalize(document.getText());

        int score = 0;
        Set<String> queryTerms = new LinkedHashSet<>(extractQueryTerms(query));
        addMatchingMetadataTerms(queryTerms, query, document);
        for (String term : queryTerms) {
            if (term.isBlank()) {
                continue;
            }
            if (specificOnly && isGenericDomainTerm(term)) {
                continue;
            }
            if (title.contains(term)) {
                score += 120;
            }
            if (tags.contains(term) || keywords.contains(term)) {
                score += 80;
            }
            if (specificOnly) {
                // A word appearing only in an answer body is not enough to
                // establish that the document answers the current question.
                continue;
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

    private boolean isGenericDomainTerm(String term) {
        String compactTerm = compact(normalize(term));
        return GENERIC_DOMAIN_TERMS.stream()
                .map(this::compact)
                .anyMatch(compactTerm::equals);
    }

    private void addMatchingMetadataTerms(Set<String> queryTerms, String query, Document document) {
        String normalizedQuery = normalize(query);
        for (String field : List.of("title", "tags", "keywords", "category")) {
            Object rawValue = document.getMetadata().get(field);
            String value = rawValue == null ? "" : String.valueOf(rawValue);
            for (String term : value.split("[,，]")) {
                String normalizedTerm = normalize(term);
                if (isDistributedLockQuery(normalizedQuery) && normalizedTerm.equals("分布式")) {
                    // A generic category match must not outrank the more
                    // specific distributed-lock concept in the same domain.
                    continue;
                }
                if (normalizedTerm.length() >= 2 && containsDomainTerm(normalizedQuery, normalizedTerm)) {
                    queryTerms.add(normalizedTerm);
                }
            }
        }
    }

    private boolean isDistributedLockQuery(String normalizedQuery) {
        return normalizedQuery.contains("分布式")
                && (normalizedQuery.contains("锁") || normalizedQuery.contains("加锁"));
    }

    private List<String> extractQueryTerms(String query) {
        String normalizedQuery = normalize(query);
        List<String> terms = new ArrayList<>();
        Matcher matcher = TECH_TERM_PATTERN.matcher(normalizedQuery);
        while (matcher.find()) {
            terms.add(matcher.group());
        }
        if (!terms.isEmpty()) {
            addCanonicalQueryTerms(normalizedQuery, terms);
            return terms;
        }
        terms.addAll(List.of(normalizedQuery.split("\\s+")));
        addCanonicalQueryTerms(normalizedQuery, terms);
        return terms;
    }

    private void addCanonicalQueryTerms(String normalizedQuery, List<String> terms) {
        if (isDistributedLockQuery(normalizedQuery)) {
            // Treat natural-language variants such as "实现一把锁" as the
            // canonical knowledge term used by the distributed-lock entries.
            terms.add("分布式锁");
        }
        if (normalizedQuery.contains("原理") || normalizedQuery.contains("底层结构")) {
            // Chinese intent words are not extracted by TECH_TERM_PATTERN. Keep
            // them as explicit reranking signals so a principle question beats
            // nearby questions that merely share the same technology name.
            terms.add("原理");
        }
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

    private record RankedDocument(Document document, int lexicalScore, int specificLexicalScore) {
    }

    public List<InterviewQuestion> retrieveQuestion(String query){
        Map<String, InterviewQuestion> questionMap = questionRepository.findAll()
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

    /**
     * Selects a question for the "give me a question" workflow. A generic
     * generation request is not a good vector-search query, so use the
     * requested category first and only fall back to vector retrieval when
     * no category can be identified.
     */
    public List<InterviewQuestion> selectQuestionsForGeneration(String query) {
        String normalizedQuery = normalize(query);
        List<InterviewQuestion> allQuestions = questionRepository.findAll();

        List<InterviewQuestion> categoryMatches = allQuestions.stream()
                .filter(question -> categoryMatches(normalizedQuery, question))
                .limit(RESULT_LIMIT)
                .toList();
        if (!categoryMatches.isEmpty()) {
            return categoryMatches;
        }

        List<InterviewQuestion> retrieved = retrieveQuestion(query);
        if (!retrieved.isEmpty()) {
            return retrieved;
        }

        // "给出一道题" has no topic to search for. Keep the default pool in
        // Java interview order instead of asking the model to invent a topic.
        return allQuestions.stream()
                .filter(question -> normalize(question.sourceFile()).startsWith("java-"))
                .limit(RESULT_LIMIT)
                .toList();
    }

    private boolean categoryMatches(String normalizedQuery, InterviewQuestion question) {
        String category = compact(normalize(question.category()));
        return !category.isBlank() && compact(normalizedQuery).contains(category);
    }

    private String compact(String value) {
        return value.replaceAll("\\s+", "");
    }

    public Optional<String> extractQuestionId(Document document) {
        Object questionId = document.getMetadata().get("knowledgeId");
        if (questionId == null) {
            questionId = document.getMetadata().get("question");
        }
        if(questionId instanceof String text && !text.isBlank()){
            return Optional.of(text);
        }
        if(questionId instanceof Number number){
            return Optional.of(String.valueOf(number.longValue()));
        }
        return Optional.empty();
    }

    private boolean isProbablyInsideKnowledgeBase(String query) {
        String normalizedQuery = normalize(query);

        boolean hasSupportedDomain = SUPPORTED_DOMAIN_TERMS.stream()
                .anyMatch(term -> containsDomainTerm(normalizedQuery, term));
        boolean hasUnsupportedDomain = UNSUPPORTED_DOMAIN_TERMS.stream()
                .anyMatch(term -> containsDomainTerm(normalizedQuery, term));

        // A foreign domain must not be admitted just because it shares generic
        // words such as "thread" or "lock" with a Java interview question.
        if (hasUnsupportedDomain && !hasSupportedDomain) {
            return false;
        }
        if (hasSupportedDomain) {
            return true;
        }

        return questionRepository.findAll()
                .stream()
                .flatMap(question -> buildKnowledgeTerms(question).stream())
                .anyMatch(term -> !term.isBlank() && containsDomainTerm(normalizedQuery, term));
    }

    private boolean containsDomainTerm(String normalizedQuery, String term) {
        String normalizedTerm = normalize(term);
        if (normalizedTerm.isBlank()) {
            return false;
        }
        if (normalizedTerm.matches("[a-z0-9+#. ]+")) {
            return Pattern.compile("(?<![a-z])" + Pattern.quote(normalizedTerm) + "(?![a-z])")
                    .matcher(normalizedQuery)
                    .find();
        }
        return normalizedQuery.contains(normalizedTerm);
    }
    private List<String> buildKnowledgeTerms(InterviewQuestion question) {
        List<String> terms = new ArrayList<>();

        terms.add(question.category());
        terms.addAll(question.tags());
        terms.addAll(question.keywords());
        if (question.aiGenerated()) {
            // AI 生成题的原始用户问题就是最可靠的检索入口，尤其是待分类问题。
            terms.add(question.title());
        }

        return terms.stream()
                .map(this::normalize)
                .filter(term -> term.length() >= 2)
                .distinct()
                .toList();
    }
}
