package com.cyong.myagent.infrastructure.knowledge;

import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.domain.InterviewQuestion;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Repository
public class MarkdownQuestionRepository implements QuestionRepository {
    private final List<InterviewQuestion> questions;
    public MarkdownQuestionRepository() {
        this.questions = loadQuestions();
    }
    @Override
    public List<InterviewQuestion> findAll() {
        return questions;
    }

    private List<InterviewQuestion> loadQuestions() {
        Resource resource = new ClassPathResource(
                "knowledge/Java-interview-question.md"
        );
        if(!resource.exists()) {
            throw new IllegalStateException("题库不存在：" + "knowledge/Java-interview-question.md");
        }
        try{
            byte[] bytes = resource.getInputStream().readAllBytes();
            String markdown = new String(bytes, StandardCharsets.UTF_8);

            List<InterviewQuestion> result = MarkdownQuestionParser.parse(markdown);

            if(result.isEmpty()) {
                throw new IllegalStateException("题库文件中没有题目");
            }
            return result;
        }catch (Exception e) {
            throw new IllegalStateException("无法读取题库文件", e);
        }
    }
}
