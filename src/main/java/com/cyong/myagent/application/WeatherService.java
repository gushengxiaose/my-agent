package com.cyong.myagent.application;

import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class WeatherService {

    private static final Map<String, String> CITY_ADCODE_MAP = Map.of(
            "北京", "110000",
            "上海", "310000",
            "广州", "440100",
            "深圳", "440300",
            "杭州", "330100",
            "成都", "510100",
            "武汉", "420100",
            "南京", "320100"
    );

    private final WeatherClient weatherClient;

    public WeatherService(WeatherClient weatherClient) {
        this.weatherClient = weatherClient;
    }

    public String queryWeather(String message) {
        String cityAdcode = resolveCityAdcode(message);
        WeatherInfo weather = weatherClient.queryLiveWeather(cityAdcode);

        return """
                %s 当前天气：%s，气温 %s℃，%s风 %s级，湿度 %s%%。
                数据发布时间：%s
                """.formatted(
                weather.city(),
                weather.weather(),
                weather.temperature(),
                weather.windDirection(),
                weather.windPower(),
                weather.humidity(),
                weather.reportTime()
        ).trim();
    }

    private String resolveCityAdcode(String message) {
        return CITY_ADCODE_MAP.entrySet()
                .stream()
                .filter(entry -> message.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse("110000");
    }
}