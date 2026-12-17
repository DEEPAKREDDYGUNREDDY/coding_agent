package com.example.coding_agent.tools;

import com.example.coding_agent.config.CodePilotProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/** Every file a tool touches goes through here. Nothing outside the project root, no secrets. */
@Component
public class PathGuard {

    private final Path root;

    @Autowired
    public PathGuard(CodePilotProperties props) {
        this(Path.of(props.projectRoot()));
    }

    public PathGuard(Path root) {
        try {
            this.root = root.toRealPath();          // resolves symlinks and casing once
        } catch (IOException e) {
            throw new IllegalStateException("Project root not found: " + root, e);
        }
    }

    public Path root() {
        return root;
    }

    /** Turns a model-supplied relative path into a safe absolute path, or throws SecurityException. */
    public Path resolve(String input) {
        String raw = (input == null || input.isBlank()) ? "." : input.trim();

        Path requested;
        try {
            requested = Path.of(raw);
        } catch (InvalidPathException e) {
            throw new SecurityException("Invalid path: " + raw);
        }
        if (requested.isAbsolute()) {
            throw new SecurityException("Absolute paths are not allowed: " + raw);
        }

        Path candidate = root.resolve(requested).normalize();   // collapses ../
        if (!candidate.startsWith(root)) {                      // Path comparison, not String
            throw new SecurityException("Path is outside the project: " + raw);
        }

        if (Files.exists(candidate)) {                          // a symlink could point outside
            try {
                Path real = candidate.toRealPath();
                if (!real.startsWith(root)) {
                    throw new SecurityException("Path links outside the project: " + raw);
                }
                candidate = real;
            } catch (IOException e) {
                throw new SecurityException("Cannot access: " + raw);
            }
        }

        for (Path part : root.relativize(candidate)) {
            if (isBlocked(part.toString())) {
                throw new SecurityException("Access to '" + part + "' is blocked");
            }
        }
        return candidate;
    }

    /** Project-relative path with forward slashes, for output and citations. */
    public String relative(Path path) {
        return root.relativize(path).toString().replace('\\', '/');
    }

    static boolean isBlocked(String name) {
        String n = name.toLowerCase();
        return n.startsWith(".env") || n.equals(".git") || n.equals(".ssh")
                || n.endsWith(".pem") || n.endsWith(".key");
    }
}