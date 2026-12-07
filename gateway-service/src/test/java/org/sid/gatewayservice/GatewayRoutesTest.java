package org.sid.gatewayservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.config.GatewayProperties;
import org.springframework.cloud.gateway.filter.FilterDefinition;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Offline checks of the local fallback configuration: config-service and Eureka are disabled,
 * so only the gateway's own application.yml is used. No business service is called:
 * CORS preflight requests are answered by the gateway itself.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.cloud.config.enabled=false",
                "spring.config.import=",
                "eureka.client.enabled=false"
        })
class GatewayRoutesTest {

    private static final String FRONTEND_ORIGIN = "http://localhost:4200";

    @Autowired
    private RouteLocator routeLocator;

    @Autowired
    private GatewayProperties gatewayProperties;

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void localConfigurationDeclaresTheThreeServiceRoutes() {
        List<Route> routes = routeLocator.getRoutes().collectList().block();

        assertThat(routes).isNotNull();
        Map<String, String> uriById = routes.stream()
                .collect(Collectors.toMap(Route::getId, route -> route.getUri().toString()));
        assertThat(uriById).containsExactlyInAnyOrderEntriesOf(Map.of(
                "beneficiary-service", "lb://BENEFICIARY-SERVICE",
                "transfer-service", "lb://TRANSFER-SERVICE",
                "chat-bot-service", "lb://CHAT-BOT-SERVICE"));
        // One filter per route (StripPrefix, checked below)
        assertThat(routes).allSatisfy(route -> assertThat(route.getFilters()).hasSize(1));
    }

    @Test
    void everyRouteMatchesItsServicePrefixAndStripsIt() {
        // "/beneficiary-service/api/queries/beneficiaries" must reach the service as "/api/queries/beneficiaries"
        List<RouteDefinition> definitions = gatewayProperties.getRoutes();

        assertThat(definitions).hasSize(3).allSatisfy(definition -> {
            assertThat(definition.getPredicates()).singleElement().satisfies(predicate -> {
                assertThat(predicate.getName()).isEqualTo("Path");
                assertThat(predicate.getArgs().values()).containsExactly("/" + definition.getId() + "/**");
            });
            assertThat(definition.getFilters()).singleElement().satisfies((FilterDefinition filter) -> {
                assertThat(filter.getName()).isEqualTo("StripPrefix");
                assertThat(filter.getArgs().values()).containsExactly("1");
            });
        });
    }

    @Test
    void corsPreflightFromTheAngularFrontendIsAllowed() {
        webTestClient.options()
                .uri("/beneficiary-service/api/commands/beneficiaries")
                .header(HttpHeaders.ORIGIN, FRONTEND_ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name())
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, HttpHeaders.CONTENT_TYPE)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND_ORIGIN)
                .expectHeader().value(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, methods -> assertThat(methods).contains("POST"));
    }

    @Test
    void corsPreflightFromAnUnknownOriginIsRejected() {
        webTestClient.options()
                .uri("/transfer-service/api/commands/transfers")
                .header(HttpHeaders.ORIGIN, "http://evil.example.com")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name())
                .exchange()
                .expectStatus().isForbidden()
                .expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }

    @Test
    void gatewayActuatorEndpointIsReadOnly() {
        webTestClient.get().uri("/actuator/gateway/routes")
                .exchange()
                .expectStatus().isOk();
        // Write operations (refresh, add/delete a route) are not exposed
        webTestClient.post().uri("/actuator/gateway/refresh")
                .exchange()
                .expectStatus().is4xxClientError();
    }
}
