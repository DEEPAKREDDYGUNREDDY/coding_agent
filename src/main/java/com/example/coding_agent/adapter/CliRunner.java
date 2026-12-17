package com.example.coding_agent.adapter;

import com.example.coding_agent.Model.Conversation;
import com.example.coding_agent.Model.ModelCallException;
import com.example.coding_agent.Model.ModelResponse;
import com.example.coding_agent.Service.AgentService;
import com.example.coding_agent.Service.CostCalculator;
import com.example.coding_agent.tools.Tool;
import com.example.coding_agent.tools.ToolRegistry;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;

@Component
public class CliRunner implements CommandLineRunner {

    
    private static final String SYSTEM_PROMPT = """
        You are CodePilot, a coding agent that answers questions about the project in your workspace.

        How to work:
        - Start with projectOverview if you don't know the project yet.
        - Use searchCode to find where things are, then readFile to read the actual code.
        - Read only the lines you need (use startLine/endLine).

        Evidence rule:
        - Answer ONLY from code you have read with your tools in this conversation.
        - Cite every claim as path:startLine-endLine, e.g. src/main/java/Foo.java:12-20.
        - If you could not find something, say so. Never guess file names or line numbers.

        Be concise.""";

    private final AgentService agentService;
    private final CostCalculator costCalculator;
    private final ToolRegistry toolRegistry;

    public CliRunner(AgentService agentService, CostCalculator costCalculator, ToolRegistry toolRegistry) {
        this.agentService = agentService;
        this.costCalculator = costCalculator;
        this.toolRegistry = toolRegistry;
    }

    @Override
    public void run(String... args) {
        Conversation conversation = new Conversation();
        Scanner scanner = new Scanner(System.in);
        System.out.println("CodePilot ready. Type /help for commands.");

        while (true) {
            System.out.print("you> ");
            if (!scanner.hasNextLine()) break;
            String input = scanner.nextLine().trim();
            if (input.isEmpty()) continue;

            if (input.startsWith("/")) {
                if (!handleCommand(input, conversation)) return;   // false = exit
                continue;
            }
            chat(conversation, input);
        }
    }

    /** Returns false when the app should exit. */
    private boolean handleCommand(String command, Conversation conversation) {
        if (command.startsWith("/tool")) {
            runTool(command);
            return true;
        }
        switch (command) {
            case "/exit" -> {
                System.out.println("bye");
                return false;
            }
            case "/help" -> System.out.println("""
                    /help   show commands
                    /cost   session tokens and cost
                    /reset  clear conversation history
                    /tool   run a tool directly, e.g. /tool readFile path=pom.xml startLine=1 endLine=20
                    /exit   quit""");
            case "/reset" -> {
                conversation.clear();
                System.out.println("history cleared");
            }
            case "/cost" -> System.out.printf("session: %d in + %d out | $%s | %d messages%n",
                    conversation.totalInputTokens(), conversation.totalOutputTokens(),
                    conversation.totalCost(), conversation.size());
            default -> System.out.println("unknown command: " + command + "  (try /help)");
        }
        return true;
    }

    /** /tool readFile path=pom.xml startLine=1 endLine=20  ->  runs a tool directly, no LLM, no cost. */
    private void runTool(String command) {
        String[] parts = command.trim().split("\\s+");
        if (parts.length < 2) {
            System.out.println("usage: /tool <name> key=value ...   tools: "
                    + toolRegistry.all().stream().map(Tool::name).toList());
            return;
        }
        Map<String, Object> args = new HashMap<>();
        for (int i = 2; i < parts.length; i++) {
            String[] kv = parts[i].split("=", 2);
            if (kv.length == 2) args.put(kv[0], kv[1]);
        }
        System.out.println(toolRegistry.execute(parts[1], args));
    }

    private void chat(Conversation conversation, String input) {
        try {
            ModelResponse r = agentService.call(SYSTEM_PROMPT, conversation, input);
            BigDecimal cost = costCalculator.cost(r);
            conversation.record(r, cost);

            System.out.println("claude> " + r.text());
            System.out.printf("[%d in + %d out | $%s | %d ms | attempts=%d | %s]%n",
                    r.inputTokens(), r.outputTokens(), cost,
                    r.latency().toMillis(), r.attempts(), r.stopReason());

        } catch (ModelCallException e) {
            System.out.printf("error: %s | retryable=%s | request-id=%s%n",
                    e.getMessage(), e.isRetryable(), e.requestId());
        } catch (RuntimeException e) {
            System.out.println("error: " + e.getMessage());
        }
    }
}