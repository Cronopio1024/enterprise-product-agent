package com.example.productagent.knowledge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KnowledgeServiceTest {

    private final KnowledgeService knowledgeService = new KnowledgeService();

    @Test
    void shouldRetrieveVersionCapabilities() {
        RetrievalResult result = knowledgeService.retrieve("团队版支持哪些能力", 3);

        assertFalse(result.chunks().isEmpty());
        assertTrue(result.chunks().stream()
                .anyMatch(chunk -> chunk.title().contains("知航")));
        assertFalse(result.sources().isEmpty());
    }

    @Test
    void shouldReturnEmptyForUnrelatedQuestion() {
        RetrievalResult result = knowledgeService.retrieve("银河系有多少颗恒星", 3);

        assertTrue(result.chunks().isEmpty());
        assertTrue(result.sources().isEmpty());
    }
}
