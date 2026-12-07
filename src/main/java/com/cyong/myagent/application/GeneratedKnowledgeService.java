package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.persistence.GeneratedKnowledgeEntity;
import com.cyong.myagent.infrastructure.persistence.GeneratedKnowledgeJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

@Service
public class GeneratedKnowledgeService {

    private final GeneratedKnowledgeJpaRepository repository;
    private final GeneratedKnowledgeClassifier classifier;

    public GeneratedKnowledgeService(GeneratedKnowledgeJpaRepository repository,
                                    GeneratedKnowledgeClassifier classifier) {
        this.repository = repository;
        this.classifier = classifier;
    }

    @Transactional
    public InterviewQuestion save(String question, String answer) {
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question 不能为空");
        }
        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException("answer 不能为空");
        }

        String normalizedQuestion = question.trim();
        String category = classifier.classify(normalizedQuestion);
        String knowledgeId = "ai-generated-" + stableHash(normalizedQuestion);
        var existing = repository.findById(knowledgeId);
        if (existing.isPresent()) {
            return existing.get().toDomain();
        }
        InterviewQuestion generated = new InterviewQuestion(
                knowledgeId,
                1,
                "ai-generated",
                truncate(normalizedQuestion, 500),
                category,
                "AI生成",
                List.of("AI生成"),
                List.of("AI生成", category),
                answer.trim(),
                answer.trim(),
                true
        );

        InterviewQuestion saved = repository.save(new GeneratedKnowledgeEntity(generated, Instant.now())).toDomain();
        return saved;
    }

    @Transactional
    public GeneratedKnowledgeReview saveImported(InterviewQuestion question) {
        if (question == null) {
            throw new IllegalArgumentException("导入题目不能为空");
        }
        String title = requireText(question.title(), "导入题目标题不能为空");
        String detailedAnswer = requireText(question.detailedAnswer(), "导入题目答案不能为空");
        String shortAnswer = question.shortAnswer() == null || question.shortAnswer().isBlank()
                ? detailedAnswer
                : question.shortAnswer().trim();
        String sourceFile = requireText(question.sourceFile(), "导入来源不能为空");
        String knowledgeId = "user-upload-" + stableHash(sourceFile + "\n" + title);
        var existing = repository.findById(knowledgeId);
        if (existing.isPresent()) {
            return existing.get().toReview();
        }

        String category = question.category() == null || question.category().isBlank()
                ? classifier.classify(title)
                : question.category().trim();
        InterviewQuestion imported = new InterviewQuestion(
                knowledgeId,
                Math.max(1, question.displayOrder()),
                truncate(sourceFile, 200),
                truncate(title, 500),
                truncate(category, 120),
                truncate(question.difficult() == null || question.difficult().isBlank()
                        ? "待审核"
                        : question.difficult().trim(), 32),
                boundedItems(question.tags(), 500),
                boundedItems(question.keywords(), 1000),
                truncate(shortAnswer, Integer.MAX_VALUE),
                detailedAnswer,
                true
        );
        return repository.save(new GeneratedKnowledgeEntity(imported, Instant.now())).toReview();
    }

    @Transactional(readOnly = true)
    public List<GeneratedKnowledgeReview> findByStatus(KnowledgeReviewStatus status) {
        return repository.findAllByStatusOrderByCreatedAtAsc(status).stream()
                .map(GeneratedKnowledgeEntity::toReview)
                .toList();
    }

    @Transactional(readOnly = true)
    public GeneratedKnowledgeReview findById(String id) { return findEntity(id).toReview(); }

    @Transactional
    public GeneratedKnowledgeReview approve(String id, String reviewer) {
        GeneratedKnowledgeEntity entity = findEntity(id);
        entity.approve(normalizeReviewer(reviewer), Instant.now());
        GeneratedKnowledgeEntity saved = repository.save(entity);
        // The publisher only sees this durable queue entry after this transaction commits.
        return saved.toReview();
    }

    @Transactional
    public GeneratedKnowledgeReview reject(String id, String reviewer) {
        GeneratedKnowledgeEntity entity = findEntity(id);
        entity.reject(normalizeReviewer(reviewer), Instant.now());
        return repository.save(entity).toReview();
    }

    private GeneratedKnowledgeEntity findEntity(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("知识库 ID 不能为空");
        }
        return repository.findById(id.trim())
                .orElseThrow(() -> new GeneratedKnowledgeNotFoundException(id));
    }

    private String normalizeReviewer(String reviewer) {
        if (reviewer == null || reviewer.isBlank()) {
            throw new InvalidReviewerException();
        }
        if (reviewer.trim().length() > 120) throw new IllegalArgumentException("审核人不能超过120字符");
        return reviewer.trim();
    }

    private String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private String truncate(String value, int maxLength) {
        String normalized = value == null ? "" : value.trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
    }

    private List<String> boundedItems(List<String> values, int maxLength) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        List<String> result = new java.util.ArrayList<>();
        int used = 0;
        for (String value : values) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String normalized = value.trim();
            int separatorLength = result.isEmpty() ? 0 : 1;
            int remaining = maxLength - used - separatorLength;
            if (remaining <= 0) {
                break;
            }
            String bounded = truncate(normalized, remaining);
            if (bounded.isBlank()) {
                break;
            }
            result.add(bounded);
            used += separatorLength + bounded.length();
            if (bounded.length() < normalized.length()) {
                break;
            }
        }
        return List.copyOf(result);
    }

    private String stableHash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 12);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("无法生成知识库 ID", exception);
        }
    }
}
