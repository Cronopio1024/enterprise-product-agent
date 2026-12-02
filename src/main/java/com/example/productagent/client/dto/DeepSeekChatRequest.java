package com.example.productagent.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DeepSeekChatRequest(
        String model,
        List<ChatMessage> messages,
        boolean stream,
        @JsonProperty("max_tokens") int maxTokens,
        ThinkingConfig thinking,
        List<ToolDefinition> tools,
        @JsonProperty("tool_choice") String toolChoice
) {
    public DeepSeekChatRequest(
            String model,
            List<ChatMessage> messages,
            boolean stream,
            int maxTokens,
            ThinkingConfig thinking) {
        this(model, messages, stream, maxTokens, thinking, null, null);
    }
}
