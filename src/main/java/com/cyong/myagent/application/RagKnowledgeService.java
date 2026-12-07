package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(RagKnowledgeService.class);
    // Oversample before lexical reranking so a semantically related topic
    // cannot occupy the entire candidate pool and hide an exact title match.
    private static final int CANDIDATE_TOP_K = 20;
    private static final int RESULT_LIMIT = 3;
    private static final int LEXICAL_CANDIDATE_MIN_SCORE = 80;
    private static final int EMBEDDING_BATCH_SIZE = 10;
    private static final double SIMILARITY_THRESHOLD = 0.5;
    private static final Pattern TECH_TERM_PATTERN = Pattern.compile("[a-z0-9+#.]{2,}");
    /**
     * These terms identify a knowledge-base domain, but do not identify a
     * particular question.  A vector hit based only on one of these terms is
     * too broad to use as grounded answer context.
     */
    private static final Set<String> GENERIC_DOMAIN_TERMS = Set.of(
            "java", "jvm", "spring", "spring boot", "springboot", "mysql", "redis",
            "分布式", "微服务", "设计模式", "集合", "并发", "缓存", "面试", "题目", "netty", "mybatis"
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
    private final KnowledgeDocumentFactory documentMapper;
    private final VectorStore vectorStore;
    private final VectorIndexMaintenance indexMaintenance;
    @org.springframework.beans.factory.annotation.Autowired private ExternalCalls externalCalls;

    /**
     * Pre-normalized document fields so lexical scoring does not re-normalize
     * metadata and answer body on every retrieval request.
     */
    private record NormalizedDocument(
            String title,
            String tags,
            String keywords,
            String category,
            String text,
            Document raw
    ) {}

    /**
     * Immutable in-memory snapshot of the knowledge base.  The question set
     * is small (hundreds of entries) and changes only when AI-generated
     * questions are approved, so a volatile immutable reference avoids
     * repeated full-table scans during every retrieval request.
     */
    private record KnowledgeCache(
            List<InterviewQuestion> questions,
            Map<String, InterviewQuestion> questionById,
            List<Document> documents,
            Set<String> knowledgeTerms,
            Map<String, NormalizedDocument> normalizedByKnowledgeId
    ) {}

    private volatile boolean vectorReady;
    private final Object indexLock = new Object();

    private volatile KnowledgeCache cache = new KnowledgeCache(
            List.of(), Map.of(), List.of(), Set.of(), Map.of());

    public RagKnowledgeService(QuestionRepository questionRepository,
                               KnowledgeDocumentFactory documentMapper,
                               VectorStore vectorStore,
                               VectorIndexMaintenance indexMaintenance) {
        this.questionRepository = questionRepository;
        this.documentMapper = documentMapper;
        this.vectorStore = vectorStore;
        this.indexMaintenance = indexMaintenance;
    }

    @PostConstruct
    public void indexKnowledgeBase(){
        List<InterviewQuestion> questions = questionRepository.findAll();
        List<Document> documents = questions
                .stream()
                .map(documentMapper::toDocument)
                .toList();
        Map<String, InterviewQuestion> questionById = questions.stream()
                .collect(Collectors.toUnmodifiableMap(InterviewQuestion::id, question -> question));
        Set<String> knowledgeTerms = questions.stream()
                .flatMap(question -> buildKnowledgeTerms(question).stream())
                .collect(Collectors.toUnmodifiableSet());
        Map<String, NormalizedDocument> normalizedByKnowledgeId = documents.stream()
                .collect(Collectors.toUnmodifiableMap(this::documentKey, this::toNormalizedDocument));
        this.cache = new KnowledgeCache(
                List.copyOf(questions), questionById, List.copyOf(documents), knowledgeTerms,
                normalizedByKnowledgeId);

        synchronizeIndex();
    }

    public void indexQuestion(InterviewQuestion question) {
        // Call only after approval commits. Lexical search remains available if indexing fails.
        publishQuestion(question);
        synchronized (indexLock) {
            try {
                writeDocuments(List.of(documentMapper.toDocument(question)));
            } catch (RuntimeException exception) {
                vectorReady = false;
                throw exception;
            }
        }
    }

    private synchronized void publishQuestion(InterviewQuestion question) {
        Map<String, InterviewQuestion> byId = new HashMap<>(cache.questionById());
        byId.put(question.id(), question);
        List<InterviewQuestion> questions = byId.values().stream()
                .sorted(Comparator.comparing(InterviewQuestion::sourceFile)
                        .thenComparingInt(InterviewQuestion::displayOrder)
                        .thenComparing(InterviewQuestion::id)).toList();
        List<Document> documents = questions.stream().map(documentMapper::toDocument).toList();
        cache = new KnowledgeCache(questions, Map.copyOf(byId), documents,
                questions.stream().flatMap(q -> buildKnowledgeTerms(q).stream())
                        .collect(Collectors.toUnmodifiableSet()),
                documents.stream().collect(Collectors.toUnmodifiableMap(
                        this::documentKey, this::toNormalizedDocument)));
    }

    @org.springframework.scheduling.annotation.Scheduled(
            fixedDelayString = "${my-agent.rag.recovery-delay-ms:60000}", initialDelay = 60000)
    public void retryIndexIfDegraded() {
        if (!vectorReady) synchronizeIndex();
    }

    private void synchronizeIndex() {
        synchronized (indexLock) {
            KnowledgeCache snapshot = cache;
            try {
                List<Document> documents = snapshot.documents();
                for (int start = 0; start < documents.size(); start += EMBEDDING_BATCH_SIZE) {
                    writeDocuments(documents.subList(start, Math.min(start + EMBEDDING_BATCH_SIZE, documents.size())));
                }
                vectorCall(() -> indexMaintenance.deleteStalePoints(cache.questionById().keySet()));
                vectorReady = true;
                log.info("Knowledge index synchronized: documents={}", documents.size());
            } catch (RuntimeException exception) {
                vectorReady = false;
                log.warn("Vector index unavailable; using committed local knowledge: {}", exception.getClass().getSimpleName());
            }
        }
    }

    private <T> T vectorCall(java.util.function.Supplier<T> action) {
        return externalCalls == null ? action.get() : externalCalls.vector(action);
    }
    private void writeDocuments(List<Document> documents) {
        vectorCall(() -> { vectorStore.add(documents); return null; });
    }

    public boolean isVectorReady() { return vectorReady; }
    public int knowledgeCount() { return cache.questionById().size(); }

    public List<Document> retrieve(String query){
        return retrieve(query, cache);
    }

    private List<Document> retrieve(String query, KnowledgeCache snapshot) {
        if(!isProbablyInsideKnowledgeBase(query, snapshot)){
            return List.of();
        }

        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(CANDIDATE_TOP_K)
                .similarityThreshold(SIMILARITY_THRESHOLD)
                .build();
        List<Document> vectorCandidates = List.of();
        if (vectorReady) {
            try {
                vectorCandidates = Objects.requireNonNullElse(vectorCall(() -> vectorStore.similaritySearch(request)), List.of());
            } catch (RuntimeException exception) {
                vectorReady = false;
                log.warn("Vector retrieval failed; continuing lexical search: {}", exception.getClass().getSimpleName());
            }
        }
        Map<String, Document> candidateMap = new LinkedHashMap<>();
        vectorCandidates.stream().filter(document -> snapshot.questionById().containsKey(documentKey(document)))
                .forEach(document -> candidateMap.put(documentKey(document), document));
        snapshot.normalizedByKnowledgeId().values().stream()
                .filter(nd -> calculateLexicalScore(query, nd, false) >= LEXICAL_CANDIDATE_MIN_SCORE)
                .forEach(nd -> candidateMap.putIfAbsent(documentKey(nd.raw()), nd.raw()));

        List<Document> candidates = new ArrayList<>(candidateMap.values());

        return candidates.stream()
                .map(document -> {
                    NormalizedDocument nd = snapshot.normalizedByKnowledgeId().get(documentKey(document));
                    int lexical = nd != null
                            ? calculateLexicalScore(query, nd, false)
                            : calculateLexicalScore(query, document);
                    int specific = nd != null
                            ? calculateLexicalScore(query, nd, true)
                            : calculateSpecificLexicalScore(query, document);
                    return new RankedDocument(document, lexical, specific);
                })
                // Domain-only matches (for example, just "Redis") are not
                // sufficient evidence that this document answers the user's
                // concrete question.  Let ConversationService use its AI
                // fallback when no specific knowledge signal is present.
                .filter(item -> item.specificLexicalScore() > 0)
                .filter(item -> matchesExplicitDomain(query, item.document()))
                .sorted(Comparator
                        .comparingInt(RankedDocument::lexicalScore).reversed()
                        .thenComparing(item -> Objects.requireNonNullElse(item.document().getScore(), 0.0), Comparator.reverseOrder())
                        .thenComparing(item -> documentKey(item.document())))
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
        return score + (specificOnly ? 0 : intentScore(query, title));
    }

    /**
     * Scoring path that uses pre-normalized document fields from the cache,
     * avoiding repeated metadata normalization and answer-body normalization
     * on every retrieval request.
     */
    private int calculateLexicalScore(String query, NormalizedDocument document, boolean specificOnly) {
        int score = 0;
        Set<String> queryTerms = new LinkedHashSet<>(extractQueryTerms(query));
        addMatchingMetadataTerms(queryTerms, query, document.raw());
        for (String term : queryTerms) {
            if (term.isBlank()) {
                continue;
            }
            if (specificOnly && isGenericDomainTerm(term)) {
                continue;
            }
            if (document.title().contains(term)) {
                score += 120;
            }
            if (document.tags().contains(term) || document.keywords().contains(term)) {
                score += 80;
            }
            if (specificOnly) {
                continue;
            }
            if (document.category().contains(term)) {
                score += 30;
            }
            if (document.text().contains(term)) {
                score += 5;
            }
        }
        return score + (specificOnly ? 0 : intentScore(query, document.title()));
    }

    private boolean matchesExplicitDomain(String query, Document document) {
        String normalized = normalize(query);
        String category = metadataValue(document, "category");
        List<String> domains = List.of("mysql", "redis", "spring", "jvm", "netty", "mybatis").stream()
                .filter(domain -> containsDomainTerm(normalized, domain)).toList();
        return domains.isEmpty() || domains.stream().anyMatch(domain -> category.contains(domain)
                || metadataValue(document, "title").contains(domain));
    }

    private int intentScore(String query, String title) {
        String normalized = normalize(query);
        int score = 0;
        String[][] intents = {
                {"类型|有哪些|哪几种|几种|分为", "类型|有哪些|哪几种|几种|分为"},
                {"为什么|为何|作用|用途|需要|引入|解决什么", "为什么|为何|作用|用途|需要|解决了什么"},
                {"如何实现|怎么实现|怎样实现|如何实现一把|下如何实现", "实现|原理"},
                {"区别|不同|比较", "区别|不同|比较"}
        };
        for (String[] intent : intents) {
            if (Pattern.compile(intent[0]).matcher(normalized).find()
                    && Pattern.compile(intent[1]).matcher(title).find()) score += 160;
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

    private NormalizedDocument toNormalizedDocument(Document document) {
        return new NormalizedDocument(
                metadataValue(document, "title"),
                metadataValue(document, "tags"),
                metadataValue(document, "keywords"),
                metadataValue(document, "category"),
                normalize(document.getText()),
                document
        );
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
        KnowledgeCache snapshot = cache;
        Map<String, InterviewQuestion> questionMap = snapshot.questionById();
        return retrieve(query, snapshot)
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
        List<InterviewQuestion> allQuestions = cache.questions();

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
                .filter(question -> question.sourceFile().toLowerCase(Locale.ROOT).startsWith("java-"))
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

    private boolean isProbablyInsideKnowledgeBase(String query, KnowledgeCache snapshot) {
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

        return snapshot.knowledgeTerms().stream()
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
        return normalizedQuery.replaceAll("[的与和及]", "").contains(normalizedTerm.replaceAll("[的与和及]", ""));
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
