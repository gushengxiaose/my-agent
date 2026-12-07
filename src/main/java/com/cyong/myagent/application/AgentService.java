package com.cyong.myagent.application;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AgentService {

    private final AgentRouter agentRouter;

    public AgentService(AgentRouter agentRouter) {
        this.agentRouter = agentRouter;
    }

    public AgentReply chat(String message) {
        InputLimits.text(message, "message", 2000);
        AgentRoute route = agentRouter.route(message);
        if (!route.handled()) {
            return new AgentReply(route.intent(),
                    "我目前主要支持 Java 面试题问答、时间查询和天气查询。", List.of());
        }

        AgentToolResult result = agentRouter.execute(route, new AgentToolRequest(message));
        if (!result.success()) {
            return new AgentReply(route.intent(), "暂时无法完成这次查询：" + result.message(), List.of());
        }
        if (result.data() instanceof ChatAnswer chatAnswer) {
            return new AgentReply(route.intent(), chatAnswer.answer(), chatAnswer.references());
        }
        return new AgentReply(route.intent(), String.valueOf(result.data()), List.of());
    }
}
