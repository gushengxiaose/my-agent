package com.cyong.myagent.infrastructure.agent;

import com.cyong.myagent.application.AgentTool;
import com.cyong.myagent.application.AgentToolRequest;
import com.cyong.myagent.application.AgentToolResult;
import com.cyong.myagent.application.WeatherService;
import org.springframework.stereotype.Component;

@Component
public class WeatherQueryTool implements AgentTool {

    private final WeatherService weatherService;

    public WeatherQueryTool(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @Override
    public String name() {
        return "weather_query";
    }

    @Override
    public String description() {
        return "查询指定城市的实时天气";
    }

    @Override
    public AgentToolResult execute(AgentToolRequest request) {
        return AgentToolResult.success(name(), "天气查询完成", weatherService.queryWeather(request.query()));
    }
}
