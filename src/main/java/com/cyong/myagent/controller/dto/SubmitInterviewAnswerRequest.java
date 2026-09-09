package com.cyong.myagent.controller.dto;

import jakarta.validation.constraints.NotBlank;

public record SubmitInterviewAnswerRequest(@NotBlank String answer) {
}
