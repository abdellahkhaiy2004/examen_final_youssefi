package org.sid.chatbotservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts the whole application OFFLINE with an EMPTY OpenAI key, as with a line {@code OPENAI_API_KEY=}
 * in the .env file. Without the blank-key fallback the Spring AI OpenAI auto-configuration would stop the
 * context ("OpenAI API key must be set").
 */
@SpringBootTest(properties = {
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.ai.openai.api-key=",
        "spring.ai.mcp.client.sse.connections.beneficiary.url=http://localhost:1",
        "spring.ai.mcp.client.sse.connections.transfer.url=http://localhost:1"
})
@AutoConfigureMockMvc
class BlankOpenAiKeyStartupTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void startsWithAnEmptyKeyAndAnswers503OnChat() throws Exception {
        mockMvc.perform(get("/api/chat/tools"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Combien de virements ?\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message").value(containsString("OPENAI_API_KEY")));
    }
}
