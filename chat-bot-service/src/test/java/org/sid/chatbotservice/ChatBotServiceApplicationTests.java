package org.sid.chatbotservice;

import org.junit.jupiter.api.Test;
import org.sid.chatbotservice.mcp.McpToolRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts the whole application OFFLINE: no config-service, no Eureka, no OpenAI key and both MCP servers
 * unreachable (port 1 refuses connections). The application must start anyway and degrade gracefully.
 */
@SpringBootTest(properties = {
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.ai.openai.api-key=not-set",
        "spring.ai.mcp.client.sse.connections.beneficiary.url=http://localhost:1",
        "spring.ai.mcp.client.sse.connections.transfer.url=http://localhost:1"
})
@AutoConfigureMockMvc
class ChatBotServiceApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private McpToolRegistry toolRegistry;

    @Test
    void startsWithoutMcpServersAndWithoutOpenAiKey() throws Exception {
        toolRegistry.refreshAll(); // same as the periodic background refresh

        mockMvc.perform(get("/api/chat/tools"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/chat/tools/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].server").value("beneficiary"))
                .andExpect(jsonPath("$[0].connected").value(false))
                .andExpect(jsonPath("$[0].error").value(containsString("ConnectException")))
                .andExpect(jsonPath("$[1].server").value("transfer"));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Combien de virements ?\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(containsString("OPENAI_API_KEY")));
    }
}
