package com.cyong.myagent.infrastructure.weather;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "amap.weather")
public record AmapWeatherProperties(
        String baseUrl,
        String apiKey
) {
}