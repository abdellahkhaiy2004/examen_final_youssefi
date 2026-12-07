package org.sid.gatewayservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Reactive API gateway (Spring Cloud Gateway on WebFlux).
 * <p>
 * Single entry point of the platform for the Angular frontend:
 * {@code /beneficiary-service/**}, {@code /transfer-service/**} and {@code /chat-bot-service/**}
 * are forwarded (prefix stripped) to the instances registered in Eureka ({@code lb://SERVICE-NAME}).
 * The routes and the global CORS policy are loaded from config-service ({@code gateway-service.yml}),
 * with the same values kept in the local {@code application.yml} as a fallback.
 * Configured routes: {@code GET http://localhost:8080/actuator/gateway/routes}.
 *
 * @author Abdellah Khaiy
 */
@SpringBootApplication
public class GatewayServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayServiceApplication.class, args);
    }
}
