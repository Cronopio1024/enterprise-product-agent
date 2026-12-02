package com.example.productagent.service;

import com.example.productagent.api.dto.ChatRequest;
import com.example.productagent.api.dto.ChatResponse;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgentServiceTest {

    @Test
    void shouldExecuteOneToolRoundAndReturnFinalAnswer() {
        ConversationService conversationService = mock(ConversationService.class);
        KnowledgeService knowledgeService = mock(KnowledgeService.class);
        PromptBuilder promptBuilder = mock(PromptBuilder.class);
        DeepSeekClient deepSeekClient = mock(DeepSeekClient.class);
        ToolRegistry toolRegistry = mock(ToolRegistry.class);
        RequestLogRepository requestLogRepository = mock(RequestLogRepository.class);
        AgentTool tool = mock(AgentTool.class);
        ObjectMapper objectMapper = new ObjectMapper();

        DeepSeekProperties properties = new DeepSeekProperties(
                "https://api.deepseek.com",
                "test-key",
                "deepseek-flash",
                Duration.ofSeconds(5),
                Duration.ofSeconds(45),
                1200);

        ConversationEntity conversation = new ConversationEntity(
                "11111111-1111-1111-1111-111111111111",
                Instant.now());
        when(conversationService.getOrCreate(null)).thenReturn(conversation);
        when(conversationService.recentMessages(conversation.getId()))
                .thenReturn(List.of());
        when(knowledgeService.retrieve("团队版多少钱", 3))
                .thenReturn(RetrievalResult.empty());
        when(promptBuilder.build(List.of(), "团队版多少钱", List.of()))
                .thenReturn(List.of(ChatMessage.user("团队版多少钱")));

        ToolDefinition definition = new ToolDefinition(
                "function",
                new FunctionDefinition("get_product_inventory", "查询产品", Map.of()));
        when(toolRegistry.definitions()).thenReturn(List.of(definition));
        when(toolRegistry.find(ProductInventoryTool.NAME))
                .thenReturn(Optional.of(tool));
        when(tool.name()).thenReturn(ProductInventoryTool.NAME);
        when(tool.execute(any(JsonNode.class)))
                .thenReturn(ToolExecutionResult.success(
                        "{\"annualPrice\":29800,\"availableUnits\":12}"));

        ChatMessage toolRequestMessage = new ChatMessage(
                "assistant",
                null,
                List.of(new ToolCall(
                        "call-1",
                        "function",
                        new FunctionCall(
                                ProductInventoryTool.NAME,
                                "{\"productCode\":\"ZH-TEAM\"}"))),
                null);
        DeepSeekChatResponse firstResponse = new DeepSeekChatResponse(
                List.of(new Choice(toolRequestMessage, "tool_calls")),
                new Usage(20, 10, 30));
        DeepSeekChatResponse finalResponse = new DeepSeekChatResponse(
                List.of(new Choice(
                        ChatMessage.system("团队版当前年费为 29,800 元，可售 12 席。"),
                        "stop")),
                new Usage(40, 20, 60));
        when(deepSeekClient.complete(any()))
                .thenReturn(firstResponse, finalResponse);

        AgentService agentService = new AgentService(
                conversationService,
                knowledgeService,
                promptBuilder,
                deepSeekClient,
                properties,
                toolRegistry,
                requestLogRepository,
                objectMapper);

        ChatResponse response = agentService.chat(
                new ChatRequest(null, "团队版多少钱"),
                "22222222-2222-2222-2222-222222222222");

        assertEquals("团队版当前年费为 29,800 元，可售 12 席。", response.answer());
        assertFalse(response.toolExecutions().isEmpty());
        assertEquals(ProductInventoryTool.NAME, response.toolExecutions().getFirst().name());
        verify(tool, times(1)).execute(any(JsonNode.class));
        verify(deepSeekClient, times(2)).complete(any());
    }
}
