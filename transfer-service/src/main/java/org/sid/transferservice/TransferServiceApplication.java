package org.sid.transferservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Transfer micro-service: write side (Axon aggregate + Event Store) and read side
 * (JPA projection + query handlers) of the CQRS / Event Sourcing architecture.
 * It also exposes the read side to the chatbot as an MCP server.
 */
@SpringBootApplication
public class TransferServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TransferServiceApplication.class, args);
    }
}
