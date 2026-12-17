package com.example.coding_agent.tools;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Component
public class ListFilesTool implements Tool {

    static final int MAX_ENTRIES = 200;
    static final int MAX_DEPTH = 6;

    private final PathGuard guard;

    public ListFilesTool(PathGuard guard) {
        this.guard = guard;
    }

    @Override
    public String name() {
        return "listFiles";
    }

    @Override
    public String description() {
        return """
                List files and folders in the project (folders end with /).
                Skips build output (target/) and .git. Returns at most 200 entries.
                Use a sub-folder path and a small depth to explore large projects step by step.""";
    }

    @Override
    public String inputSchema() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "path":     { "type": "string",  "description": "Folder relative to the project root. Default: the project root." },
                    "maxDepth": { "type": "integer", "description": "How many folder levels deep to list, 1-6. Default 3." }
                  }
                }""";
    }

    @Override
    public String execute(Map<String, Object> args) {
        try {
            return run(args);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String run(Map<String, Object> args) throws IOException {
        String input = Args.str(args, "path", ".");
        Path dir = guard.resolve(input);
        if (!Files.exists(dir))      return "ERROR: Folder not found: " + input;
        if (!Files.isDirectory(dir)) return "ERROR: " + guard.relative(dir) + " is a file. Use readFile to read it.";

        int depth = Math.max(1, Math.min(MAX_DEPTH, Args.integer(args, "maxDepth", 3)));
        List<String> entries = ProjectFiles.walk(dir, depth).stream()
                .map(p -> guard.relative(p) + (Files.isDirectory(p) ? "/" : ""))
                .sorted()
                .toList();

        String shown = guard.relative(dir).isEmpty() ? "." : guard.relative(dir);
        StringBuilder out = new StringBuilder("Folder: " + shown + " (depth " + depth + ", " + entries.size() + " entries)\n");
        entries.stream().limit(MAX_ENTRIES).forEach(e -> out.append(e).append('\n'));
        if (entries.size() > MAX_ENTRIES) {
            out.append("... ").append(entries.size() - MAX_ENTRIES)
               .append(" more. List a sub-folder or use a smaller maxDepth.\n");
        }
        return out.toString();
    }
}