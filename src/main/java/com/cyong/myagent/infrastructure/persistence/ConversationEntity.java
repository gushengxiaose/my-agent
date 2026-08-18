package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.domain.Conversation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "chat_conversations")
public class ConversationEntity {

    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 32)
    private String mode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ConversationEntity() {
    }

    public ConversationEntity(Conversation conversation) {
        this.id = conversation.id();
        this.title = conversation.title();
        this.mode = conversation.mode().value();
        this.createdAt = conversation.createdAt();
        this.updatedAt = conversation.updatedAt();
    }

    public Conversation toDomain() {
        return new Conversation(
                id,
                title,
                com.cyong.myagent.domain.ConversationMode.fromValue(mode),
                createdAt,
                updatedAt
        );
    }

    public void touch(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getId() {
        return id;
    }
}
