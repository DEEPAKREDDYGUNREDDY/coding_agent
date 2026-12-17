package com.example.coding_agent.Model;


import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Holds the message history and running totals for one chat session. */
public class Conversation {

    private final List<Message> messages = new ArrayList<>();
    private long totalInputTokens;
    private long totalOutputTokens;
    private BigDecimal totalCost = BigDecimal.ZERO;

    public void addUser(String text) {
        messages.add(new UserMessage(text));
    }

    public void addAssistant(String text) {
        messages.add(new AssistantMessage(text));
    }

    /** Undo the last message (used when a call fails). */
    public void removeLast() {
        if (!messages.isEmpty()) messages.remove(messages.size() - 1);
    }

    /** Read-only copy, so nobody outside can change the history. */
    public List<Message> messages() {
        return List.copyOf(messages);
    }
    /** Replace the whole history (used after tool calls add assistant + tool-result messages). */
    public void replaceWith(List<Message> newHistory) {
        messages.clear();
        messages.addAll(newHistory);
    }

    /** Roll back to an earlier size (used when a turn fails half-way). */
    public void truncate(int size) {
        while (messages.size() > size) {
            messages.remove(messages.size() - 1);
        }
    }

    public void record(ModelResponse response, BigDecimal cost) {
        totalInputTokens += response.inputTokens();
        totalOutputTokens += response.outputTokens();
        totalCost = totalCost.add(cost);
    }

    public void clear() {
        messages.clear();
        totalInputTokens = 0;
        totalOutputTokens = 0;
        totalCost = BigDecimal.ZERO;
    }

    public int size()               { return messages.size(); }
    public long totalInputTokens()  { return totalInputTokens; }
    public long totalOutputTokens() { return totalOutputTokens; }
    public BigDecimal totalCost()   { return totalCost; }
}