package org.sid.chatbotservice.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.sid.chatbotservice.config.ChatClientConfig;
import org.sid.chatbotservice.dto.ChatResponseDTO;
import org.sid.chatbotservice.exceptions.AssistantUnavailableException;
import org.sid.chatbotservice.mcp.McpToolRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.web.client.ResourceAccessException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests of the assistant with a mocked {@link ChatModel}: the real ChatClient, system prompt and
 * conversation memory are used, but OpenAI is never called.
 */
class ChatServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-10T09:00:00Z"), ZoneOffset.UTC);

    private final ChatModel chatModel = mock(ChatModel.class);
    private final McpToolRegistry toolRegistry = mock(McpToolRegistry.class);
    private ChatMemory chatMemory;
    private ChatClient chatClient;

    @BeforeEach
    void setUp() {
        ChatClientConfig config = new ChatClientConfig();
        chatMemory = config.chatMemory(20);
        chatClient = config.bankAssistantChatClient(ChatClient.builder(chatModel), chatMemory);
        when(chatModel.getDefaultOptions()).thenReturn(ToolCallingChatOptions.builder().build());
        when(toolRegistry.toolCallbacks()).thenReturn(List.of());
    }

    private ChatService service(String apiKey) {
        return new ChatService(chatClient, chatMemory, toolRegistry, apiKey, CLOCK);
    }

    private static ChatResponse answer(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    @Test
    void refusesToCallTheModelWhenTheApiKeyIsMissing() {
        for (String missingKey : new String[]{"not-set", "", "  ", null, "${OPENAI_API_KEY}"}) {
            assertThatThrownBy(() -> service(missingKey).chat("hello", null))
                    .isInstanceOf(AssistantUnavailableException.class)
                    .hasMessageContaining("OPENAI_API_KEY")
                    .hasMessageContaining(".env");
        }
        verify(chatModel, never()).call(any(Prompt.class));
        verify(toolRegistry, never()).toolCallbacks();
    }

    @Test
    void answersAndCreatesAConversationIdWhenNoneIsGiven() {
        when(chatModel.call(any(Prompt.class))).thenReturn(answer("Vous avez 3 bénéficiaires."));

        ChatResponseDTO response = service("sk-test").chat("Combien de bénéficiaires ?", null);

        assertThat(response.answer()).isEqualTo("Vous avez 3 bénéficiaires.");
        assertThat(response.conversationId()).isNotBlank();
    }

    @Test
    void sendsTheSystemPromptWithTodayAndTheMcpTools() {
        ToolCallback listBeneficiaries = mock(ToolCallback.class);
        when(listBeneficiaries.getToolDefinition()).thenReturn(ToolDefinition.builder()
                .name("listBeneficiaries").description("List all beneficiaries").inputSchema("{}").build());
        when(toolRegistry.toolCallbacks()).thenReturn(List.of(listBeneficiaries));
        when(chatModel.call(any(Prompt.class))).thenReturn(answer("ok"));

        service("sk-test").chat("Liste des bénéficiaires", "conv-1");

        ArgumentCaptor<Prompt> prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(prompt.capture());
        String system = prompt.getValue().getInstructions().stream()
                .filter(message -> message.getMessageType() == MessageType.SYSTEM)
                .map(Message::getText)
                .findFirst().orElseThrow();
        assertThat(system).contains("Today is 2026-03-10").contains("READ-ONLY").contains("DH")
                .contains("language used by the user");
        assertThat(prompt.getValue().getOptions()).isInstanceOf(ToolCallingChatOptions.class);
        assertThat(((ToolCallingChatOptions) prompt.getValue().getOptions()).getToolCallbacks())
                .containsExactly(listBeneficiaries);
    }

    @Test
    void remembersThePreviousMessagesOfTheSameConversationOnly() {
        when(chatModel.call(any(Prompt.class))).thenReturn(answer("Ahmed Alami"), answer("RIB ..."), answer("?"));
        ChatService service = service("sk-test");

        service.chat("Qui est le premier bénéficiaire ?", "conv-A");
        service.chat("Et son RIB ?", "conv-A");
        service.chat("Et son RIB ?", "conv-B");

        ArgumentCaptor<Prompt> prompts = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(3)).call(prompts.capture());
        List<String> secondCall = texts(prompts.getAllValues().get(1));
        assertThat(secondCall).contains("Qui est le premier bénéficiaire ?", "Ahmed Alami", "Et son RIB ?");
        List<String> otherConversation = texts(prompts.getAllValues().get(2));
        assertThat(otherConversation).doesNotContain("Qui est le premier bénéficiaire ?", "Ahmed Alami");
    }

    @Test
    void clearConversationForgetsTheMessages() {
        when(chatModel.call(any(Prompt.class))).thenReturn(answer("Bonjour"));
        ChatService service = service("sk-test");
        service.chat("Salam", "conv-1");
        assertThat(chatMemory.get("conv-1")).hasSize(2);

        service.clearConversation("conv-1");

        assertThat(chatMemory.get("conv-1")).isEmpty();
    }

    @Test
    void anInvalidKeyGivesAClear503Message() {
        when(chatModel.call(any(Prompt.class)))
                .thenThrow(new NonTransientAiException("HTTP 401 - {\"error\":{\"code\":\"invalid_api_key\"}}"));

        assertThatThrownBy(() -> service("sk-wrong").chat("hello", null))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessageContaining("invalid or revoked")
                .hasMessageContaining("401")
                .hasMessageNotContaining("sk-wrong");
    }

    @Test
    void aQuotaErrorGivesAClear503Message() {
        when(chatModel.call(any(Prompt.class)))
                .thenThrow(new NonTransientAiException("HTTP 429 - {\"error\":{\"code\":\"insufficient_quota\"}}"));

        assertThatThrownBy(() -> service("sk-test").chat("hello", null))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessageContaining("quota or rate limit")
                .hasMessageContaining("429");
    }

    @Test
    void theOlderStatusFormatWithoutHttpPrefixIsAlsoRecognized() {
        when(chatModel.call(any(Prompt.class)))
                .thenThrow(new NonTransientAiException("401 - {\"error\":{\"code\":\"invalid_api_key\"}}"));

        assertThatThrownBy(() -> service("sk-wrong").chat("hello", null))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessageContaining("invalid or revoked");
    }

    @Test
    void anotherClientErrorIsNotMistakenForAnInvalidKey() {
        when(chatModel.call(any(Prompt.class)))
                .thenThrow(new NonTransientAiException("HTTP 400 - {\"error\":{\"code\":\"4010\"}}"));

        assertThatThrownBy(() -> service("sk-test").chat("hello", null))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessageContaining("NonTransientAiException")
                .hasMessageNotContaining("invalid or revoked");
    }

    @Test
    void aFailedCallDoesNotLeaveTheUnansweredQuestionInTheMemory() {
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(answer("Vous avez 3 bénéficiaires."))
                .thenThrow(new ResourceAccessException("I/O error on POST request"))
                .thenReturn(answer("2 virements."));
        ChatService service = service("sk-test");
        service.chat("Combien de bénéficiaires ?", "conv-1");

        assertThatThrownBy(() -> service.chat("Et les virements ?", "conv-1"))
                .isInstanceOf(AssistantUnavailableException.class);
        assertThat(texts(chatMemory.get("conv-1")))
                .containsExactly("Combien de bénéficiaires ?", "Vous avez 3 bénéficiaires.");

        service.chat("Et les virements ?", "conv-1");
        ArgumentCaptor<Prompt> prompts = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(3)).call(prompts.capture());
        assertThat(texts(prompts.getAllValues().get(2)))
                .filteredOn("Et les virements ?"::equals).hasSize(1);
    }

    @Test
    void aFailedFirstQuestionLeavesAnEmptyConversation() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("boom"));

        assertThatThrownBy(() -> service("sk-test").chat("hello", "conv-2"))
                .isInstanceOf(AssistantUnavailableException.class);

        assertThat(chatMemory.get("conv-2")).isEmpty();
    }

    @Test
    void networkErrorsGiveAClear503Message() {
        when(chatModel.call(any(Prompt.class)))
                .thenThrow(new ResourceAccessException("I/O error on POST request"))
                .thenThrow(new TransientAiException("500 - server error"));
        ChatService service = service("sk-test");

        assertThatThrownBy(() -> service.chat("hello", null))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessageContaining("cannot be reached");
        assertThatThrownBy(() -> service.chat("hello", null))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessageContaining("cannot be reached");
    }

    @Test
    void anyOtherModelErrorIsAlsoReportedAs503() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("boom"));

        assertThatThrownBy(() -> service("sk-test").chat("hello", null))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessageContaining("IllegalStateException");
    }

    private static List<String> texts(Prompt prompt) {
        return texts(prompt.getInstructions());
    }

    private static List<String> texts(List<Message> messages) {
        return messages.stream().map(Message::getText).toList();
    }
}
