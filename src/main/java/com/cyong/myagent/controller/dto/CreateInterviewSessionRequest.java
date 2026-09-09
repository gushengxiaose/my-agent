package com.cyong.myagent.controller.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateInterviewSessionRequest(
        @NotBlank String targetRole,
        @NotBlank String direction,
        @NotBlank String difficulty,
        @NotNull @Min(1) @Max(20) Integer totalQuestions
) {
}
