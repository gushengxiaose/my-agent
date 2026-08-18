package com.cyong.myagent.application;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AgentService {

    private final AgentIntentClassifier intentClassifier;
    private final AskQuestionService askQuestionService;
    private final TimeService timeService;
    private final WeatherService weatherService;

    public AgentService(AgentIntentClassifier intentClassifier,
                        AskQuestionService askQuestionService,
                        TimeService timeService,
                        WeatherService weatherService) {
        this.intentClassifier = intentClassifier;
        this.askQuestionService = askQuestionService;
        this.timeService = timeService;
        this.weatherService = weatherService;
    }

    public AgentReply chat(String message) {
        AgentIntent intent = intentClassifier.classify(message);

        return switch (intent) {
            case JAVA_INTERVIEW -> {
                ChatAnswer chatAnswer = askQuestionService.ask(message);
                yield new AgentReply(intent, chatAnswer.answer(), chatAnswer.references());
            }
            case TIME -> new AgentReply(intent, timeService.currentTime(), List.of());
            case WEATHER -> new AgentReply(intent, weatherService.queryWeather(message), List.of());
            case UNKNOWN -> new AgentReply(intent, "我目前主要支持 Java 面试题问答、时间查询和天气查询。", List.of());
        };
    }
}