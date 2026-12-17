package com.example.coding_agent.tools;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/** Wraps our Tool as a Spring AI ToolCallback. Execution still goes through ToolRegistry. */
public class ToolAdapter implements ToolCallback {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final Tool tool;
    private final ToolRegistry registry;
    private final ToolDefinition definition;

    public ToolAdapter(Tool tool, ToolRegistry registry) {
        this.tool = tool;
        this.registry = registry;
        this.definition = ToolDefinition.builder()
                .name(tool.name())
                .description(tool.description())
                .inputSchema(tool.inputSchema())
                .build();
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return definition;
    }

    @Override
    @SuppressWarnings("unchecked")
    public String call(String toolInput) {
        Map<String, Object> args;
        try {
            args = (toolInput == null || toolInput.isBlank())
                    ? Map.of()
                    : JSON.readValue(toolInput, Map.class);
        } catch (Exception e) {
            return "ERROR: Arguments are not valid JSON: " + toolInput;
        }

        System.out.println("  → " + tool.name() + " " + args);
        String result = registry.execute(tool.name(), args);
        String firstLine = result.lines().findFirst().orElse("");
        System.out.println("  ← " + firstLine + " (" + result.length() + " chars)");
        return result;
    }
}