package com.cyong.myagent.application;

public record WeatherInfo(
        String city,
        String weather,
        String temperature,
        String windDirection,
        String windPower,
        String humidity,
        String reportTime
) {
}