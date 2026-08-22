package com.cyong.myagent.controller;

import com.cyong.myagent.application.AgentRunDetail;
import com.cyong.myagent.application.AgentRunService;
import com.cyong.myagent.application.AgentToolRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/agent")
@Tag(name = "Agent Harness", description = "查看 Agent 运行链路和可用工具")
public class AgentRunController {

    private final AgentRunService agentRunService;
    private final AgentToolRegistry agentToolRegistry;

    public AgentRunController(AgentRunService agentRunService,
                              AgentToolRegistry agentToolRegistry) {
        this.agentRunService = agentRunService;
        this.agentToolRegistry = agentToolRegistry;
    }

    @GetMapping("/runs/{runId}")
    @Operation(summary = "查询 Agent 运行详情", description = "查看一次对话的状态、耗时和工具/模型执行步骤")
    public AgentRunDetail findRun(@PathVariable String runId) {
        return agentRunService.findById(runId);
    }

    @GetMapping("/tools")
    @Operation(summary = "查询 Agent 工具清单")
    public List<AgentToolRegistry.AgentToolDescriptor> listTools() {
        return agentToolRegistry.list();
    }
}
