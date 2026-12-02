package com.example.productagent.service;

import com.example.productagent.api.dto.ChatRequest;
import com.example.productagent.client.DeepSeekClient;
import com.example.productagent.client.dto.ChatMessage;
import com.example.productagent.client.dto.Choice;
import com.example.productagent.client.dto.DeepSeekChatResponse;
import com.example.productagent.client.dto.FunctionCall;
import com.example.productagent.client.dto.FunctionDefinition;
import com.example.productagent.client.dto.ToolCall;
import com.example.productagent.client.dto.ToolDefinition;
import com.example.productagent.client.dto.Usage;
import com.example.productagent.config.DeepSeekProperties;
import com.example.productagent.exception.AgentException;
import com.example.productagent.knowledge.KnowledgeService;
import com.example.productagent.knowledge.RetrievalResult;
import com.example.productagent.persistence.entity.ConversationEntity;
import com.example.productagent.persistence.repository.RequestLogRepository;
import com.example.productagent.tool.AgentTool;
import com.example.productagent.tool.ProductInventoryTool;
import com.example.productagent.tool.ToolExecutionResult;
import com.example.productagent.tool.ToolRegistry;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgentServiceFailureTest {

    @Test
    void shouldReturnToolArgumentErrorToModelInsteadOfCallingTool() {
        TestContext context = new TestContext();
        AgentTool tool = context.registerKnownTool();
        when(tool.execute(any(JsonNode.class)))
                .thenThrow(new AssertionError("工具不应接收非法参数"));
        when(context.deepSeekClient.complete(any()))
                .thenReturn(
                        toolResponse("{\"productCode\":"),
                        finalResponse("工具参数无法使用。"));

        var response = context.agentService.chat(
                new ChatRequest(null, "查一下团队版"),
                "33333333-3333-3333-3333-333333333333");

        assertEquals("FAILED", response.toolExecutions().getFirst().status());
        assertEquals(
                "INVALID_TOOL_ARGUMENTS",
                response.toolExecutions().getFirst().errorCode());
        verify(tool, never()).execute(any(JsonNode.class));
    }

    @Test
    void shouldRejectUnknownTool() {
        TestContext context = new TestContext();
        when(context.toolRegistry.find(anyString())).thenReturn(Optional.empty());
        when(context.deepSeekClient.complete(any()))
                .thenReturn(toolResponse("{\"productCode\":\"ZH-TEAM\"}"));

        AgentException exception = assertThrows(
                AgentException.class,
                () -> context.agentService.chat(
                        new ChatRequest(null, "查一下团队版"),
                        "44444444-4444-4444-4444-444444444444"));

        assertEquals("UNKNOWN_TOOL", exception.getCode());
    }

    @Test
    void shouldStopWhenSecondResponseRequestsAnotherTool() {
        TestContext context = new TestContext();
        AgentTool tool = context.registerKnownTool();
        when(tool.execute(any(JsonNode.class)))
                .thenReturn(ToolExecutionResult.success("{\"found\":true}"));
        when(context.deepSeekClient.complete(any()))
                .thenReturn(
                        toolResponse("{\"productCode\":\"ZH-TEAM\"}"),
                        toolResponse("{\"productCode\":\"ZH-TEAM\"}"));

        AgentException exception = assertThrows(
                AgentException.class,
                () -> context.agentService.chat(
                        new ChatRequest(null, "查一下团队版"),
                        "55555555-5555-5555-5555-555555555555"));

        assertEquals("TOOL_LOOP_LIMIT", exception.getCode());
    }

    private DeepSeekChatResponse toolResponse(String arguments) {
        ChatMessage assistant = new ChatMessage(
                "assistant",
                null,
                List.of(new ToolCall(
                        "call-1",
                        "function",
                        new FunctionCall(ProductInventoryTool.NAME, arguments))),
                null);
        return new DeepSeekChatResponse(
                List.of(new Choice(assistant, "tool_calls")),
                new Usage(10, 5, 15));
    }

    private DeepSeekChatResponse finalResponse(String content) {
        return new DeepSeekChatResponse(
                List.of(new Choice(new ChatMessage("assistant", content), "stop")),
                new Usage(20, 10, 30));
    }

    private static final class TestContext {
        private final ConversationService conversationService =
                mock(ConversationService.class);
        private final KnowledgeService knowledgeService =
                mock(KnowledgeService.class);
        private final PromptBuilder promptBuilder =
                mock(PromptBuilder.class);
        private final DeepSeekClient deepSeekClient =
                mock(DeepSeekClient.class);
        private final ToolRegistry toolRegistry =
                mock(ToolRegistry.class);
        private final RequestLogRepository requestLogRepository =
                mock(RequestLogRepository.class);
        private final AgentTool tool = mock(AgentTool.class);
        private final AgentService agentService;

        private TestContext() {
            ConversationEntity conversation = new ConversationEntity(
                    "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
                    Instant.now());
            when(conversationService.getOrCreate(null)).thenReturn(conversation);
            when(conversationService.recentMessages(conversation.getId()))
                    .thenReturn(List.of());
            when(knowledgeService.retrieve("查一下团队版", 3))
                    .thenReturn(RetrievalResult.empty());
            when(promptBuilder.build(any(), eq("查一下团队版"), any()))
                    .thenReturn(List.of(ChatMessage.user("查一下团队版")));
            when(toolRegistry.definitions()).thenReturn(List.of(toolDefinition()));

            DeepSeekProperties properties = new DeepSeekProperties(
                    "https://api.deepseek.com",
                    "test-key",
                    "deepseek-flash",
                    Duration.ofSeconds(5),
                    Duration.ofSeconds(45),
                    1200);
            agentService = new AgentService(
                    conversationService,
                    knowledgeService,
                    promptBuilder,
                    deepSeekClient,
                    properties,
                    toolRegistry,
                    requestLogRepository,
                    new ObjectMapper());
        }

        private AgentTool registerKnownTool() {
            when(tool.name()).thenReturn(ProductInventoryTool.NAME);
            when(toolRegistry.find(ProductInventoryTool.NAME))
                    .thenReturn(Optional.of(tool));
            return tool;
        }

        private ToolDefinition toolDefinition() {
            return new ToolDefinition(
                    "function",
                    new FunctionDefinition(
                            ProductInventoryTool.NAME,
                            "查询产品",
                            Map.of()));
        }
    }
}
