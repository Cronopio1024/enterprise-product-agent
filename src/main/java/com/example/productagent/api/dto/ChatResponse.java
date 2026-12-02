package com.example.productagent.api.dto;

import java.util.List;

public record ChatResponse(
        String conversationId,
        String answer,
        List<SourceResponse> sources,
        List<ToolExecutionResponse> toolExecutions
) {
}
