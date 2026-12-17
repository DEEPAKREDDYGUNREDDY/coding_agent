package com.example.coding_agent.Model;

import java.time.Duration;

public record ModelResponse(
        String text,          // Claude's answer (null if it only requested tools)
        String stopReason,    // "end_turn", "tool_use", "max_tokens"
        long inputTokens,
        long outputTokens,
        String model,
        Duration latency,     // includes retry waits
        int attempts          // 1 = first try worked
) {
    public long totalTokens() {
        return inputTokens + outputTokens;
    }
}