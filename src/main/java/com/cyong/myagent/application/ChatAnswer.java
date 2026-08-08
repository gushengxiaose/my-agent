package com.cyong.myagent.application;

import java.util.List;

public record ChatAnswer(String answer, List<QuestionReference> references) {
}
