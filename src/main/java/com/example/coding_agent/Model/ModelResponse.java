package com.example.coding_agent.Model;

import java.time.Duration;

public record ModelResponse(
        String text,          // Claude's answer
        String stopReason,    // "end_turn", "tool_use", "max_tokens"
        long inputTokens,
        long outputTokens,
        String model,
        Duration latency
) {
    public long totalTokens() {
        return inputTokens + outputTokens;
    }
}