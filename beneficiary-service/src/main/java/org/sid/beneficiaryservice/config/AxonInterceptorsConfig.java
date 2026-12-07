package org.sid.beneficiaryservice.config;

import org.axonframework.commandhandling.CommandBus;
import org.axonframework.queryhandling.QueryBus;
import org.sid.beneficiaryservice.exceptions.BusinessErrorInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

/** Registers the {@link BusinessErrorInterceptor} on the command handlers and the query handlers. */
@Configuration
public class AxonInterceptorsConfig {

    @Autowired
    public void registerInterceptors(CommandBus commandBus, QueryBus queryBus) {
        BusinessErrorInterceptor interceptor = new BusinessErrorInterceptor();
        commandBus.registerHandlerInterceptor(interceptor);
        queryBus.registerHandlerInterceptor(interceptor);
    }
}
