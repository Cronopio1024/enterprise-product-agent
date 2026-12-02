package com.example.productagent.tool;

import com.example.productagent.client.dto.ToolDefinition;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class ToolRegistry {

    private final Map<String, AgentTool> tools;

    public ToolRegistry(List<AgentTool> tools) {
        Map<String, AgentTool> registered = new LinkedHashMap<>();
        for (AgentTool tool : tools) {
            if (registered.putIfAbsent(tool.name(), tool) != null) {
                throw new IllegalStateException("重复的工具名称: " + tool.name());
            }
        }
        this.tools = Map.copyOf(registered);
    }

    public List<ToolDefinition> definitions() {
        return tools.values().stream()
                .map(AgentTool::definition)
                .toList();
    }

    public Optional<AgentTool> find(String name) {
        return Optional.ofNullable(tools.get(name));
    }
}
