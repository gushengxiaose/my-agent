package com.cyong.myagent.infrastructure.rag;

import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

@Component
public class InterviewQuestionDocumentMapper implements com.cyong.myagent.application.KnowledgeDocumentFactory {

    public Document toDocument(InterviewQuestion question) {
        String text = """
                标题：%s
                分类：%s
                标签：%s
                简短回答：%s
                详细回答：%s
                """.formatted(
                        question.title(),
                        question.category(),
                        String.join(", ", question.tags()),
                        question.shortAnswer(),
                        question.detailedAnswer()
        );
        return Document.builder()
                .id(UUID.nameUUIDFromBytes(question.id().getBytes(StandardCharsets.UTF_8)).toString())
                .text(text)
                .metadata(Map.of(
                        "knowledgeId", question.id(),
                        "question", question.id(),
                        "displayOrder", question.displayOrder(),
                        "sourceFile", question.sourceFile(),
                        "title", question.title(),
                        "category", question.category(),
                        "tags", String.join(",", question.tags()),
                        "keywords", String.join(",", question.keywords()),
                        "aiGenerated", question.aiGenerated()
                ))
                .build();
    }
}
