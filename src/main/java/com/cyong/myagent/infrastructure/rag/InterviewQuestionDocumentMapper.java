package com.cyong.myagent.infrastructure.rag;

import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class InterviewQuestionDocumentMapper {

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
                .id(String.valueOf(question.id()))
                .text(text)
                .metadata(Map.of(
                        "question", question.id(),
                        "title", question.title(),
                        "category", question.category(),
                        "tags", String.join(",", question.tags()),
                        "keywords", String.join(",", question.keywords())
                ))
                .build();
    }
}
