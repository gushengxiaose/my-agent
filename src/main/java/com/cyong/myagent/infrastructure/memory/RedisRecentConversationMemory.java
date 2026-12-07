package com.cyong.myagent.infrastructure.memory;

import com.cyong.myagent.application.RecentConversationMemory;
import com.cyong.myagent.domain.ConversationMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** MySQL's committed timestamp is the watermark. Lua makes reads and CAS appends atomic. */
@Component
public class RedisRecentConversationMemory implements RecentConversationMemory {
    private static final Logger log = LoggerFactory.getLogger(RedisRecentConversationMemory.class);
    private static final String KEY_PREFIX = "my-agent:conversation:";
    private static final DefaultRedisScript<List> READ = new DefaultRedisScript<>("""
        if redis.call('GET', KEYS[2]) ~= ARGV[1] then return {} end
        return redis.call('LRANGE', KEYS[1], 0, -1)
        """, List.class);
    private static final DefaultRedisScript<Long> REPLACE = new DefaultRedisScript<>("""
        local old = redis.call('GET', KEYS[2])
        if old and tonumber(old) > tonumber(ARGV[1]) then return 0 end
        redis.call('DEL', KEYS[1])
        for i = 3, #ARGV do redis.call('RPUSH', KEYS[1], ARGV[i]) end
        redis.call('SET', KEYS[2], ARGV[1], 'EX', ARGV[2])
        redis.call('EXPIRE', KEYS[1], ARGV[2])
        return 1
        """, Long.class);
    private static final DefaultRedisScript<Long> APPEND = new DefaultRedisScript<>("""
        if redis.call('GET', KEYS[2]) ~= ARGV[1] then
            redis.call('DEL', KEYS[1], KEYS[2])
            return 0
        end
        for i = 5, #ARGV do redis.call('RPUSH', KEYS[1], ARGV[i]) end
        redis.call('LTRIM', KEYS[1], -tonumber(ARGV[4]), -1)
        redis.call('SET', KEYS[2], ARGV[2], 'EX', ARGV[3])
        redis.call('EXPIRE', KEYS[1], ARGV[3])
        return 1
        """, Long.class);
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final int maxMessages;
    private final Duration ttl;
    public RedisRecentConversationMemory(StringRedisTemplate redis, ObjectMapper mapper,
            @Value("${my-agent.memory.redis.max-messages:20}") int maxMessages,
            @Value("${my-agent.memory.redis.ttl:7d}") Duration ttl) {
        this.redis = redis; this.mapper = mapper; this.maxMessages = Math.max(1, maxMessages); this.ttl = ttl;
    }
    @Override public List<ConversationMessage> get(String id) { return List.of(); }
    @Override public List<ConversationMessage> get(String id, Instant committedAt) {
        try {
            List<?> values = redis.execute(READ, keys(id), watermark(committedAt));
            if (values == null) return List.of();
            List<ConversationMessage> result = new ArrayList<>();
            for (Object value : values) result.add(mapper.readValue(String.valueOf(value), ConversationMessage.class));
            return List.copyOf(result);
        } catch (Exception error) { log.warn("Redis history unavailable; using MySQL"); return List.of(); }
    }
    @Override public void replace(String id, List<ConversationMessage> messages) {
        if (messages == null || messages.isEmpty()) return;
        try {
            var bounded = messages.subList(Math.max(0, messages.size() - maxMessages), messages.size());
            List<String> args = new ArrayList<>(List.of(watermark(bounded.get(bounded.size()-1).createdAt()), ttlSeconds()));
            for (var message : bounded) args.add(mapper.writeValueAsString(message));
            redis.execute(REPLACE, keys(id), args.toArray());
        } catch (Exception error) { log.warn("Redis history replacement deferred"); }
    }
    // Callers without a known prior watermark must invalidate instead of risking a partial history.
    @Override public void append(String id, List<ConversationMessage> messages) { delete(id); }
    @Override public void append(String id, List<ConversationMessage> messages, Instant expectedPrevious) {
        if (messages == null || messages.isEmpty()) return;
        try {
            List<String> args = new ArrayList<>(List.of(watermark(expectedPrevious),
                    watermark(messages.get(messages.size()-1).createdAt()), ttlSeconds(), String.valueOf(maxMessages)));
            for (var message : messages) args.add(mapper.writeValueAsString(message));
            redis.execute(APPEND, keys(id), args.toArray());
        } catch (Exception error) { log.warn("Redis append unavailable; committed watermark forces MySQL recovery"); }
    }
    @Override public void delete(String id) {
        try { redis.delete(keys(id)); } catch (RuntimeException error) { log.warn("Redis invalidation deferred"); }
    }
    private List<String> keys(String id) { String key = KEY_PREFIX + id; return List.of(key, key + ":watermark"); }
    private String ttlSeconds() { return String.valueOf(Math.max(1, ttl.toSeconds())); }
    private String watermark(Instant time) {
        return String.valueOf(Math.addExact(Math.multiplyExact(time.getEpochSecond(), 1_000_000L), time.getNano() / 1000));
    }
}
