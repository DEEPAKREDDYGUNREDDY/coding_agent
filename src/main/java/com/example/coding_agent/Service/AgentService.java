package com.example.coding_agent.Service;

import com.example.coding_agent.Model.Conversation;
import com.example.coding_agent.Model.ModelCallException;
import com.example.coding_agent.Model.ModelResponse;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class AgentService {

    private final ChatClient chatClient;
    private final RetryPolicy retryPolicy;

    public AgentService(ChatClient.Builder builder, RetryPolicy retryPolicy) {
        this.chatClient = builder.build();
        this.retryPolicy = retryPolicy;
    }

    /** Sends the whole conversation + the new message to Claude, with retries. */
    public ModelResponse call(String systemPrompt, Conversation conversation, String userMessage) {
        conversation.addUser(userMessage);
        long start = System.nanoTime();

        RetryPolicy.Result<ChatResponse> result;
        try {
            result = retryPolicy.execute(() -> chatClient.prompt()
                    .system(systemPrompt)
                    .messages(conversation.messages())   // full history every call
                    .call()
                    .chatResponse());
        } catch (ModelCallException e) {
            conversation.removeLast();   // failed: don't keep an unanswered user message
            throw e;
        }

        Duration latency = Duration.ofNanos(System.nanoTime() - start);   // includes retry waits
        ModelResponse response = toModelResponse(result.value(), latency, result.attempts());

        if (response.text() != null && !response.text().isBlank()) {
            conversation.addAssistant(response.text());
        }
        return response;
    }

    /** Spring AI's ChatResponse -> our ModelResponse. Spring AI stays inside this class. */
    private ModelResponse toModelResponse(ChatResponse raw, Duration latency, int attempts) {
        Generation result = raw.getResult();

        String text = (result != null && result.getOutput() != null)
                ? result.getOutput().getText() : null;

        String stopReason = (result != null && result.getMetadata() != null)
                ? result.getMetadata().getFinishReason() : null;

        Usage usage = raw.getMetadata().getUsage();
        long in  = (usage == null || usage.getPromptTokens() == null)     ? 0 : usage.getPromptTokens();
        long out = (usage == null || usage.getCompletionTokens() == null) ? 0 : usage.getCompletionTokens();

        return new ModelResponse(text, stopReason, in, out, raw.getMetadata().getModel(), latency, attempts);
    }
}