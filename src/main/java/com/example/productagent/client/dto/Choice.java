package com.example.productagent.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Choice(
        ChatMessage message,
        @JsonProperty("finish_reason") String finishReason
) {
}