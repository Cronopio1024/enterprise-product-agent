package com.example.productagent.tool;

import com.example.productagent.client.dto.FunctionDefinition;
import com.example.productagent.client.dto.ToolDefinition;
import com.example.productagent.persistence.entity.ProductEntity;
import com.example.productagent.persistence.repository.ProductRepository;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Component
public class ProductInventoryTool implements AgentTool {

    public static final String NAME = "get_product_inventory";
    private static final Pattern PRODUCT_CODE = Pattern.compile("^[A-Z][A-Z0-9_-]{1,19}$");

    private final ProductRepository productRepository;
    private final ObjectMapper objectMapper;
    private final ToolDefinition definition;

    public ProductInventoryTool(
            ProductRepository productRepository,
            ObjectMapper objectMapper) {
        this.productRepository = productRepository;
        this.objectMapper = objectMapper;
        this.definition = new ToolDefinition(
                "function",
                new FunctionDefinition(
                        NAME,
                        "查询知航指定产品编码的当前人民币年费和可售席位数。"
                                + "用户询问价格、库存或是否可购买时必须调用。",
                        Map.of(
                                "type", "object",
                                "properties", Map.of(
                                        "productCode", Map.of(
                                                "type", "string",
                                                "description", "产品编码，例如 ZH-TEAM",
                                                "pattern", "^[A-Z][A-Z0-9_-]{1,19}$")),
                                "required", List.of("productCode"),
                                "additionalProperties", false)));
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public ToolDefinition definition() {
        return definition;
    }

    @Override
    public ToolExecutionResult execute(JsonNode arguments) {
        String productCode = arguments == null
                ? ""
                : arguments.path("productCode").asText("").trim().toUpperCase(Locale.ROOT);

        if (!PRODUCT_CODE.matcher(productCode).matches()) {
            return failure("INVALID_PRODUCT_CODE", "产品编码格式不正确。");
        }

        Optional<ProductEntity> product = productRepository.findByProductCode(productCode);
        if (product.isEmpty() || !product.get().isActive()) {
            return failure("PRODUCT_NOT_FOUND", "没有找到该产品的实时数据。");
        }

        ProductEntity value = product.get();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("found", true);
        result.put("productCode", value.getProductCode());
        result.put("name", value.getName());
        result.put("currency", value.getCurrency());
        result.put("annualPrice", value.getAnnualPrice());
        result.put("availableUnits", value.getAvailableUnits());
        result.put("asOf", Instant.now().toString());

        try {
            return ToolExecutionResult.success(objectMapper.writeValueAsString(result));
        } catch (Exception exception) {
            throw new IllegalStateException("产品查询结果序列化失败", exception);
        }
    }

    private ToolExecutionResult failure(String code, String message) {
        try {
            return ToolExecutionResult.failure(
                    objectMapper.writeValueAsString(Map.of(
                            "found", false,
                            "errorCode", code,
                            "message", message)),
                    code);
        } catch (Exception exception) {
            throw new IllegalStateException("产品错误结果序列化失败", exception);
        }
    }
}
