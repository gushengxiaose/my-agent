package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.application.QuestionReference;
import com.cyong.myagent.domain.ConversationMessage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "chat_messages")
public class ChatMessageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conversation_id", nullable = false, length = 36)
    private String conversationId;

    @Column(nullable = false, length = 20)
    private String role;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String content;

    @Column(name = "references_json", columnDefinition = "LONGTEXT")
    private String referencesJson;

    @Column(name = "ai_generated", nullable = false)
    private boolean aiGenerated;

    @Column(name = "run_id", length = 36)
    private String runId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ChatMessageEntity() {
    }

    public ChatMessageEntity(ConversationMessage message, String referencesJson) {
        this.conversationId = message.conversationId();
        this.role = message.role();
        this.content = message.content();
        this.referencesJson = referencesJson;
        this.aiGenerated = message.aiGenerated();
        this.runId = message.runId();
        this.createdAt = message.createdAt();
    }

    public ConversationMessage toDomain(List<QuestionReference> references) {
        return new ConversationMessage(id, conversationId, role, content, references, createdAt, aiGenerated, runId);
    }

    public Long getId() {
        return id;
    }

    public String getReferencesJson() {
        return referencesJson;
    }

    public boolean isAiGenerated() {
        return aiGenerated;
    }

    public String getRunId() {
        return runId;
    }
}
