package org.sid.chatbotservice.services;

import org.sid.chatbotservice.dto.ChatResponseDTO;
import org.sid.chatbotservice.exceptions.AssistantUnavailableException;
import org.sid.chatbotservice.mcp.McpToolRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * The banking assistant: sends the user question to the LLM with the conversation memory
 * and the read-only MCP tools of the beneficiary and transfer services.
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    /** Value used in the configuration when no key is provided ({@code ${OPENAI_API_KEY:not-set}}). */
    static final String KEY_NOT_SET = "not-set";

    static final String MISSING_KEY_MESSAGE = "The assistant is not available: the OpenAI API key is not configured. "
            + "Put OPENAI_API_KEY=<your key> in the .env file (project root or chat-bot-service folder) "
            + "or in the environment, then restart chat-bot-service.";

    private final ChatClient chatClient;
    private final ChatMemory chatMemory;
    private final McpToolRegistry toolRegistry;
    private final String apiKey;
    private final Clock clock;

    @Autowired
    public ChatService(ChatClient chatClient, ChatMemory chatMemory, McpToolRegistry toolRegistry,
                       @Value("${spring.ai.openai.api-key:" + KEY_NOT_SET + "}") String apiKey) {
        this(chatClient, chatMemory, toolRegistry, apiKey, Clock.systemDefaultZone());
    }

    ChatService(ChatClient chatClient, ChatMemory chatMemory, McpToolRegistry toolRegistry,
                String apiKey, Clock clock) {
        this.chatClient = chatClient;
        this.chatMemory = chatMemory;
        this.toolRegistry = toolRegistry;
        this.apiKey = apiKey;
        this.clock = clock;
    }

    public ChatResponseDTO chat(String message, String conversationId) {
        if (!isApiKeyConfigured()) {
            throw new AssistantUnavailableException(MISSING_KEY_MESSAGE);
        }
        String id = StringUtils.hasText(conversationId) ? conversationId.trim() : UUID.randomUUID().toString();
        List<ToolCallback> tools = toolRegistry.toolCallbacks();
        if (tools.isEmpty()) {
            log.warn("No MCP tool available: the assistant will answer without business data");
        }
        try {
            String answer = chatClient.prompt()
                    .system(system -> system.param("today", LocalDate.now(clock).toString()))
                    .user(message)
                    .toolCallbacks(tools)
                    .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, id))
                    .call()
                    .content();
            return new ChatResponseDTO(id, answer);
        } catch (RuntimeException ex) {
            forgetUnansweredQuestion(id);
            throw toUnavailable(ex);
        }
    }

    /**
     * The memory advisor stores the question BEFORE the model is called. When the call fails, the question
     * is removed again, otherwise a retry would send it twice and failed calls would fill the memory window.
     * A successful exchange always ends with the assistant answer, so a trailing USER message is the orphan.
     */
    private void forgetUnansweredQuestion(String conversationId) {
        List<Message> messages = new ArrayList<>(chatMemory.get(conversationId));
        if (messages.isEmpty()) {
            return;
        }
        Message last = messages.get(messages.size() - 1);
        if (last.getMessageType() == MessageType.USER) {
            messages.remove(messages.size() - 1);
            chatMemory.clear(conversationId);
            if (!messages.isEmpty()) {
                chatMemory.add(conversationId, messages);
            }
        }
    }

    /** Forgets a conversation. */
    public void clearConversation(String conversationId) {
        chatMemory.clear(conversationId);
    }

    boolean isApiKeyConfigured() {
        return StringUtils.hasText(apiKey) && !KEY_NOT_SET.equals(apiKey.trim()) && !apiKey.startsWith("${");
    }

    /** Translates an error of the OpenAI call into a clear message (the key itself is never logged). */
    private AssistantUnavailableException toUnavailable(RuntimeException ex) {
        NonTransientAiException nonTransient = findCause(ex, NonTransientAiException.class);
        if (nonTransient != null && startsWithStatus(nonTransient, "401")) {
            log.warn("OpenAI rejected the API key (HTTP 401)");
            return new AssistantUnavailableException("The assistant is not available: the OpenAI API key is invalid "
                    + "or revoked (HTTP 401). Check OPENAI_API_KEY in the .env file.", ex);
        }
        if (nonTransient != null && startsWithStatus(nonTransient, "429")) {
            log.warn("OpenAI quota or rate limit reached (HTTP 429)");
            return new AssistantUnavailableException("The assistant is not available: the OpenAI quota or rate limit "
                    + "has been reached (HTTP 429). Try again later or check the OpenAI billing.", ex);
        }
        if (findCause(ex, ResourceAccessException.class) != null || findCause(ex, TransientAiException.class) != null) {
            log.warn("OpenAI is not reachable: {}", ex.getMessage());
            return new AssistantUnavailableException("The assistant is not available: the OpenAI API cannot be "
                    + "reached right now. Check the network connection and try again.", ex);
        }
        log.warn("Unexpected error while calling the language model: {}", ex.toString());
        log.debug("Language model error details", ex);
        return new AssistantUnavailableException("The assistant is not available: the call to the language model "
                + "failed (" + ex.getClass().getSimpleName() + ").", ex);
    }

    /**
     * Spring AI reports HTTP errors as {@code "HTTP 401 - {...}"} (older versions: {@code "401 - {...}"}).
     */
    private static boolean startsWithStatus(Throwable ex, String status) {
        return ex.getMessage() != null
                && Pattern.compile("^(?:HTTP\\s+)?" + status + "\\b").matcher(ex.getMessage().trim()).find();
    }

    private static <T extends Throwable> T findCause(Throwable ex, Class<T> type) {
        for (Throwable current = ex; current != null; current = current.getCause()) {
            if (type.isInstance(current)) {
                return type.cast(current);
            }
            if (current.getCause() == current) {
                break;
            }
        }
        return null;
    }
}
