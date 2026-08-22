package com.cyong.myagent.infrastructure.agent;

import com.cyong.myagent.application.AgentTool;
import com.cyong.myagent.application.AgentToolRequest;
import com.cyong.myagent.application.AgentToolResult;
import com.cyong.myagent.application.AskQuestionService;
import com.cyong.myagent.application.ChatAnswer;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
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

    @Tool(name = "interview_question",
            description = "查询 Java 面试题知识库。输入用户想了解的 Java 面试知识点或问题，返回题目、答案和知识库引用。")
    public ChatAnswer query(@ToolParam(description = "用户想查询的 Java 面试问题") String question) {
        return askQuestionService.ask(question);
    }

    @Override
    public AgentToolResult execute(AgentToolRequest request) {
        ChatAnswer answer = query(request.query());
        return AgentToolResult.success(name(), "Java 面试题处理完成", answer);
    }
}
