package com.cyong.myagent.controller;


import com.cyong.myagent.application.AskQuestionService;
import com.cyong.myagent.application.ChatAnswer;
import com.cyong.myagent.controller.dto.ChatRequest;
import com.cyong.myagent.controller.dto.ChatResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
@Tag(name = "Java 面试问答", description = "基于本地 Java 高频题知识库进行问答")
public class ChatController {
    private final AskQuestionService askQuestionService;
    public ChatController(AskQuestionService askQuestionService) {
        this.askQuestionService = askQuestionService;
    }

    @PostMapping
    @Operation(summary = "Java 高频题问答", description = "先检索本地题库，再生成适合面试复述的答案")
    public ChatResponse chat(@Valid @RequestBody ChatRequest chatRequest) {
        ChatAnswer chatAnswer = askQuestionService.ask(chatRequest.message());
        return new ChatResponse(chatAnswer.answer(), chatAnswer.references());
    }
}
