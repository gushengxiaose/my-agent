package com.cyong.myagent.controller;

import com.cyong.myagent.application.AgentRunDetail;
import com.cyong.myagent.application.AgentRunMetrics;
import com.cyong.myagent.application.AgentRunService;
import com.cyong.myagent.application.AgentToolRegistry;
import com.cyong.myagent.controller.dto.AgentRunFeedbackRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;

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

    @PostMapping("/runs/{runId}/feedback")
    @Operation(summary = "记录回答反馈", description = "记录用户对本次回答是否有帮助，用于计算用户反馈有帮助率")
    public void feedback(@PathVariable String runId,
                         @Valid @RequestBody AgentRunFeedbackRequest request) {
        agentRunService.recordFeedback(runId, request.helpful());
    }

    @GetMapping("/metrics")
    @Operation(summary = "查询 Agent 运行指标", description = "查询运行成功率、题库依据率、模型生成率、耗时和用户反馈有帮助率")
    public AgentRunMetrics metrics() {
        return agentRunService.metrics();
    }

    @GetMapping("/tools")
    @Operation(summary = "查询 Agent 工具清单")
    public List<AgentToolRegistry.AgentToolDescriptor> listTools() {
        return agentToolRegistry.list();
    }
}
