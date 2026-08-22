package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.domain.InterviewQuestion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "ai_generated_knowledge")
public class GeneratedKnowledgeEntity {

    @Id
    @Column(length = 120, nullable = false)
    private String id;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(nullable = false, length = 120)
    private String category;

    @Column(nullable = false, length = 32)
    private String difficulty;

    @Column(nullable = false, length = 200)
    private String sourceFile;

    @Column(nullable = false, length = 500)
    private String tagsCsv;

    @Column(nullable = false, length = 1000)
    private String keywordsCsv;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String shortAnswer;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String detailedAnswer;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected GeneratedKnowledgeEntity() {
    }

    public GeneratedKnowledgeEntity(InterviewQuestion question, Instant createdAt) {
        this.id = question.id();
        this.title = question.title();
        this.category = question.category();
        this.difficulty = question.difficult();
        this.sourceFile = question.sourceFile();
        this.tagsCsv = String.join(",", question.tags());
        this.keywordsCsv = String.join(",", question.keywords());
        this.shortAnswer = question.shortAnswer();
        this.detailedAnswer = question.detailedAnswer();
        this.createdAt = createdAt;
    }

    public InterviewQuestion toDomain() {
        return new InterviewQuestion(
                id,
                1,
                sourceFile,
                title,
                category,
                difficulty,
                split(tagsCsv),
                split(keywordsCsv),
                shortAnswer,
                detailedAnswer,
                true
        );
    }

    private List<String> split(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isBlank())
                .toList();
    }
}
