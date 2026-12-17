package com.example.coding_agent.tools;

import org.springframework.stereotype.Component;

import java.io.UncheckedIOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** All tools by name. The ONE place tools are executed, so the model never sees a stack trace. */
@Component
public class ToolRegistry {

    private final Map<String, Tool> tools = new LinkedHashMap<>();

    public ToolRegistry(List<Tool> allTools) {          // Spring injects every @Component that implements Tool
        for (Tool t : allTools) {
            if (tools.put(t.name(), t) != null) {
                throw new IllegalStateException("Duplicate tool name: " + t.name());
            }
        }
    }

    public Collection<Tool> all() {
        return tools.values();
    }

    public String execute(String name, Map<String, Object> args) {
        Tool tool = tools.get(name);
        if (tool == null) {
            return "ERROR: Unknown tool '" + name + "'. Available tools: " + tools.keySet();
        }
        try {
            return tool.execute(args == null ? Map.of() : args);
        } catch (SecurityException e) {
            return "ERROR: Not allowed. " + e.getMessage();
        } catch (IllegalArgumentException e) {
            return "ERROR: " + e.getMessage();
        } catch (UncheckedIOException e) {
            return "ERROR: Could not read file: " + e.getCause().getMessage();
        } catch (RuntimeException e) {
            return "ERROR: " + e.getClass().getSimpleName() + ": " + e.getMessage();
        }
    }
}