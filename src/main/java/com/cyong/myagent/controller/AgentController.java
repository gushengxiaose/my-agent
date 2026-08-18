package com.cyong.myagent.controller;

import com.cyong.myagent.application.AgentReply;
import com.cyong.myagent.application.AgentService;
import com.cyong.myagent.controller.dto.AgentResponse;
import com.cyong.myagent.controller.dto.ChatRequest;
import com.cyong.myagent.controller.dto.ChatResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    @PostMapping("/chat")
    public AgentResponse chat(@Valid @RequestBody ChatRequest request) {
        AgentReply reply = agentService.chat(request.message());
        return new AgentResponse(reply.intent(), reply.answer(), reply.references());
    }
}