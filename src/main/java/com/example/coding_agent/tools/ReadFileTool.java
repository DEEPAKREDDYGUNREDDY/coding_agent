package com.example.coding_agent.tools;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Component
public class ReadFileTool implements Tool {

    static final int MAX_LINES = 300;

    private final PathGuard guard;

    public ReadFileTool(PathGuard guard) {
        this.guard = guard;
    }

    @Override
    public String name() {
        return "readFile";
    }

    @Override
    public String description() {
        return """
                Read a text file from the project, with line numbers.
                Use it after searchCode or listFiles to see the actual code before answering.
                Returns at most 300 lines per call; use startLine and endLine to read a specific range.
                Cite what you use as path:startLine-endLine.""";
    }

    @Override
    public String inputSchema() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "path":      { "type": "string",  "description": "File path relative to the project root, e.g. src/main/java/com/example/Foo.java" },
                    "startLine": { "type": "integer", "description": "First line to read, 1-based. Default 1." },
                    "endLine":   { "type": "integer", "description": "Last line to read, inclusive. Default startLine + 299." }
                  },
                  "required": ["path"]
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
        String input = Args.required(args, "path");
        Path file = guard.resolve(input);
        String rel = guard.relative(file);

        if (!Files.exists(file))           return "ERROR: File not found: " + input + ". Use listFiles or searchCode to find the right path.";
        if (Files.isDirectory(file))       return "ERROR: " + rel + " is a folder. Use listFiles to see its contents.";
        if (Files.size(file) > ProjectFiles.MAX_FILE_BYTES) return "ERROR: " + rel + " is larger than 1 MB. Use searchCode to find the lines you need.";
        if (ProjectFiles.isBinary(file))   return "ERROR: " + rel + " is a binary file and cannot be read as text.";

        List<String> lines = ProjectFiles.readLines(file);
        int total = lines.size();
        if (total == 0) return "File: " + rel + " (empty)";

        int start = Math.max(1, Args.integer(args, "startLine", 1));
        if (start > total) {
            return "ERROR: startLine " + start + " is past the end of " + rel + " (" + total + " lines).";
        }
        int requestedEnd = Args.integer(args, "endLine", start + MAX_LINES - 1);
        int end = Math.min(total, Math.min(requestedEnd, start + MAX_LINES - 1));
        if (end < start) {
            return "ERROR: endLine " + requestedEnd + " is before startLine " + start + ".";
        }

        StringBuilder out = new StringBuilder();
        out.append("File: ").append(rel)
           .append(" (lines ").append(start).append('-').append(end)
           .append(" of ").append(total).append(")\n");
        for (int i = start; i <= end; i++) {
            out.append(String.format("%5d│ %s%n", i, lines.get(i - 1)));
        }
        if (end < total) {
            out.append("... ").append(total - end).append(" more lines. Call readFile with startLine=")
               .append(end + 1).append(" to continue.\n");
        }
        return out.toString();
    }
}