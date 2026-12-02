package com.example.productagent.api.dto;

import java.time.Instant;
import java.util.List;

public record HistoryMessageResponse(
        Long id,
        String role,
        String content,
        List<SourceResponse> sources,
        List<ToolExecutionResponse> toolExecutions,
        Instant createdAt
) {
}
