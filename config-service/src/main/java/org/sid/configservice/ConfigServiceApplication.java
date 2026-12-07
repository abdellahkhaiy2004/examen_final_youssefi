package org.sid.configservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * Centralized configuration service (Spring Cloud Config Server).
 * <p>
 * It runs with the {@code native} profile and serves the files of {@code classpath:/config-repo}:
 * {@code application.yml} is shared by every service and {@code <service-name>.yml} holds the
 * service specific settings. Example: {@code GET http://localhost:8888/beneficiary-service/default}.
 *
 * @author Abdellah Khaiy
 */
@SpringBootApplication
@EnableConfigServer
public class ConfigServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConfigServiceApplication.class, args);
    }
}
