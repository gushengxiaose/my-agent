package com.cyong.myagent.infrastructure.weather;

import com.cyong.myagent.application.WeatherClient;
import com.cyong.myagent.application.WeatherInfo;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
public class AmapWeatherClient implements WeatherClient {

    private final RestClient restClient;
    private final AmapWeatherProperties properties;

    public AmapWeatherClient(RestClient.Builder restClientBuilder,
                             AmapWeatherProperties properties) {
        this.restClient = restClientBuilder
                .baseUrl(properties.baseUrl())
                .build();
        this.properties = properties;
    }

    @Override
    public WeatherInfo queryLiveWeather(String cityAdcode) {
        AmapWeatherResponse response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/v3/weather/weatherInfo")
                        .queryParam("key", properties.apiKey())
                        .queryParam("city", cityAdcode)
                        .queryParam("extensions", "base")
                        .queryParam("output", "JSON")
                        .build())
                .retrieve()
                .body(AmapWeatherResponse.class);

        if (response == null || !"1".equals(response.status()) || response.lives().isEmpty()) {
            throw new IllegalStateException("天气查询失败");
        }

        AmapWeatherResponse.LiveWeather live = response.lives().get(0);

        return new WeatherInfo(
                live.city(),
                live.weather(),
                live.temperature(),
                live.winddirection(),
                live.windpower(),
                live.humidity(),
                live.reporttime()
        );
    }

    private record AmapWeatherResponse(
            String status,
            String count,
            String info,
            String infocode,
            List<LiveWeather> lives
    ) {
        private record LiveWeather(
                String province,
                String city,
                String adcode,
                String weather,
                String temperature,
                String winddirection,
                String windpower,
                String humidity,
                String reporttime
        ) {
        }
    }
}