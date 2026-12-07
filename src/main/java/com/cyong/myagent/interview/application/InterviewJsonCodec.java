package com.cyong.myagent.interview.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class InterviewJsonCodec {

    private final ObjectMapper objectMapper;

    public InterviewJsonCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("面试结构化数据序列化失败", exception);
        }
    }

    public List<String> readStrings(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            JavaType type = objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, String.class);
            return objectMapper.readValue(json, type);
        } catch (Exception ignored) {
            return List.of();
        }
    }

    com.cyong.myagent.domain.InterviewQuestion readScenarioQuestion(String json) {
        try {
            return objectMapper.readValue(json, com.cyong.myagent.domain.InterviewQuestion.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("无法读取已保存的场景题及评分依据", exception);
        }
    }

    public Map<String, Double> readScores(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            JavaType type = objectMapper.getTypeFactory()
                    .constructMapType(LinkedHashMap.class, String.class, Double.class);
            return objectMapper.readValue(json, type);
        } catch (Exception ignored) {
            return Map.of();
        }
    }
}
