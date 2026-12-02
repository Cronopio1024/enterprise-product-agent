package com.example.productagent.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "request_logs")
public class RequestLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false, unique = true, length = 36)
    private String requestId;

    @Column(name = "conversation_id", nullable = false, length = 36)
    private String conversationId;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(length = 64)
    private String model;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;

    @Column(name = "total_tokens")
    private Integer totalTokens;

    @Lob
    @Column(name = "tools_json", columnDefinition = "LONGTEXT")
    private String toolsJson;

    @Column(name = "error_code", length = 80)
    private String errorCode;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RequestLogEntity() {
    }

    public RequestLogEntity(
            String requestId,
            String conversationId,
            String status,
            String model,
            Integer promptTokens,
            Integer completionTokens,
            Integer totalTokens,
            String toolsJson,
            String errorCode,
            long durationMs,
            Instant createdAt) {
        this.requestId = requestId;
        this.conversationId = conversationId;
        this.status = status;
        this.model = model;
        this.promptTokens = promptTokens;
        this.completionTokens = completionTokens;
        this.totalTokens = totalTokens;
        this.toolsJson = toolsJson;
        this.errorCode = errorCode;
        this.durationMs = durationMs;
        this.createdAt = createdAt;
    }
}
