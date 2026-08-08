package com.cyong.myagent.controller;


import com.cyong.myagent.application.AskQuestionService;
import com.cyong.myagent.application.ChatAnswer;
import com.cyong.myagent.controller.dto.ChatRequest;
import com.cyong.myagent.controller.dto.ChatResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final AskQuestionService askQuestionService;
    public ChatController(AskQuestionService askQuestionService) {
        this.askQuestionService = askQuestionService;
    }
    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatRequest chatRequest) {
        ChatAnswer chatAnswer = askQuestionService.ask(chatRequest.message());
        return new ChatResponse(chatAnswer.answer(), chatAnswer.references());
    }
}
