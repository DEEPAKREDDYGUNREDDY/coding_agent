package com.example.coding_agent.tools;

import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Component
public class ProjectOverviewTool implements Tool {

    static final int TREE_DEPTH = 4;
    static final int MAX_TREE_ENTRIES = 60;
    static final int README_LINES = 30;

    private final PathGuard guard;

    public ProjectOverviewTool(PathGuard guard) {
        this.guard = guard;
    }

    @Override
    public String name() {
        return "projectOverview";
    }

    @Override
    public String description() {
        return """
                Get a quick overview of the whole project: build info from pom.xml (name, Java version,
                dependencies), the folder structure, file counts and the start of the README.
                Call this FIRST when you start working on an unfamiliar project. Takes no arguments.""";
    }

    @Override
    public String inputSchema() {
        return """
                { "type": "object", "properties": {} }""";
    }

    @Override
    public String execute(Map<String, Object> args) {
        try {
            return run();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String run() throws IOException {
        Path root = guard.root();
        StringBuilder out = new StringBuilder("Project: " + root.getFileName() + "\n\n");

        // 1. Build info
        Path pom = root.resolve("pom.xml");
        out.append("== Build (pom.xml) ==\n");
        out.append(Files.exists(pom) ? pomSummary(pom) : "No pom.xml found.\n");

        // 2. Folder structure (folders only)
        List<Path> all = ProjectFiles.walk(root, Integer.MAX_VALUE);
        List<String> folders = all.stream()
                .filter(Files::isDirectory)
                .map(guard::relative)
                .filter(r -> r.split("/").length <= TREE_DEPTH)
                .sorted()
                .toList();
        out.append("\n== Folders ==\n");
        folders.stream().limit(MAX_TREE_ENTRIES).forEach(f -> out.append(f).append("/\n"));
        if (folders.size() > MAX_TREE_ENTRIES) out.append("... ").append(folders.size() - MAX_TREE_ENTRIES).append(" more\n");

        // 3. Counts
        long mainJava = 0, testJava = 0, javaLines = 0;
        for (Path p : all) {
            String rel = guard.relative(p);
            if (!rel.endsWith(".java") || !Files.isRegularFile(p)) continue;
            if (rel.startsWith("src/test/")) testJava++; else mainJava++;
            if (Files.size(p) <= ProjectFiles.MAX_FILE_BYTES) javaLines += ProjectFiles.readLines(p).size();
        }
        out.append("\n== Stats ==\n")
           .append("Java files: ").append(mainJava).append(" main, ").append(testJava).append(" test\n")
           .append("Java lines: ").append(javaLines).append('\n');

        // 4. README
        Path readme = root.resolve("README.md");
        if (Files.isRegularFile(readme) && Files.size(readme) <= ProjectFiles.MAX_FILE_BYTES) {
            List<String> lines = ProjectFiles.readLines(readme);
            out.append("\n== README.md (first ").append(Math.min(README_LINES, lines.size())).append(" lines) ==\n");
            lines.stream().limit(README_LINES).forEach(l -> out.append(l).append('\n'));
        }
        return out.toString();
    }

    /** Parses pom.xml safely: DOCTYPE disabled, so a malicious pom can't use XXE to read local files. */
    private String pomSummary(Path pom) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            Document doc = f.newDocumentBuilder().parse(pom.toFile());
            Element project = doc.getDocumentElement();

            Element parent = child(project, "parent");
            String groupId = text(project, "groupId", parent != null ? text(parent, "groupId", "?") : "?");
            String artifactId = text(project, "artifactId", "?");
            Element props = child(project, "properties");
            String java = props != null ? text(props, "java.version",
                          text(props, "maven.compiler.release", "not set")) : "not set";

            StringBuilder sb = new StringBuilder();
            sb.append("Artifact: ").append(groupId).append(':').append(artifactId).append('\n');
            if (parent != null) sb.append("Parent: ").append(text(parent, "artifactId", "?"))
                                  .append(' ').append(text(parent, "version", "")).append('\n');
            sb.append("Java: ").append(java).append('\n');

            Element deps = child(project, "dependencies");
            if (deps != null) {
                sb.append("Dependencies:\n");
                for (Node n = deps.getFirstChild(); n != null; n = n.getNextSibling()) {
                    if (n instanceof Element d && d.getTagName().equals("dependency")) {
                        sb.append("  - ").append(text(d, "groupId", "?")).append(':').append(text(d, "artifactId", "?"));
                        String scope = text(d, "scope", null);
                        if (scope != null) sb.append(" (").append(scope).append(')');
                        sb.append('\n');
                    }
                }
            }
            return sb.toString();
        } catch (Exception e) {
            return "Could not parse pom.xml: " + e.getMessage() + "\n";
        }
    }

    /** Direct child only (getElementsByTagName would also match the parent's artifactId). */
    private static Element child(Element parent, String name) {
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && e.getTagName().equals(name)) return e;
        }
        return null;
    }

    private static String text(Element parent, String name, String defaultValue) {
        Element e = child(parent, name);
        return (e == null) ? defaultValue : e.getTextContent().trim();
    }
}