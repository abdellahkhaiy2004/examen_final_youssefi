package org.sid.chatbotservice.mcp;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sid.chatbotservice.config.McpDiscoveryProperties;
import org.sid.chatbotservice.dto.McpServerStatusDTO;
import org.sid.chatbotservice.dto.McpToolDTO;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpSseClientProperties;
import org.springframework.ai.tool.ToolCallback;

import java.net.ConnectException;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Tool discovery logic, with mocked MCP clients (no MCP server needed). */
class McpToolRegistryTest {

    private final McpClientFactory clientFactory = mock(McpClientFactory.class);
    private McpToolRegistry registry;

    @BeforeEach
    void setUp() {
        McpSseClientProperties sseProperties = new McpSseClientProperties();
        // inserted in reverse order on purpose: the registry must sort the connections by name
        sseProperties.getConnections().put("transfer",
                new McpSseClientProperties.SseParameters("http://localhost:8082", null));
        sseProperties.getConnections().put("beneficiary",
                new McpSseClientProperties.SseParameters("http://localhost:8081", "/sse"));
        McpDiscoveryProperties discoveryProperties = new McpDiscoveryProperties(Duration.ofSeconds(15),
                Duration.ofSeconds(1), Duration.ofSeconds(5), List.of("list", "get", "search", "count"));
        registry = new McpToolRegistry(sseProperties, clientFactory, discoveryProperties);
    }

    @Test
    void nothingIsAvailableBeforeTheFirstRefreshAndReadsNeverTouchTheNetwork() {
        assertThat(registry.listTools()).isEmpty();
        assertThat(registry.toolCallbacks()).isEmpty();
        assertThat(registry.serverStatus()).extracting(McpServerStatusDTO::error)
                .containsOnly("not connected yet");
        verify(clientFactory, never()).create(anyString(), anyString(), any());
    }

    @Test
    void listsTheReadOnlyToolsOfAllServers() {
        McpSyncClient beneficiary = client(tool("listBeneficiaries"), tool("searchBeneficiaries"));
        McpSyncClient transfer = client(tool("getTransferStatistics"));
        when(clientFactory.create("beneficiary", "http://localhost:8081", "/sse")).thenReturn(beneficiary);
        when(clientFactory.create("transfer", "http://localhost:8082", null)).thenReturn(transfer);

        registry.refreshAll();
        List<McpToolDTO> tools = registry.listTools();

        assertThat(tools).extracting(McpToolDTO::server, McpToolDTO::name).containsExactly(
                tuple("beneficiary", "listBeneficiaries"),
                tuple("beneficiary", "searchBeneficiaries"),
                tuple("transfer", "getTransferStatistics"));
        assertThat(tools.getFirst().description()).isEqualTo("description of listBeneficiaries");
        verify(beneficiary).initialize();
        verify(transfer).initialize();
    }

    @Test
    void neverExposesToolsThatAreNotReadOnly() {
        McpSchema.Tool destructive = McpSchema.Tool.builder()
                .name("getAndDeleteEverything")
                .description("flagged as destructive by the server")
                .annotations(new McpSchema.ToolAnnotations(null, false, true, false, false, false))
                .build();
        McpSyncClient beneficiary = client(tool("listBeneficiaries"), tool("createBeneficiary"),
                tool("deleteBeneficiary"), destructive);
        when(clientFactory.create(eq("beneficiary"), anyString(), anyString())).thenReturn(beneficiary);
        when(clientFactory.create(eq("transfer"), anyString(), isNull())).thenThrow(connectionRefused());

        registry.refreshAll();

        assertThat(registry.listTools()).extracting(McpToolDTO::name).containsExactly("listBeneficiaries");
        assertThat(registry.toolCallbacks()).extracting(callback -> callback.getToolDefinition().name())
                .containsExactly("listBeneficiaries");
    }

    @Test
    void aServerThatIsDownIsSkippedAndReportedInTheStatus() {
        McpSyncClient beneficiary = client(tool("listBeneficiaries"));
        when(clientFactory.create(eq("beneficiary"), anyString(), anyString())).thenReturn(beneficiary);
        McpSyncClient transfer = mock(McpSyncClient.class);
        when(transfer.initialize()).thenThrow(connectionRefused());
        when(clientFactory.create(eq("transfer"), anyString(), isNull())).thenReturn(transfer);

        registry.refreshAll();

        assertThat(registry.listTools()).extracting(McpToolDTO::name).containsExactly("listBeneficiaries");
        List<McpServerStatusDTO> status = registry.serverStatus();
        assertThat(status).extracting(McpServerStatusDTO::server).containsExactly("beneficiary", "transfer");
        assertThat(status.get(0).connected()).isTrue();
        assertThat(status.get(0).toolCount()).isEqualTo(1);
        assertThat(status.get(0).error()).isNull();
        assertThat(status.get(1).connected()).isFalse();
        assertThat(status.get(1).error()).isEqualTo("ConnectException: Connection refused");
        verify(transfer).close(); // the half-open client is released
    }

    @Test
    void returnsNoToolWhenEveryServerIsDown() {
        when(clientFactory.create(anyString(), anyString(), any())).thenThrow(connectionRefused());

        registry.refreshAll();

        assertThat(registry.listTools()).isEmpty();
        assertThat(registry.toolCallbacks()).isEmpty();
        assertThat(registry.serverStatus()).noneMatch(McpServerStatusDTO::connected);
    }

    @Test
    void picksUpTheToolsOfAServerStartedAfterTheChatBot() {
        McpSyncClient beneficiary = client(tool("listBeneficiaries"));
        when(clientFactory.create(eq("beneficiary"), anyString(), anyString()))
                .thenThrow(connectionRefused())
                .thenReturn(beneficiary);
        when(clientFactory.create(eq("transfer"), anyString(), isNull())).thenThrow(connectionRefused());

        registry.refreshAll();
        assertThat(registry.listTools()).isEmpty();

        registry.refreshAll(); // next periodic refresh: beneficiary-service is now up
        assertThat(registry.listTools()).extracting(McpToolDTO::name).containsExactly("listBeneficiaries");
        verify(clientFactory, times(2)).create(eq("beneficiary"), anyString(), anyString());
    }

    @Test
    void keepsAHealthyConnectionAndRefreshesItsToolList() {
        McpSyncClient beneficiary = client(tool("listBeneficiaries"));
        when(clientFactory.create(eq("beneficiary"), anyString(), anyString())).thenReturn(beneficiary);
        when(clientFactory.create(eq("transfer"), anyString(), isNull())).thenThrow(connectionRefused());
        registry.refreshAll();

        when(beneficiary.listTools()).thenReturn(new McpSchema.ListToolsResult(
                List.of(tool("listBeneficiaries"), tool("countBeneficiariesByType")), null));
        registry.refreshAll();

        assertThat(registry.listTools()).extracting(McpToolDTO::name)
                .containsExactly("listBeneficiaries", "countBeneficiariesByType");
        verify(clientFactory, times(1)).create(eq("beneficiary"), anyString(), anyString()); // no reconnection
    }

    @Test
    void reconnectsWhenAnEstablishedConnectionIsLost() {
        McpSyncClient oldClient = client(tool("listBeneficiaries"));
        McpSyncClient newClient = client(tool("listBeneficiaries"), tool("countBeneficiariesByType"));
        when(clientFactory.create(eq("beneficiary"), anyString(), anyString()))
                .thenReturn(oldClient)
                .thenReturn(newClient);
        when(clientFactory.create(eq("transfer"), anyString(), isNull())).thenThrow(connectionRefused());
        registry.refreshAll();
        assertThat(registry.listTools()).hasSize(1);

        // beneficiary-service restarted: the old SSE session is gone
        when(oldClient.listTools()).thenThrow(new IllegalStateException("session closed"));
        registry.refreshAll();

        assertThat(registry.listTools()).extracting(McpToolDTO::name)
                .containsExactly("listBeneficiaries", "countBeneficiariesByType");
        verify(oldClient).close();
        verify(newClient).initialize();
    }

    @Test
    void toolCallbacksUseTheToolNamesAndDescriptionsOfTheServer() {
        McpSyncClient beneficiary = client(tool("getBeneficiaryById"));
        McpSyncClient transfer = client(tool("listTransfers"), tool("getBeneficiaryById"));
        when(clientFactory.create(eq("beneficiary"), anyString(), anyString())).thenReturn(beneficiary);
        when(clientFactory.create(eq("transfer"), anyString(), isNull())).thenReturn(transfer);
        registry.refreshAll();

        List<ToolCallback> callbacks = registry.toolCallbacks();

        // a duplicated name is kept only once (OpenAI requires unique function names)
        assertThat(callbacks).extracting(callback -> callback.getToolDefinition().name())
                .containsExactly("getBeneficiaryById", "listTransfers");
        assertThat(callbacks.getFirst().getToolDefinition().description())
                .isEqualTo("description of getBeneficiaryById");
    }

    @Test
    void closesTheClientsOnShutdown() {
        McpSyncClient beneficiary = client(tool("listBeneficiaries"));
        when(clientFactory.create(eq("beneficiary"), anyString(), anyString())).thenReturn(beneficiary);
        when(clientFactory.create(eq("transfer"), anyString(), isNull())).thenThrow(connectionRefused());
        registry.refreshAll();

        registry.destroy();

        verify(beneficiary).close();
        assertThat(registry.listTools()).isEmpty();
    }

    // ----- helpers -----

    private static McpSchema.Tool tool(String name) {
        return McpSchema.Tool.builder()
                .name(name)
                .description("description of " + name)
                .inputSchema(new McpSchema.JsonSchema("object", null, null, null, null, null))
                .build();
    }

    private static McpSyncClient client(McpSchema.Tool... tools) {
        McpSyncClient client = mock(McpSyncClient.class);
        when(client.listTools()).thenReturn(new McpSchema.ListToolsResult(List.of(tools), null));
        return client;
    }

    private static RuntimeException connectionRefused() {
        return new RuntimeException("Client failed to initialize", new ConnectException("Connection refused"));
    }
}
