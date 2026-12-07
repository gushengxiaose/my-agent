package com.cyong.myagent.controller.dto;

import jakarta.validation.constraints.NotBlank;

public record SubmitInterviewAnswerRequest(@NotBlank @jakarta.validation.constraints.Size(max = 8000) String answer) {
}
