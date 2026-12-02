package com.example.productagent.knowledge;

public record KnowledgeChunk(
        String documentId,
        String title,
        String section,
        String content
) {
}
