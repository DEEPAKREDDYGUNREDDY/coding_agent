package com.example.coding_agent.Service;

import com.example.coding_agent.Model.Conversation;
import com.example.coding_agent.Model.ModelResponse;
import com.example.coding_agent.tools.ToolAdapter;
import com.example.coding_agent.tools.ToolRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Component
public class AgentService {

    static final int MAX_TOOL_ROUNDS = 10;

    private final ChatClient chatClient;
    private final RetryPolicy retryPolicy;
    private final List<ToolCallback> toolCallbacks;
    private final ToolCallingManager toolCallingManager = ToolCallingManager.builder().build();

    public AgentService(ChatClient.Builder builder, RetryPolicy retryPolicy, ToolRegistry registry) {
        this.chatClient = builder.build();
        this.retryPolicy = retryPolicy;
        this.toolCallbacks = registry.all().stream()
                .<ToolCallback>map(t -> new ToolAdapter(t, registry))
                .toList();
    }

    /** One user turn: loop until Claude gives a final answer (or we hit the round limit). */
    public ModelResponse call(String systemPrompt, Conversation conversation, String userMessage) {
        int checkpoint = conversation.size();           // to roll back if the turn fails
        conversation.addUser(userMessage);

        long start = System.nanoTime();
        long inputTokens = 0, outputTokens = 0;
        int attempts = 0;
        String model = null;

        try {
            for (int round = 1; round <= MAX_TOOL_ROUNDS; round++) {

                // 1. Call Claude with the full history + tool definitions (with retries)
                RetryPolicy.Result<ChatResponse> result = retryPolicy.execute(() -> chatClient.prompt()
                        .system(systemPrompt)
                        .messages(conversation.messages())
                        .options(ToolCallingChatOptions.builder().toolCallbacks(toolCallbacks))  // builder, not .build()
                        .call()
                        .chatResponse());

                ChatResponse raw = result.value();
                attempts += result.attempts();
                model = raw.getMetadata().getModel();
                Usage usage = raw.getMetadata().getUsage();
                if (usage != null) {
                    inputTokens += usage.getPromptTokens() == null ? 0 : usage.getPromptTokens();
                    outputTokens += usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens();
                }

                // 2. No tool calls -> final answer, done
                if (!raw.hasToolCalls()) {
                    String text = textOf(raw);
                    if (text != null && !text.isBlank()) conversation.addAssistant(text);
                    return new ModelResponse(text, finishReason(raw), inputTokens, outputTokens,
                            model, elapsed(start), attempts);
                }

                // 3. Tool calls -> run them, add assistant(tool_use) + tool results to history, loop
                System.out.println("  [round " + round + "]");
                Prompt prompt = new Prompt(conversation.messages(),
                        ToolCallingChatOptions.builder().toolCallbacks(toolCallbacks).build());
                ToolExecutionResult executed = toolCallingManager.executeToolCalls(prompt, raw);
                conversation.replaceWith(executed.conversationHistory());
            }

            // 4. Safety stop: too many rounds
            String msg = "Stopped after " + MAX_TOOL_ROUNDS + " tool rounds without a final answer. "
                    + "Try a more specific question.";
            conversation.addAssistant(msg);
            return new ModelResponse(msg, "max_tool_rounds", inputTokens, outputTokens,
                    model, elapsed(start), attempts);

        } catch (RuntimeException e) {
            conversation.truncate(checkpoint);          // leave history exactly as before this turn
            throw e;
        }
    }

    private static String textOf(ChatResponse raw) {
        Generation g = raw.getResult();
        return (g != null && g.getOutput() != null) ? g.getOutput().getText() : null;
    }

    private static String finishReason(ChatResponse raw) {
        Generation g = raw.getResult();
        return (g != null && g.getMetadata() != null) ? g.getMetadata().getFinishReason() : null;
    }

    private static Duration elapsed(long start) {
        return Duration.ofNanos(System.nanoTime() - start);
    }
}