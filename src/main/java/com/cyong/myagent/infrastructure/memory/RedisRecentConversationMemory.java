package com.cyong.myagent.infrastructure.memory;

import com.cyong.myagent.application.RecentConversationMemory;
import com.cyong.myagent.domain.ConversationMessage;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
public class RedisRecentConversationMemory implements RecentConversationMemory {

    private static final Logger log = LoggerFactory.getLogger(RedisRecentConversationMemory.class);
    private static final String KEY_PREFIX = "my-agent:conversation:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final int maxMessages;
    private final Duration ttl;

    public RedisRecentConversationMemory(StringRedisTemplate redisTemplate,
                                         ObjectMapper objectMapper,
                                         @Value("${my-agent.memory.redis.max-messages:20}") int maxMessages,
                                         @Value("${my-agent.memory.redis.ttl:7d}") Duration ttl) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.maxMessages = maxMessages;
        this.ttl = ttl;
    }

    @Override
    public List<ConversationMessage> get(String conversationId) {
        try {
            List<String> values = redisTemplate.opsForList().range(key(conversationId), 0, -1);
            if (values == null || values.isEmpty()) {
                return List.of();
            }
            return values.stream().map(this::deserialize).toList();
        } catch (RuntimeException exception) {
            log.warn("Redis 读取会话上下文失败，将回源 MySQL: {}", exception.getMessage());
            return List.of();
        }
    }

    @Override
    public void replace(String conversationId, List<ConversationMessage> messages) {
        try {
            String key = key(conversationId);
            redisTemplate.delete(key);
            appendValues(key, messages);
        } catch (RuntimeException exception) {
            log.warn("Redis 回填会话上下文失败: {}", exception.getMessage());
        }
    }

    @Override
    public void append(String conversationId, List<ConversationMessage> messages) {
        try {
            appendValues(key(conversationId), messages);
        } catch (RuntimeException exception) {
            log.warn("Redis 写入会话上下文失败，MySQL 记录不受影响: {}", exception.getMessage());
        }
    }

    @Override
    public void delete(String conversationId) {
        try {
            redisTemplate.delete(key(conversationId));
        } catch (RuntimeException exception) {
            log.warn("Redis 删除会话上下文失败: {}", exception.getMessage());
        }
    }

    private void appendValues(String key, List<ConversationMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        List<String> values = new ArrayList<>(messages.size());
        messages.forEach(message -> values.add(serialize(message)));
        redisTemplate.opsForList().rightPushAll(key, values);
        redisTemplate.opsForList().trim(key, -maxMessages, -1);
        redisTemplate.expire(key, ttl);
    }

    private String key(String conversationId) {
        return KEY_PREFIX + conversationId;
    }

    private String serialize(ConversationMessage message) {
        try {
            return objectMapper.writeValueAsString(message);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("无法序列化会话上下文", exception);
        }
    }

    private ConversationMessage deserialize(String value) {
        try {
            return objectMapper.readValue(value, ConversationMessage.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("无法反序列化会话上下文", exception);
        }
    }
}
