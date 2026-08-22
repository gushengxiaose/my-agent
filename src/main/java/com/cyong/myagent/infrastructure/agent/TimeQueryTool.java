package com.cyong.myagent.infrastructure.agent;

import com.cyong.myagent.application.AgentTool;
import com.cyong.myagent.application.AgentToolRequest;
import com.cyong.myagent.application.AgentToolResult;
import com.cyong.myagent.application.TimeService;
import org.springframework.stereotype.Component;

@Component
public class TimeQueryTool implements AgentTool {

    private final TimeService timeService;

    public TimeQueryTool(TimeService timeService) {
        this.timeService = timeService;
    }

    @Override
    public String name() {
        return "time_query";
    }

    @Override
    public String description() {
        return "查询当前本地时间";
    }

    @Override
    public AgentToolResult execute(AgentToolRequest request) {
        return AgentToolResult.success(name(), "时间查询完成", timeService.currentTime());
    }
}
