package com.example.productagent.client.dto;

import java.util.Map;

public record FunctionDefinition(
        String name,
        String description,
        Map<String, Object> parameters
) {
}
