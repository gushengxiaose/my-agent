package com.cyong.myagent.domain;

import java.time.Instant;

public record Conversation(
        String id,
        String title,
        ConversationMode mode,
        Instant createdAt,
        Instant updatedAt
) {
}
