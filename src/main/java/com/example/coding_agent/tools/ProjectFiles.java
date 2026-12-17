package com.example.coding_agent.tools;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Shared file helpers for all tools. */
final class ProjectFiles {

    static final long MAX_FILE_BYTES = 1_000_000;   // 1 MB

    /** Folders that are build output or tooling: never useful, often huge. */
    static final Set<String> SKIP_DIRS = Set.of(
            "target", "build", "out", "node_modules", ".git", ".idea", ".vscode", ".mvn", ".gradle");

    private ProjectFiles() {}

    /** All files and folders under start (not start itself), skipping junk and secrets. Does not follow symlinks. */
    static List<Path> walk(Path start, int maxDepth) throws IOException {
        List<Path> result = new ArrayList<>();
        Files.walkFileTree(start, EnumSet.noneOf(FileVisitOption.class), maxDepth, new SimpleFileVisitor<>() {

            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (dir.equals(start)) return FileVisitResult.CONTINUE;
                if (skip(dir)) return FileVisitResult.SKIP_SUBTREE;
                result.add(dir);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                // at maxDepth, folders arrive here too
                if (!skip(file)) result.add(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException e) {
                return FileVisitResult.CONTINUE;   // unreadable file: skip, don't fail the whole tool
            }
        });
        return result;
    }

    static boolean skip(Path p) {
        String name = p.getFileName().toString();
        return SKIP_DIRS.contains(name) || PathGuard.isBlocked(name);
    }

    /** A NUL byte in the first 8 KB means binary (class files, jars, images). */
    static boolean isBinary(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buf = in.readNBytes(8192);
            for (byte b : buf) if (b == 0) return true;
            return false;
        }
    }

    /** UTF-8 first; fall back to Latin-1 so odd encodings never crash a tool. */
    static List<String> readLines(Path file) throws IOException {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (MalformedInputException e) {
            return Files.readAllLines(file, StandardCharsets.ISO_8859_1);
        }
    }
}