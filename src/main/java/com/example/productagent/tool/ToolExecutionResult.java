package com.example.productagent.tool;

public record ToolExecutionResult(
        String content,
        String status,
        String errorCode
) {
    public static ToolExecutionResult success(String content) {
        return new ToolExecutionResult(content, "SUCCESS", null);
    }

    public static ToolExecutionResult failure(String content, String errorCode) {
        return new ToolExecutionResult(content, "FAILED", errorCode);
    }
}
