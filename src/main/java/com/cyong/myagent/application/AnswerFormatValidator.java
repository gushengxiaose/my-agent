package com.cyong.myagent.application;

import org.springframework.stereotype.Component;

@Component
public class AnswerFormatValidator {

    public boolean isValid(String answer) {
        if (answer == null || answer.isBlank()) {
            return false;
        }

        return answer.contains("核心结论")
                && answer.contains("原理解释")
                && answer.contains("面试回答版本")
                && answer.contains("常见追问");
    }
}