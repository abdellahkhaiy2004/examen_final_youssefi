package org.sid.discoveryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * Discovery service (Netflix Eureka server).
 * <p>
 * Every microservice of the bank platform (config, gateway, beneficiary, transfer, chat-bot)
 * registers here so that the gateway can route requests with {@code lb://SERVICE-NAME} URIs.
 * The dashboard is available at <a href="http://localhost:8761">http://localhost:8761</a>.
 *
 * @author Abdellah Khaiy
 */
@SpringBootApplication
@EnableEurekaServer
public class DiscoveryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DiscoveryServiceApplication.class, args);
    }
}
