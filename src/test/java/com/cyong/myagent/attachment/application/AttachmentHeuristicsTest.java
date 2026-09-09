package com.cyong.myagent.attachment.application;

import com.cyong.myagent.attachment.domain.AttachmentType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttachmentHeuristicsTest {

    @Test
    void shouldClassifyResumeAndExtractJavaSkillsWithoutModel() {
        AttachmentContentAnalysis result = AttachmentHeuristics.analyze(
                "这是我的简历，请根据我简历内容给出一些面试常见的八股",
                "个人简历\n项目经历：使用 Spring Boot、Redis 和 MySQL 完成服务开发"
        );

        assertEquals(AttachmentType.RESUME, result.type());
        assertTrue(result.knowledgePoints().contains("Spring Boot"));
        assertTrue(result.knowledgePoints().contains("Redis"));
        assertTrue(result.knowledgePoints().contains("MySQL"));
        assertTrue(result.candidates().isEmpty());
    }

    @Test
    void shouldExtractQuestionAndAnswerCandidatesForKnowledgeImport() {
        AttachmentContentAnalysis result = AttachmentHeuristics.analyze(
                "这是一份 Redis 面试题，希望充实我们的知识库",
                "问题：Redis 缓存击穿是什么？\n答案：热点 key 失效后大量请求访问数据库。"
        );

        assertEquals(AttachmentType.INTERVIEW_KNOWLEDGE, result.type());
        assertEquals(1, result.candidates().size());
        assertEquals("Redis 缓存击穿是什么？", result.candidates().get(0).title());
    }
}
