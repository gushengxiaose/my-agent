package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.application.GeneratedKnowledgeReview;
import com.cyong.myagent.application.KnowledgeAlreadyReviewedException;
import com.cyong.myagent.application.KnowledgeReviewStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private KnowledgeReviewStatus status;

    @Column(name = "reviewed_by", length = 120)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @jakarta.persistence.Version
    private Long version;

    @Column(name = "publication_state", nullable = false, length = 24)
    private String publicationState = "NOT_APPROVED";
    @Column(name = "publication_error", length = 64)
    private String publicationError;

    public String getId() { return id; }
    public String getPublicationState() { return publicationState; }
    public void publicationSucceeded() { publicationState = "INDEXED"; publicationError = null; }
    public void publicationFailed(String reason) { publicationState = "RETRY_PENDING"; publicationError = reason; }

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
        this.status = KnowledgeReviewStatus.PENDING_REVIEW;
    }

    public void approve(String reviewer, Instant reviewedAt) {
        ensurePending();
        this.status = KnowledgeReviewStatus.APPROVED;
        this.publicationState = "RETRY_PENDING";
        this.reviewedBy = reviewer;
        this.reviewedAt = reviewedAt;
    }

    public void reject(String reviewer, Instant reviewedAt) {
        ensurePending();
        this.status = KnowledgeReviewStatus.REJECTED;
        this.reviewedBy = reviewer;
        this.reviewedAt = reviewedAt;
    }

    public KnowledgeReviewStatus getStatus() {
        return status;
    }

    private void ensurePending() {
        if (status != KnowledgeReviewStatus.PENDING_REVIEW) {
            throw new KnowledgeAlreadyReviewedException(status);
        }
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

    public GeneratedKnowledgeReview toReview() {
        return new GeneratedKnowledgeReview(
                id,
                title,
                category,
                shortAnswer,
                detailedAnswer,
                split(tagsCsv),
                split(keywordsCsv),
                status,
                createdAt,
                reviewedBy,
                reviewedAt, publicationState, publicationError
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
