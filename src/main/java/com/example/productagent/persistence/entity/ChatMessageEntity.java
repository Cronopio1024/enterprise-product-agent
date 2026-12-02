package com.example.productagent.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "chat_messages")
public class ChatMessageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conversation_id", nullable = false, length = 36)
    private String conversationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MessageRole role;

    @Lob
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String content;

    @Lob
    @Column(name = "sources_json", columnDefinition = "LONGTEXT")
    private String sourcesJson;

    @Lob
    @Column(name = "tools_json", columnDefinition = "LONGTEXT")
    private String toolsJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ChatMessageEntity() {
    }

    public ChatMessageEntity(
            String conversationId,
            MessageRole role,
            String content,
            String sourcesJson,
            String toolsJson,
            Instant createdAt) {
        this.conversationId = conversationId;
        this.role = role;
        this.content = content;
        this.sourcesJson = sourcesJson;
        this.toolsJson = toolsJson;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getConversationId() {
        return conversationId;
    }

    public MessageRole getRole() {
        return role;
    }

    public String getContent() {
        return content;
    }

    public String getSourcesJson() {
        return sourcesJson;
    }

    public String getToolsJson() {
        return toolsJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
