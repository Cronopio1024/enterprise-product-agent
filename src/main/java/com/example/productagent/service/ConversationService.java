package com.example.productagent.service;

import com.example.productagent.api.dto.ConversationHistoryResponse;
import com.example.productagent.api.dto.HistoryMessageResponse;
import com.example.productagent.api.dto.SourceResponse;
import com.example.productagent.api.dto.ToolExecutionResponse;
import com.example.productagent.exception.AgentException;
import com.example.productagent.persistence.entity.ChatMessageEntity;
import com.example.productagent.persistence.entity.ConversationEntity;
import com.example.productagent.persistence.entity.MessageRole;
import com.example.productagent.persistence.repository.ChatMessageRepository;
import com.example.productagent.persistence.repository.ConversationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class ConversationService {

    private static final TypeReference<List<SourceResponse>> SOURCES_TYPE =
            new TypeReference<>() {
            };
    private static final TypeReference<List<ToolExecutionResponse>> TOOLS_TYPE =
            new TypeReference<>() {
            };

    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final ObjectMapper objectMapper;

    public ConversationService(
            ConversationRepository conversationRepository,
            ChatMessageRepository messageRepository,
            ObjectMapper objectMapper) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ConversationEntity getOrCreate(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            Instant now = Instant.now();
            return conversationRepository.save(new ConversationEntity(
                    UUID.randomUUID().toString(),
                    now));
        }

        try {
            UUID.fromString(conversationId);
        } catch (IllegalArgumentException exception) {
            throw AgentException.badRequest(
                    "INVALID_CONVERSATION_ID",
                    "会话编号格式不正确。");
        }

        return conversationRepository.findById(conversationId)
                .orElseThrow(() -> AgentException.notFound(
                        "CONVERSATION_NOT_FOUND",
                        "没有找到该会话。"));
    }

    @Transactional(readOnly = true)
    public List<ChatMessageEntity> recentMessages(String conversationId) {
        List<ChatMessageEntity> descending =
                messageRepository.findTop10ByConversationIdOrderByCreatedAtDescIdDesc(
                        conversationId);
        List<ChatMessageEntity> ascending = new ArrayList<>(descending);
        Collections.reverse(ascending);
        return ascending;
    }

    @Transactional
    public ChatMessageEntity saveUserMessage(String conversationId, String content) {
        return saveMessage(
                conversationId,
                MessageRole.USER,
                content,
                null,
                null);
    }

    @Transactional
    public ChatMessageEntity saveAssistantMessage(
            String conversationId,
            String content,
            List<SourceResponse> sources,
            List<ToolExecutionResponse> tools) {
        return saveMessage(
                conversationId,
                MessageRole.ASSISTANT,
                content,
                serialize(sources),
                serialize(tools));
    }

    @Transactional(readOnly = true)
    public ConversationHistoryResponse history(String conversationId) {
        ConversationEntity conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> AgentException.notFound(
                        "CONVERSATION_NOT_FOUND",
                        "没有找到该会话。"));

        List<HistoryMessageResponse> messages =
                messageRepository.findByConversationIdOrderByCreatedAtAscIdAsc(
                                conversation.getId())
                        .stream()
                        .map(this::toHistoryMessage)
                        .toList();
        return new ConversationHistoryResponse(conversation.getId(), messages);
    }

    private ChatMessageEntity saveMessage(
            String conversationId,
            MessageRole role,
            String content,
            String sourcesJson,
            String toolsJson) {
        Instant now = Instant.now();
        ChatMessageEntity message = messageRepository.save(new ChatMessageEntity(
                conversationId,
                role,
                content,
                sourcesJson,
                toolsJson,
                now));
        conversationRepository.findById(conversationId)
                .ifPresent(conversation -> conversation.touch(now));
        return message;
    }

    private HistoryMessageResponse toHistoryMessage(ChatMessageEntity message) {
        return new HistoryMessageResponse(
                message.getId(),
                message.getRole().name().toLowerCase(),
                message.getContent(),
                deserialize(message.getSourcesJson(), SOURCES_TYPE),
                deserialize(message.getToolsJson(), TOOLS_TYPE),
                message.getCreatedAt());
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? List.of() : value);
        } catch (Exception exception) {
            throw new IllegalStateException("消息附加数据序列化失败", exception);
        }
    }

    private <T> List<T> deserialize(String json, TypeReference<List<T>> type) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception exception) {
            throw new IllegalStateException("消息附加数据解析失败", exception);
        }
    }
}
