package com.example.productagent.service;

import com.example.productagent.api.dto.ChatRequest;
import com.example.productagent.api.dto.ChatResponse;
import com.example.productagent.api.dto.SourceResponse;
import com.example.productagent.api.dto.ToolExecutionResponse;
import com.example.productagent.client.DeepSeekClient;
import com.example.productagent.client.dto.ChatMessage;
import com.example.productagent.client.dto.DeepSeekChatRequest;
import com.example.productagent.client.dto.DeepSeekChatResponse;
import com.example.productagent.client.dto.ToolCall;
import com.example.productagent.client.dto.ToolDefinition;
import com.example.productagent.client.dto.ThinkingConfig;
import com.example.productagent.client.dto.Usage;
import com.example.productagent.config.DeepSeekProperties;
import com.example.productagent.exception.AgentException;
import com.example.productagent.knowledge.KnowledgeService;
import com.example.productagent.knowledge.RetrievalResult;
import com.example.productagent.persistence.entity.ChatMessageEntity;
import com.example.productagent.persistence.entity.ConversationEntity;
import com.example.productagent.persistence.entity.RequestLogEntity;
import com.example.productagent.persistence.repository.RequestLogRepository;
import com.example.productagent.service.PromptBuilder;
import com.example.productagent.tool.AgentTool;
import com.example.productagent.tool.ProductInventoryTool;
import com.example.productagent.tool.ToolExecutionResult;
import com.example.productagent.tool.ToolRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);
    private static final int MAX_TOOL_CALLS_PER_RESPONSE = 5;

    private final ConversationService conversationService;
    private final KnowledgeService knowledgeService;
    private final PromptBuilder promptBuilder;
    private final DeepSeekClient deepSeekClient;
    private final DeepSeekProperties deepSeekProperties;
    private final ToolRegistry toolRegistry;
    private final RequestLogRepository requestLogRepository;
    private final ObjectMapper objectMapper;

    public AgentService(
            ConversationService conversationService,
            KnowledgeService knowledgeService,
            PromptBuilder promptBuilder,
            DeepSeekClient deepSeekClient,
            DeepSeekProperties deepSeekProperties,
            ToolRegistry toolRegistry,
            RequestLogRepository requestLogRepository,
            ObjectMapper objectMapper) {
        this.conversationService = conversationService;
        this.knowledgeService = knowledgeService;
        this.promptBuilder = promptBuilder;
        this.deepSeekClient = deepSeekClient;
        this.deepSeekProperties = deepSeekProperties;
        this.toolRegistry = toolRegistry;
        this.requestLogRepository = requestLogRepository;
        this.objectMapper = objectMapper;
    }

    public ChatResponse chat(ChatRequest request, String requestId) {
        Instant startedAt = Instant.now();
        String conversationId = null;
        List<ToolExecutionResponse> toolExecutions = new ArrayList<>();
        TokenUsage tokenUsage = new TokenUsage();

        try {
            String question = request.message().trim();
            ConversationEntity conversation =
                    conversationService.getOrCreate(request.conversationId());
            conversationId = conversation.getId();

            List<ChatMessageEntity> history =
                    conversationService.recentMessages(conversationId);
            conversationService.saveUserMessage(conversationId, question);

            RetrievalResult retrieval = knowledgeService.retrieve(question, 3);
            List<ChatMessage> modelMessages = promptBuilder.build(
                    history,
                    question,
                    retrieval.chunks());
            List<ToolDefinition> tools = toolRegistry.definitions();

            DeepSeekChatResponse firstResponse =
                    callModel(modelMessages, tools);
            tokenUsage.add(firstResponse.usage());
            ChatMessage assistantMessage = firstResponse.choices().getFirst().message();

            if (hasToolCalls(assistantMessage)) {
                List<ChatMessage> toolRoundMessages = new ArrayList<>(modelMessages);
                toolRoundMessages.add(assistantMessage);
                executeToolCalls(
                        assistantMessage.toolCalls(),
                        toolRoundMessages,
                        toolExecutions);

                DeepSeekChatResponse finalResponse =
                        callModel(toolRoundMessages, tools);
                tokenUsage.add(finalResponse.usage());
                assistantMessage = finalResponse.choices().getFirst().message();

                if (hasToolCalls(assistantMessage)) {
                    throw AgentException.badGateway(
                            "TOOL_LOOP_LIMIT",
                            "模型重复请求工具，已停止本次回答。");
                }
            }

            String answer = extractAnswer(assistantMessage);
            List<SourceResponse> sources = retrieval.sources();
            List<ToolExecutionResponse> immutableTools = List.copyOf(toolExecutions);

            conversationService.saveAssistantMessage(
                    conversationId,
                    answer,
                    sources,
                    immutableTools);
            saveLog(
                    requestId,
                    conversationId,
                    "SUCCESS",
                    tokenUsage,
                    immutableTools,
                    null,
                    startedAt);

            return new ChatResponse(
                    conversationId,
                    answer,
                    sources,
                    immutableTools);
        } catch (AgentException exception) {
            log.warn(
                    "问答处理失败 requestId={} conversationId={} code={} detail={}",
                    requestId,
                    conversationId,
                    exception.getCode(),
                    exception.getMessage());
            logError(
                    requestId,
                    conversationId,
                    toolExecutions,
                    exception.getCode(),
                    startedAt);
            throw exception;
        } catch (DataAccessException exception) {
            log.error(
                    "数据库访问失败 requestId={} conversationId={}",
                    requestId,
                    conversationId,
                    exception);
            logError(
                    requestId,
                    conversationId,
                    toolExecutions,
                    "DATABASE_UNAVAILABLE",
                    startedAt);
            throw new AgentException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "DATABASE_UNAVAILABLE",
                    "数据库暂时不可用，请稍后重试。",
                    exception);
        } catch (Exception exception) {
            log.error(
                    "问答处理失败 requestId={} conversationId={}",
                    requestId,
                    conversationId,
                    exception);
            logError(
                    requestId,
                    conversationId,
                    toolExecutions,
                    "INTERNAL_ERROR",
                    startedAt);
            throw new AgentException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "INTERNAL_ERROR",
                    "处理问题时发生内部错误，请稍后重试。",
                    exception);
        }
    }

    private DeepSeekChatResponse callModel(
            List<ChatMessage> messages,
            List<ToolDefinition> tools) {
        DeepSeekChatRequest modelRequest = new DeepSeekChatRequest(
                deepSeekProperties.model(),
                List.copyOf(messages),
                false,
                deepSeekProperties.maxOutputTokens(),
                new ThinkingConfig("disabled"),
                tools,
                tools.isEmpty() ? null : "auto");
        return deepSeekClient.complete(modelRequest);
    }

    private boolean hasToolCalls(ChatMessage message) {
        return message.toolCalls() != null && !message.toolCalls().isEmpty();
    }

    private void executeToolCalls(
            List<ToolCall> toolCalls,
            List<ChatMessage> messages,
            List<ToolExecutionResponse> toolExecutions) {
        if (toolCalls.size() > MAX_TOOL_CALLS_PER_RESPONSE) {
            throw AgentException.badGateway(
                    "TOO_MANY_TOOL_CALLS",
                    "模型一次请求了过多工具调用，已停止本次回答。");
        }

        for (ToolCall toolCall : toolCalls) {
            if (toolCall.id() == null
                    || toolCall.id().isBlank()
                    || toolCall.function() == null
                    || toolCall.function().name() == null) {
                throw AgentException.badGateway(
                        "INVALID_TOOL_CALL",
                        "模型返回了不完整的工具调用。");
            }

            AgentTool tool = toolRegistry.find(toolCall.function().name())
                    .orElseThrow(() -> AgentException.badGateway(
                            "UNKNOWN_TOOL",
                            "模型请求了系统未注册的工具。"));

            ToolExecutionResult result;
            try {
                JsonNode arguments = objectMapper.readTree(
                        toolCall.function().arguments() == null
                                || toolCall.function().arguments().isBlank()
                                ? "{}"
                                : toolCall.function().arguments());
                result = tool.execute(arguments);
            } catch (Exception exception) {
                log.warn(
                        "工具参数处理失败 tool={} callId={} detail={}",
                        tool.name(),
                        toolCall.id(),
                        exception.getMessage());
                log.debug("工具参数异常详情", exception);
                result = invalidArgumentsResult();
            }

            toolExecutions.add(new ToolExecutionResponse(
                    tool.name(),
                    result.status(),
                    result.errorCode()));
            messages.add(new ChatMessage(
                    "tool",
                    result.content(),
                    null,
                    toolCall.id()));
        }
    }

    private ToolExecutionResult invalidArgumentsResult() {
        try {
            String content = objectMapper.writeValueAsString(Map.of(
                    "success", false,
                    "errorCode", "INVALID_TOOL_ARGUMENTS",
                    "message", "工具参数格式不正确。"));
            return ToolExecutionResult.failure(content, "INVALID_TOOL_ARGUMENTS");
        } catch (Exception exception) {
            return ToolExecutionResult.failure(
                    "{\"success\":false,\"errorCode\":\"INVALID_TOOL_ARGUMENTS\"}",
                    "INVALID_TOOL_ARGUMENTS");
        }
    }

    private String extractAnswer(ChatMessage message) {
        if (message.content() == null || message.content().isBlank()) {
            throw AgentException.badGateway(
                    "EMPTY_MODEL_RESPONSE",
                    "模型没有返回有效答案，请稍后重试。");
        }
        return message.content().trim();
    }

    private void saveLog(
            String requestId,
            String conversationId,
            String status,
            TokenUsage usage,
            List<ToolExecutionResponse> tools,
            String errorCode,
            Instant startedAt) {
        try {
            requestLogRepository.save(new RequestLogEntity(
                    requestId,
                    conversationId,
                    status,
                    deepSeekProperties.model(),
                    usage.promptTokens,
                    usage.completionTokens,
                    usage.totalTokens,
                    serializeTools(tools),
                    errorCode,
                    Duration.between(startedAt, Instant.now()).toMillis(),
                    Instant.now()));
        } catch (Exception exception) {
            log.warn("请求日志保存失败 requestId={}", requestId, exception);
        }
    }

    private void logError(
            String requestId,
            String conversationId,
            List<ToolExecutionResponse> tools,
            String errorCode,
            Instant startedAt) {
        if (conversationId == null) {
            return;
        }
        saveLog(
                requestId,
                conversationId,
                "ERROR",
                new TokenUsage(),
                tools,
                errorCode,
                startedAt);
    }

    private String serializeTools(List<ToolExecutionResponse> tools) {
        try {
            return objectMapper.writeValueAsString(tools);
        } catch (Exception exception) {
            return "[]";
        }
    }

    private static final class TokenUsage {
        private Integer promptTokens;
        private Integer completionTokens;
        private Integer totalTokens;

        private void add(Usage usage) {
            if (usage == null) {
                return;
            }
            promptTokens = add(promptTokens, usage.promptTokens());
            completionTokens = add(completionTokens, usage.completionTokens());
            totalTokens = add(totalTokens, usage.totalTokens());
        }

        private Integer add(Integer current, Integer value) {
            if (value == null) {
                return current;
            }
            return current == null ? value : current + value;
        }
    }
}
