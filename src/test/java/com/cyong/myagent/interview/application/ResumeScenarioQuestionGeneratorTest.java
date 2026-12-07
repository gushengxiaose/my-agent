package com.cyong.myagent.interview.application;

import com.cyong.myagent.application.AgentRunContextHolder;
import com.cyong.myagent.application.ExternalCalls;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ResumeScenarioQuestionGeneratorTest {
    private static final String RESUME = "负责 RabbitMQ 消费去重和失败重试，也维护 HashMap 查询缓存。";
    private static final String QUESTION = "假设 RabbitMQ 消费者提交后未发 ACK，任务再次投递，你怎么避免重复处理？";
    private static final String MODEL_OUTPUT = """
            {
              "resumeEvidence": "负责 RabbitMQ 消费去重和失败重试",
              "topic": "RabbitMQ",
              "question": "%s",
              "keyPoints": ["幂等键", "数据库事务"],
              "rubric": "说明幂等记录与业务写入应原子提交，也可使用带唯一约束的业务记录。"
            }
            """.formatted(QUESTION);
    private final InterviewQuestionSelector.SelectionCriteria criteria =
            new InterviewQuestionSelector.SelectionCriteria("Java 后端", "Java 集合",
                    "中等", Set.of("hashmap"), List.of(), "Java 集合");
    private final ChatModel model = mock(ChatModel.class);
    private final List<ResumeScenarioQuestionGenerator.AskedQuestion> asked = List.of(
            new ResumeScenarioQuestionGenerator.AskedQuestion("Java 集合", "HashMap 如何扩容？"));

    @Test
    void createsAGradableQuestionFromAResumeTopicWithoutABankMatch() {
        try {
            when(model.call(any(Prompt.class))).thenAnswer(call -> {
                Prompt prompt = call.getArgument(0);
                assertTrue(prompt.getContents().contains(RESUME));
                assertTrue(prompt.getContents().contains("HashMap 如何扩容？"));
                return response(MODEL_OUTPUT);
            });
            var question = generate(asked).orElseThrow();
            assertEquals(QUESTION, question.title());
            assertEquals("RabbitMQ", question.category());
            assertEquals(List.of("幂等键", "数据库事务"), question.keywords());
        } finally {
            verify(model).call(any(Prompt.class));
        }
    }

    @Test
    void rejectsUnlistedTopicsRepeatedTopicsAndInvalidResponses() {
        when(model.call(any(Prompt.class))).thenReturn(
                response(MODEL_OUTPUT.replace("RabbitMQ", "Kafka")),
                response(MODEL_OUTPUT.replace("负责 RabbitMQ 消费去重和失败重试", "维护 HashMap 查询缓存")
                        .replace("RabbitMQ", "HashMap")),
                response(MODEL_OUTPUT.replace(QUESTION, "HashMap 如何扩容？")),
                response(MODEL_OUTPUT.replace("\"数据库事务\"", "\"幂等键\"")),
                response("invalid JSON"));

        for (int attempt = 0; attempt < 5; attempt++) {
            assertTrue(generate(asked).isEmpty());
        }
    }

    private java.util.Optional<com.cyong.myagent.domain.InterviewQuestion> generate(
            List<ResumeScenarioQuestionGenerator.AskedQuestion> history) {
        var calls = new ExternalCalls(new AgentRunContextHolder(), Duration.ofSeconds(5), Duration.ofSeconds(5));
        try {
            var generator = new ResumeScenarioQuestionGenerator(ChatClient.builder(model), calls, new ObjectMapper());
            return generator.generate(RESUME, criteria, history);
        } finally {
            calls.close();
        }
    }

    private ChatResponse response(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }
}
