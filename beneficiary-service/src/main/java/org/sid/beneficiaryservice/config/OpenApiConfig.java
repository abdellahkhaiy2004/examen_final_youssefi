package org.sid.beneficiaryservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger / OpenAPI documentation, available at {@code /swagger-ui.html}. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI beneficiaryOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Beneficiary service API")
                .description("Beneficiary management with CQRS and Event Sourcing (Axon Framework / Axon Server)")
                .version("1.0.0")
                .contact(new Contact().name("Abdellah Khaiy (GLSID, ENSET Mohammedia)")));
    }
}
