package com.cyong.myagent.application;

public interface WeatherClient {
    WeatherInfo queryLiveWeather(String cityAdcode);
}