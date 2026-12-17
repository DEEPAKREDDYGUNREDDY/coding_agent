package com.example.coding_agent.adapter;

import com.example.coding_agent.Model.Conversation;
import com.example.coding_agent.Model.ModelResponse;
import com.example.coding_agent.Service.AgentService;
import com.example.coding_agent.Service.CostCalculator;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Scanner;

@Component
public class CliRunner implements CommandLineRunner {

    private static final String SYSTEM_PROMPT =
            "You are CodePilot, a helpful coding assistant. Be concise.";

    private final AgentService agentService;
    private final CostCalculator costCalculator;

    public CliRunner(AgentService agentService, CostCalculator costCalculator) {
        this.agentService = agentService;
        this.costCalculator = costCalculator;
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

            switch (input) {
                case "/exit" -> { System.out.println("bye"); return; }
                case "/help" -> System.out.println("/help  /cost  /reset  /exit");
                case "/reset" -> { conversation.clear(); System.out.println("history cleared"); }
                case "/cost" -> System.out.printf("session: %d in + %d out | $%s | %d messages%n",
                        conversation.totalInputTokens(), conversation.totalOutputTokens(),
                        conversation.totalCost(), conversation.size());
                default -> chat(conversation, input);
            }
        }
    }

    private void chat(Conversation conversation, String input) {
        try {
            ModelResponse r = agentService.call(SYSTEM_PROMPT, conversation, input);
            BigDecimal cost = costCalculator.cost(r);
            conversation.record(r, cost);

            System.out.println("claude> " + r.text());
            System.out.printf("[%d in + %d out | $%s | %d ms | %s]%n",
                    r.inputTokens(), r.outputTokens(), cost, r.latency().toMillis(), r.stopReason());
        } catch (RuntimeException e) {
            System.out.println("error: " + e.getMessage());   // one bad call shouldn't kill the app
        }
    }
}