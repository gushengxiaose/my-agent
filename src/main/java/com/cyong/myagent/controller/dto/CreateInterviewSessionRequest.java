package com.cyong.myagent.controller.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateInterviewSessionRequest(
        @NotBlank @jakarta.validation.constraints.Size(max = 120) String targetRole,
        @NotBlank @jakarta.validation.constraints.Size(max = 120) String direction,
        @NotBlank @jakarta.validation.constraints.Pattern(regexp = "简单|中等|困难") String difficulty,
        @NotNull @Min(1) @Max(20) Integer totalQuestions,
        @jakarta.validation.constraints.Size(max = 4000) String resumeContext
) {
}
