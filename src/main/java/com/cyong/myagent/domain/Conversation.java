package com.cyong.myagent.domain;

import java.time.Instant;

public record Conversation(
        String id,
        String title,
        ConversationMode mode,
        Instant createdAt,
        Instant updatedAt
) {
    public Conversation {
        createdAt = createdAt == null ? null : createdAt.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        updatedAt = updatedAt == null ? null : updatedAt.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    }
}
