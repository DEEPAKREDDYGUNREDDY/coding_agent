package com.example.coding_agent.adapter;

import com.example.coding_agent.Model.ModelResponse;
import com.example.coding_agent.Service.AgentService;
import com.example.coding_agent.Service.CostCalculator;   // adjust to where you put it
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class CliRunner implements CommandLineRunner {

    private final AgentService agentService;
    private final CostCalculator costCalculator;

    public CliRunner(AgentService agentService, CostCalculator costCalculator) {
        this.agentService = agentService;
        this.costCalculator = costCalculator;
    }

    @Override
    public void run(String... args) {
        ModelResponse r = agentService.call(
                "You are a helpful coding assistant. Answer in 2 lines.",
                "What is a Java record?");

        System.out.println(r.text());
        System.out.println("model=" + r.model() + " | stop=" + r.stopReason());
        System.out.println("tokens: " + r.inputTokens() + " in + " + r.outputTokens() + " out = " + r.totalTokens());
        System.out.println("latency: " + r.latency().toMillis() + " ms");

        BigDecimal cost = costCalculator.cost(r);
        System.out.println("cost: $" + cost);
    }
}