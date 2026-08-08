package com.cyong.myagent.controller.dto;

import com.cyong.myagent.application.QuestionReference;

import java.util.List;

public record ChatResponse(String answer, List<QuestionReference> references) {
}
