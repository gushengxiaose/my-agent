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
    private final RagKnowledgeService ragKnowledgeService;

    public GeneratedKnowledgeService(GeneratedKnowledgeJpaRepository repository,
                                    GeneratedKnowledgeClassifier classifier,
                                    RagKnowledgeService ragKnowledgeService) {
        this.repository = repository;
        this.classifier = classifier;
        this.ragKnowledgeService = ragKnowledgeService;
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
        InterviewQuestion generated = new InterviewQuestion(
                "ai-generated-" + stableHash(normalizedQuestion),
                1,
                "ai-generated",
                normalizedQuestion,
                category,
                "AI生成",
                List.of("AI生成"),
                List.of("AI生成", category),
                answer.trim(),
                answer.trim(),
                true
        );

        InterviewQuestion saved = repository.save(new GeneratedKnowledgeEntity(generated, Instant.now())).toDomain();
        ragKnowledgeService.indexQuestion(saved);
        return saved;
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
