package com.cyong.myagent.attachment.application;

import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.domain.InterviewQuestion;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AttachmentRecommendationServiceTest {

    @Test
    void shouldRankQuestionsBySkillsExtractedFromJobPosting() {
        QuestionRepository repository = () -> List.of(
                question("redis-1", 1, "Redis 缓存击穿如何解决？", "Redis", List.of("Redis", "缓存击穿")),
                question("jvm-1", 2, "JVM 的类加载过程是什么？", "JVM", List.of("JVM", "类加载")),
                question("mysql-1", 3, "MySQL 索引为什么使用 B+ 树？", "MySQL", List.of("MySQL", "索引"))
        );
        AttachmentProperties properties = new AttachmentProperties();
        properties.setRecommendationLimit(2);
        AttachmentRecommendationService service = new AttachmentRecommendationService(repository, properties);

        List<AttachmentRecommendation> result = service.recommend(
                "要求熟悉 Redis 缓存击穿与 MySQL 索引优化",
                List.of("Redis", "MySQL")
        );

        assertEquals(2, result.size());
        assertEquals("redis-1", result.get(0).id());
        assertEquals("mysql-1", result.get(1).id());
    }

    private InterviewQuestion question(String id,
                                       int order,
                                       String title,
                                       String category,
                                       List<String> keywords) {
        return new InterviewQuestion(
                id, order, "test.md", title, category, "中等",
                List.of(category), keywords, "简答", "详答"
        );
    }
}
