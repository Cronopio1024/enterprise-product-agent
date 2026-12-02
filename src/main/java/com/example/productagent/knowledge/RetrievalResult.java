package com.example.productagent.knowledge;

import com.example.productagent.api.dto.SourceResponse;

import java.util.List;

public record RetrievalResult(
        List<KnowledgeChunk> chunks,
        List<SourceResponse> sources
) {
    public static RetrievalResult empty() {
        return new RetrievalResult(List.of(), List.of());
    }
}
