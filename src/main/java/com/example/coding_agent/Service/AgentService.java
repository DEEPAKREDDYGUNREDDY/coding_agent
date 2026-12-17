package com.example.coding_agent.Service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;
import com.example.coding_agent.Model.ModelResponse;
import java.time.Duration;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.metadata.Usage;

@Component
public class AgentService {

    private final ChatClient chatClient;

    public AgentService(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

        /** Spring AI's ChatResponse -> our ModelResponse. */
    private ModelResponse toModelResponse(ChatResponse raw, Duration latency) {
        Generation result = raw.getResult();

        String text = (result != null && result.getOutput() != null)
                ? result.getOutput().getText() : null;

        String stopReason = (result != null && result.getMetadata() != null)
                ? result.getMetadata().getFinishReason() : null;

        Usage usage = raw.getMetadata().getUsage();
        long in  = (usage == null || usage.getPromptTokens() == null)     ? 0 : usage.getPromptTokens();
        long out = (usage == null || usage.getCompletionTokens() == null) ? 0 : usage.getCompletionTokens();

        System.out.println("Claude raw response: " + result);
        System.out.println("Claude raw response: " + text);
        System.out.println("Claude raw response: " + in + " input tokens, " + out + " output tokens, stop reason: " + stopReason);

        return new ModelResponse(text, stopReason, in, out, raw.getMetadata().getModel(), latency);
    }

    /** Calls Claude once and returns our own ModelResponse. */
    public ModelResponse call(String systemPrompt, String userMessage) {
        long start = System.nanoTime();

        ChatResponse raw = chatClient.prompt()
                .system(systemPrompt)
                .user(userMessage)
                .call()
                .chatResponse();

        System.out.println("Claude raw response: " + raw);

        Duration latency = Duration.ofNanos(System.nanoTime() - start);
        return toModelResponse(raw, latency);


   
 }
}


