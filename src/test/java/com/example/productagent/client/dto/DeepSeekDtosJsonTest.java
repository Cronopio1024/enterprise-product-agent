package com.example.productagent.client.dto;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DeepSeekDtosJsonTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldSerializeRequestAsExpected() throws Exception {
        DeepSeekChatRequest request = new DeepSeekChatRequest(
                "deepseek-flash",
                List.of(new ChatMessage("user", "知航团队版支持哪些能力？")),
                false,
                1200,
                new ThinkingConfig("disabled")
        );

        String json = objectMapper.writeValueAsString(request);
        JsonNode root = objectMapper.readTree(json);

        assertEquals("deepseek-flash", root.path("model").asText());
        assertFalse(root.path("stream").asBoolean());
        assertEquals(1200, root.path("max_tokens").asInt());
        assertEquals("disabled", root.path("thinking").path("type").asText());

        JsonNode message = root.path("messages").get(0);
        assertEquals("user", message.path("role").asText());
        assertEquals("知航团队版支持哪些能力？", message.path("content").asText());

        assertFalse(root.has("maxTokens"));
        assertFalse(root.has("connectTimeout"));
        assertFalse(root.has("apiKey"));
    }

    @Test
    void shouldDeserializeResponse() throws Exception {
        String json = """
                {
                  "id": "ignored-field",
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": "模型回答"
                      },
                      "finish_reason": "stop",
                      "extra": "ignored"
                    }
                  ],
                  "usage": {
                    "prompt_tokens": 10,
                    "completion_tokens": 20
                  }
                }
                """;

        DeepSeekChatResponse response =
                objectMapper.readValue(json, DeepSeekChatResponse.class);

        Choice choice = response.choices().get(0);

        assertEquals("assistant", choice.message().role());
        assertEquals("模型回答", choice.message().content());
        assertEquals("stop", choice.finishReason());
    }
}