package org.sid.transferservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI available at {@code /swagger-ui.html}. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI transferServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Transfer service API")
                .description("Bank transfers - CQRS and Event Sourcing with Axon Framework")
                .version("1.0.0")
                .contact(new Contact().name("Abdellah Khaiy - GLSID, ENSET Mohammedia")));
    }
}
