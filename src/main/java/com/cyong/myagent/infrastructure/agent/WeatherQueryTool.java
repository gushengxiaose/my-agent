package com.cyong.myagent.infrastructure.agent;

import com.cyong.myagent.application.AgentTool;
import com.cyong.myagent.application.AgentToolRequest;
import com.cyong.myagent.application.AgentToolResult;
import com.cyong.myagent.application.WeatherService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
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

    @Tool(name = "weather_query", description = "查询指定城市的实时天气。")
    public String queryWeather(@ToolParam(description = "城市名称，例如北京、上海或杭州") String city) {
        return weatherService.queryWeather(city);
    }

    @Override
    public AgentToolResult execute(AgentToolRequest request) {
        return AgentToolResult.success(name(), "天气查询完成", queryWeather(request.query()));
    }
}
