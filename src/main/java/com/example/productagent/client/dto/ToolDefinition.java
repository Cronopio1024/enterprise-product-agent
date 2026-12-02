package com.example.productagent.client.dto;

public record ToolDefinition(
        String type,
        FunctionDefinition function
) {
}
