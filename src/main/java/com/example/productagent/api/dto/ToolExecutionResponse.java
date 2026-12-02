package com.example.productagent.api.dto;

public record ToolExecutionResponse(
        String name,
        String status,
        String errorCode
) {
}
