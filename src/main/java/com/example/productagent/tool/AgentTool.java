package com.example.productagent.tool;

import com.example.productagent.client.dto.ToolDefinition;
import tools.jackson.databind.JsonNode;

public interface AgentTool {

    String name();

    ToolDefinition definition();

    ToolExecutionResult execute(JsonNode arguments);
}
