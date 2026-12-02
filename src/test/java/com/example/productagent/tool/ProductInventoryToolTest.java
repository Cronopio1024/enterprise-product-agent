package com.example.productagent.tool;

import com.example.productagent.persistence.entity.ProductEntity;
import com.example.productagent.persistence.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProductInventoryToolTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final ProductInventoryTool tool =
            new ProductInventoryTool(productRepository, objectMapper);

    @Test
    void shouldReturnCurrentProductData() throws Exception {
        ProductEntity team = new ProductEntity(
                "ZH-TEAM",
                "团队版",
                new BigDecimal("29800.00"),
                "CNY",
                12,
                true,
                Instant.now());
        when(productRepository.findByProductCode("ZH-TEAM"))
                .thenReturn(Optional.of(team));

        JsonNode arguments = objectMapper.readTree(
                "{\"productCode\":\"ZH-TEAM\"}");
        ToolExecutionResult result = tool.execute(arguments);

        assertEquals("SUCCESS", result.status());
        assertTrue(result.content().contains("\"annualPrice\":29800.00"));
        assertTrue(result.content().contains("\"availableUnits\":12"));
    }

    @Test
    void shouldRejectInvalidProductCodeWithoutQueryingDatabase() throws Exception {
        JsonNode arguments = objectMapper.readTree(
                "{\"productCode\":\"team edition\"}");

        ToolExecutionResult result = tool.execute(arguments);

        assertEquals("FAILED", result.status());
        assertEquals("INVALID_PRODUCT_CODE", result.errorCode());
    }
}
