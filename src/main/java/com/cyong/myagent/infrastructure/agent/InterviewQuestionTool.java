package com.cyong.myagent.infrastructure.agent;

import com.cyong.myagent.application.AgentTool;
import com.cyong.myagent.application.AgentToolRequest;
import com.cyong.myagent.application.AgentToolResult;
import com.cyong.myagent.application.AskQuestionService;
import com.cyong.myagent.application.ChatAnswer;
import org.springframework.stereotype.Component;

@Component
public class InterviewQuestionTool implements AgentTool {

    private final AskQuestionService askQuestionService;

    public InterviewQuestionTool(AskQuestionService askQuestionService) {
        this.askQuestionService = askQuestionService;
    }

    @Override
    public String name() {
        return "interview_question";
    }

    @Override
    public String description() {
        return "查询 Java 面试题知识库，并生成基于题库的面试回答";
    }

    @Override
    public AgentToolResult execute(AgentToolRequest request) {
        ChatAnswer answer = askQuestionService.ask(request.query());
        return AgentToolResult.success(name(), "Java 面试题处理完成", answer);
    }
}
