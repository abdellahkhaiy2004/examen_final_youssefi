package org.sid.configservice;

import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.cloud.config.environment.Environment;
import org.springframework.cloud.config.environment.PropertySource;
import org.springframework.cloud.config.server.environment.NativeEnvironmentProperties;
import org.springframework.cloud.config.server.environment.NativeEnvironmentRepository;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Offline checks of the centralized configuration files ({@code classpath:/config-repo}).
 * No HTTP server, Eureka or Axon Server is needed.
 */
class ConfigRepositoryTest {

    /** Local fallback of the gateway, read from the sibling module (Maven runs the tests in the module directory). */
    private static final String GATEWAY_LOCAL_YML = "../gateway-service/src/main/resources/application.yml";

    private static Properties load(String file) {
        ClassPathResource resource = new ClassPathResource("config-repo/" + file);
        assertThat(resource.exists()).as("config-repo/%s exists", file).isTrue();
        return yaml(resource);
    }

    private static Properties yaml(Resource resource) {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(resource);
        return yaml.getObject();
    }

    /** Gateway behaviour settings (routes, CORS, load-balancer cache, Eureka refresh), sorted by key. */
    private static Map<String, Object> gatewayBehaviour(Properties props) {
        Map<String, Object> selected = new TreeMap<>();
        props.forEach((key, value) -> {
            String name = key.toString();
            if (name.startsWith("spring.cloud.gateway.") || name.startsWith("spring.cloud.loadbalancer.")
                    || name.equals("eureka.client.registry-fetch-interval-seconds")
                    || name.startsWith("management.endpoint.gateway.")
                    || name.equals("management.endpoints.web.exposure.include")) {
                selected.put(name, value);
            }
        });
        return selected;
    }

    @Test
    void sharedConfigurationPointsToEurekaAndAxonServer() {
        Properties props = load("application.yml");
        assertThat(props.getProperty("eureka.client.service-url.defaultZone"))
                .isEqualTo("${EUREKA_URL:http://localhost:8761/eureka}");
        assertThat(props.getProperty("axon.axonserver.servers")).isEqualTo("${AXON_SERVER:localhost:8124}");
        assertThat(props.getProperty("axon.serializer.general")).isEqualTo("jackson");
        assertThat(props.getProperty("axon.serializer.events")).isEqualTo("jackson");
        assertThat(props.getProperty("axon.serializer.messages")).isEqualTo("jackson");
        assertThat(props.getProperty("management.endpoints.web.exposure.include")).isEqualTo("*");
    }

    @Test
    void sharedConfigurationShortensEurekaLeasesAndPublishesTheConfigSource() {
        Properties props = load("application.yml");
        assertThat(props.getProperty("eureka.instance.lease-renewal-interval-in-seconds")).isEqualTo("10");
        assertThat(props.getProperty("eureka.instance.lease-expiration-duration-in-seconds")).isEqualTo("30");
        assertThat(props.getProperty("management.info.env.enabled")).isEqualTo("true");
        assertThat(props.getProperty("info.config-source")).isEqualTo("${bank.config-source}");
    }

    @Test
    void businessServicesHaveTheirDatabaseAndMcpServerName() {
        Properties beneficiary = load("beneficiary-service.yml");
        assertThat(beneficiary.getProperty("spring.datasource.url")).contains("beneficiaries-db");
        assertThat(beneficiary.getProperty("spring.ai.mcp.server.name")).isEqualTo("beneficiary-mcp-server");

        Properties transfer = load("transfer-service.yml");
        assertThat(transfer.getProperty("spring.datasource.url")).contains("transfers-db");
        assertThat(transfer.getProperty("spring.ai.mcp.server.name")).isEqualTo("transfer-mcp-server");
        assertThat(transfer.getProperty("bank.transfer.beneficiary-check-timeout-seconds")).isEqualTo("5");
    }

    @Test
    void gatewayDeclaresTheThreeRoutesAndCors() {
        Properties props = load("gateway-service.yml");
        String prefix = "spring.cloud.gateway.server.webflux.";
        Map<String, String> routes = new HashMap<>();
        for (int i = 0; i < 3; i++) {
            routes.put(props.getProperty(prefix + "routes[" + i + "].id"), props.getProperty(prefix + "routes[" + i + "].uri"));
            assertThat(props.getProperty(prefix + "routes[" + i + "].filters[0]")).isEqualTo("StripPrefix=1");
        }
        assertThat(routes).containsExactlyInAnyOrderEntriesOf(Map.of(
                "beneficiary-service", "lb://BENEFICIARY-SERVICE",
                "transfer-service", "lb://TRANSFER-SERVICE",
                "chat-bot-service", "lb://CHAT-BOT-SERVICE"));
        String cors = prefix + "globalcors.cors-configurations[/**].";
        assertThat(List.of(props.getProperty(cors + "allowed-origins[0]"), props.getProperty(cors + "allowed-origins[1]")))
                .containsExactlyInAnyOrder("http://localhost:4200", "http://localhost");
        // Fast discovery of (re)started services
        assertThat(props.getProperty("spring.cloud.loadbalancer.cache.ttl")).isEqualTo("5s");
        assertThat(props.getProperty("eureka.client.registry-fetch-interval-seconds")).isEqualTo("5");
    }

    @Test
    void gatewayOverridesTheSharedActuatorExposure() {
        // The single public entry point must not inherit the shared "*" (env, writable gateway endpoint...)
        Properties props = load("gateway-service.yml");
        assertThat(props.getProperty("management.endpoints.web.exposure.include")).isEqualTo("health,info,gateway");
        assertThat(props.getProperty("management.endpoint.gateway.access")).isEqualTo("read-only");
    }

    @Test
    void gatewayLocalFallbackIsTheSameAsTheCentralizedConfiguration() {
        FileSystemResource local = new FileSystemResource(GATEWAY_LOCAL_YML);
        assumeTrue(local.exists(), "gateway-service module not found next to config-service");

        assertThat(gatewayBehaviour(yaml(local)))
                .as("gateway-service application.yml must stay in sync with config-repo/gateway-service.yml")
                .isEqualTo(gatewayBehaviour(load("gateway-service.yml")));
    }

    @Test
    void chatBotUsesOpenAiAndBothMcpServers() {
        Properties props = load("chat-bot-service.yml");
        assertThat(props.getProperty("spring.ai.openai.api-key")).isEqualTo("${OPENAI_API_KEY:not-set}");
        assertThat(props.getProperty("spring.ai.openai.chat.options.model")).isEqualTo("${OPENAI_MODEL:gpt-4o-mini}");
        assertThat(props.getProperty("spring.ai.mcp.client.sse.connections.beneficiary.url"))
                .isEqualTo("${BENEFICIARY_MCP_URL:http://localhost:8081}");
        assertThat(props.getProperty("spring.ai.mcp.client.sse.connections.transfer.url"))
                .isEqualTo("${TRANSFER_MCP_URL:http://localhost:8082}");
    }

    @Test
    void nativeRepositoryServesServiceFileThenSharedFile() {
        NativeEnvironmentProperties properties = new NativeEnvironmentProperties();
        properties.setSearchLocations(new String[]{"classpath:/config-repo"});
        NativeEnvironmentRepository repository =
                new NativeEnvironmentRepository(new StandardEnvironment(), properties, ObservationRegistry.NOOP);

        Environment environment = repository.findOne("beneficiary-service", "default", null);

        List<String> sources = environment.getPropertySources().stream().map(PropertySource::getName).toList();
        assertThat(sources).hasSize(2);
        assertThat(sources.get(0)).endsWith("beneficiary-service.yml");
        assertThat(sources.get(1)).endsWith("application.yml");
        assertThat(environment.getPropertySources().get(0).getSource().get("bank.welcome-message"))
                .isEqualTo("Beneficiary service configured by config-service");
    }
}
