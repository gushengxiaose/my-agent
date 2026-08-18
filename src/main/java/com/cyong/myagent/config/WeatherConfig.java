package com.cyong.myagent.config;

import com.cyong.myagent.infrastructure.weather.AmapWeatherProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(AmapWeatherProperties.class)
public class WeatherConfig {
}