package com.cyong.myagent.application;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class WeatherClientTest {

    @Test
    void shouldReturnWeatherText() {
        WeatherClient weatherClient = mock(WeatherClient.class);
        WeatherService weatherService = new WeatherService(weatherClient);

        given(weatherClient.queryLiveWeather("110000"))
                .willReturn(new WeatherInfo("北京", "晴", "28", "东", "3", "50", "2026-08-17 10:00:00"));

        String result = weatherService.queryWeather("北京天气怎么样？");

        assertTrue(result.contains("北京"));
        assertTrue(result.contains("晴"));
        assertTrue(result.contains("28℃"));
    }
}