package com.cyong.myagent.infrastructure.memory;

import com.cyong.myagent.domain.ConversationMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_DEPENDENCY_IT", matches = "true")
class RedisMemoryIT {
    @Test void staleWatermarkRequiresMySqlReloadAndLateReplacementCannotOverwriteNewerHistory() {
        var factory = new LettuceConnectionFactory(new RedisStandaloneConfiguration("127.0.0.1", 16379),
                LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(2)).build());
        factory.afterPropertiesSet(); factory.start();
        var redis = new StringRedisTemplate(factory);
        var memory = new RedisRecentConversationMemory(redis, new ObjectMapper().findAndRegisterModules(), 4, Duration.ofMinutes(1));
        String id = "it-" + UUID.randomUUID();
        var first = message(id, 1); var second = message(id, 2); var third = message(id, 3);
        try {
            memory.replace(id, List.of(first));
            assertEquals(1, memory.get(id, first.createdAt()).size());
            // MySQL advanced while a Redis append was unavailable; the retained list must not be trusted.
            assertTrue(memory.get(id, second.createdAt()).isEmpty());
            memory.replace(id, List.of(first, second));
            memory.replace(id, List.of(first));
            assertEquals(2, memory.get(id, second.createdAt()).size());
            memory.append(id, List.of(third), second.createdAt());
            assertEquals(3, memory.get(id, third.createdAt()).size());
            // A concurrent request with an obsolete watermark invalidates instead of caching a partial exchange.
            memory.append(id, List.of(third), first.createdAt());
            assertTrue(memory.get(id, third.createdAt()).isEmpty());
            memory.replace(id, List.of(first, second, third));
            assertEquals(3, memory.get(id, third.createdAt()).size());
            assertTrue(redis.getExpire("my-agent:conversation:" + id) > 0);
            assertTrue(redis.getExpire("my-agent:conversation:" + id + ":watermark") > 0);
        } finally { memory.delete(id); factory.destroy(); }
    }
    private ConversationMessage message(String id, int sequence) {
        return new ConversationMessage((long) sequence, id, "assistant", "m" + sequence, List.of(),
                Instant.parse("2026-09-28T00:00:00Z").plusSeconds(sequence));
    }
}
