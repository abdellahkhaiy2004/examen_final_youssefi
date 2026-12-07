package org.sid.beneficiaryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Beneficiary micro-service.
 * <ul>
 *     <li>Command side: {@code BeneficiaryAggregate} (event sourced, events stored in Axon Server).</li>
 *     <li>Query side: JPA read model fed by an event handler and exposed through Axon query handlers.</li>
 *     <li>MCP server: read-only tools on top of the query side, used by the chat-bot service.</li>
 * </ul>
 *
 * @author Abdellah Khaiy (GLSID, ENSET Mohammedia)
 */
@SpringBootApplication
public class BeneficiaryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BeneficiaryServiceApplication.class, args);
    }
}
