package com.example.coding_agent.tools;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class SearchCodeTool implements Tool {

    static final int MAX_HITS = 50;
    static final int MAX_LINE_CHARS = 200;

    private final PathGuard guard;

    public SearchCodeTool(PathGuard guard) {
        this.guard = guard;
    }

    @Override
    public String name() {
        return "searchCode";
    }

    @Override
    public String description() {
        return """
                Search all project text files for a plain-text string (not regex).
                Returns matches as path:line: text, at most 50.
                Use it to find where a class, method, field or message is defined or used,
                then readFile around the matching lines.""";
    }

    @Override
    public String inputSchema() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "query":         { "type": "string",  "description": "Text to search for, e.g. isAvailable or 'class OrderService'." },
                    "glob":          { "type": "string",  "description": "Optional file filter, e.g. *.java or src/test/**/*.java." },
                    "caseSensitive": { "type": "boolean", "description": "Default false." }
                  },
                  "required": ["query"]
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
        String query = Args.required(args, "query");
        if (query.length() < 2) return "ERROR: query must be at least 2 characters.";

        boolean caseSensitive = Args.bool(args, "caseSensitive", false);
        String needle = caseSensitive ? query : query.toLowerCase(Locale.ROOT);

        String glob = Args.str(args, "glob", null);
        PathMatcher matcher = (glob == null || glob.isBlank())
                ? null : FileSystems.getDefault().getPathMatcher("glob:" + glob);

        List<String> hits = new ArrayList<>();
        boolean capped = false;

        files:
        for (Path file : ProjectFiles.walk(guard.root(), Integer.MAX_VALUE)) {
            if (!Files.isRegularFile(file)) continue;
            String rel = guard.relative(file);
            if (matcher != null && !matcher.matches(file.getFileName()) && !matcher.matches(Path.of(rel))) continue;
            if (Files.size(file) > ProjectFiles.MAX_FILE_BYTES || ProjectFiles.isBinary(file)) continue;

            List<String> lines = ProjectFiles.readLines(file);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                String hay = caseSensitive ? line : line.toLowerCase(Locale.ROOT);
                if (hay.contains(needle)) {
                    if (hits.size() == MAX_HITS) {
                        capped = true;
                        break files;
                    }
                    hits.add(rel + ":" + (i + 1) + ": " + shorten(line.strip()));
                }
            }
        }

        if (hits.isEmpty()) {
            return "No matches for '" + query + "'" + (glob != null ? " in " + glob : "")
                    + ". Try a shorter or different term.";
        }
        StringBuilder out = new StringBuilder("Found " + hits.size() + (capped ? "+" : "")
                + " matches for '" + query + "':\n");
        hits.forEach(h -> out.append(h).append('\n'));
        if (capped) out.append("... more matches exist. Use a more specific query or a glob.\n");
        return out.toString();
    }

    private static String shorten(String line) {
        return line.length() <= MAX_LINE_CHARS ? line : line.substring(0, MAX_LINE_CHARS) + "…";
    }
}