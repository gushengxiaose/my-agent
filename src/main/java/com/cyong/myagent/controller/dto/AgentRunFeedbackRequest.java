package com.cyong.myagent.controller.dto;

import jakarta.validation.constraints.NotNull;

public record AgentRunFeedbackRequest(
        @NotNull Boolean helpful
) {
}
