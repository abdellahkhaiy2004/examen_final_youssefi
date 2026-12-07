package org.sid.chatbotservice.controllers;

import org.junit.jupiter.api.Test;
import org.sid.chatbotservice.dto.ChatResponseDTO;
import org.sid.chatbotservice.dto.McpServerStatusDTO;
import org.sid.chatbotservice.dto.McpToolDTO;
import org.sid.chatbotservice.exceptions.AssistantUnavailableException;
import org.sid.chatbotservice.mcp.McpToolRegistry;
import org.sid.chatbotservice.services.ChatService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web layer tests: no OpenAI, no MCP server, no config/discovery server needed. */
@WebMvcTest(value = ChatRestController.class, properties = {
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false"
})
class ChatRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ChatService chatService;

    @MockitoBean
    private McpToolRegistry toolRegistry;

    @Test
    void postChatReturnsTheAnswerAndTheConversationId() throws Exception {
        when(chatService.chat("Combien de bénéficiaires ?", "conv-1"))
                .thenReturn(new ChatResponseDTO("conv-1", "Il y a 3 bénéficiaires."));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Combien de bénéficiaires ?\",\"conversationId\":\"conv-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value("conv-1"))
                .andExpect(jsonPath("$.answer").value("Il y a 3 bénéficiaires."));
    }

    @Test
    void getChatPassesQueryParameters() throws Exception {
        when(chatService.chat(eq("hello"), isNull())).thenReturn(new ChatResponseDTO("new-conversation", "Hi!"));

        mockMvc.perform(get("/api/chat").param("message", "hello"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value("new-conversation"))
                .andExpect(jsonPath("$.answer").value("Hi!"));
    }

    @Test
    void chatReturns503WithAClearMessageWhenTheOpenAiKeyIsMissing() throws Exception {
        when(chatService.chat(anyString(), any()))
                .thenThrow(new AssistantUnavailableException("The OpenAI API key is not configured"));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("Service Unavailable"))
                .andExpect(jsonPath("$.message").value(containsString("OpenAI API key")))
                .andExpect(jsonPath("$.timestamp").exists());

        mockMvc.perform(get("/api/chat").param("message", "hello"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }

    @Test
    void postChatRejectsABlankMessage() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("message is required"));
        verify(chatService, never()).chat(any(), any());
    }

    @Test
    void postChatRejectsATooLongMessage() throws Exception {
        String longMessage = "a".repeat(4001);
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"" + longMessage + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("message must not exceed 4000 characters"));
    }

    @Test
    void postChatRejectsAMalformedBody() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Malformed JSON body")));
    }

    @Test
    void getChatRejectsAMissingOrBlankMessage() throws Exception {
        mockMvc.perform(get("/api/chat"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("message is required"));

        mockMvc.perform(get("/api/chat").param("message", " "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("message is required"));
        verify(chatService, never()).chat(any(), any());
    }

    @Test
    void toolsEndpointListsTheMcpToolsWithoutCallingTheModel() throws Exception {
        when(toolRegistry.listTools()).thenReturn(List.of(
                new McpToolDTO("beneficiary", "listBeneficiaries", "List all beneficiaries"),
                new McpToolDTO("transfer", "getTransferStatistics", "Transfers per status")));

        mockMvc.perform(get("/api/chat/tools"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].server").value("beneficiary"))
                .andExpect(jsonPath("$[0].name").value("listBeneficiaries"))
                .andExpect(jsonPath("$[1].description").value("Transfers per status"));
        verify(chatService, never()).chat(any(), any());
    }

    @Test
    void toolsEndpointReturnsAnEmptyListWhenNoMcpServerIsReachable() throws Exception {
        when(toolRegistry.listTools()).thenReturn(List.of());

        mockMvc.perform(get("/api/chat/tools"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void toolsStatusEndpointExplainsWhichServerIsDown() throws Exception {
        when(toolRegistry.serverStatus()).thenReturn(List.of(
                new McpServerStatusDTO("beneficiary", "http://localhost:8081", true, 4, null),
                new McpServerStatusDTO("transfer", "http://localhost:8082", false, 0, "ConnectException")));

        mockMvc.perform(get("/api/chat/tools/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].connected").value(true))
                .andExpect(jsonPath("$[0].toolCount").value(4))
                .andExpect(jsonPath("$[1].connected").value(false))
                .andExpect(jsonPath("$[1].error").value("ConnectException"));
    }

    @Test
    void deleteClearsTheConversationMemory() throws Exception {
        mockMvc.perform(delete("/api/chat/conv-1"))
                .andExpect(status().isNoContent());
        verify(chatService).clearConversation("conv-1");
    }
}
