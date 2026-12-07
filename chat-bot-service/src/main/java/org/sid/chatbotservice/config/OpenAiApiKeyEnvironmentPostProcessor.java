package org.sid.chatbotservice.config;

import org.apache.commons.logging.Log;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

import java.util.Map;

/**
 * Keeps the application alive when the OpenAI key is present but EMPTY.
 *
 * <p>{@code ${OPENAI_API_KEY:not-set}} falls back to {@code not-set} only when the variable is absent.
 * With a line such as {@code OPENAI_API_KEY=} in the {@code .env} file (or an empty environment
 * variable) the key resolves to {@code ""}, and the Spring AI OpenAI auto-configuration then refuses
 * to start the whole context ("OpenAI API key must be set"), so even {@code /api/chat/tools} would be down.
 *
 * <p>This post-processor runs after all the configuration sources are loaded (local files, {@code .env},
 * config-service) and replaces a blank key by the {@code not-set} marker. The application then starts
 * normally and {@code POST /api/chat} answers 503 with a clear message.
 * It is registered in {@code META-INF/spring.factories}.
 */
public class OpenAiApiKeyEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final String API_KEY_PROPERTY = "spring.ai.openai.api-key";
    static final String KEY_NOT_SET = "not-set";
    static final String PROPERTY_SOURCE_NAME = "blankOpenAiApiKeyFallback";

    private final Log log;

    public OpenAiApiKeyEnvironmentPostProcessor(DeferredLogFactory logFactory) {
        this.log = logFactory.getLog(OpenAiApiKeyEnvironmentPostProcessor.class);
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (!StringUtils.hasText(resolveApiKey(environment))) {
            environment.getPropertySources().addFirst(
                    new MapPropertySource(PROPERTY_SOURCE_NAME, Map.of(API_KEY_PROPERTY, KEY_NOT_SET)));
            log.warn("The OpenAI API key is empty: the assistant is disabled until OPENAI_API_KEY is set");
        }
    }

    private static String resolveApiKey(ConfigurableEnvironment environment) {
        try {
            return environment.getProperty(API_KEY_PROPERTY);
        } catch (IllegalArgumentException unresolvablePlaceholder) {
            return null;
        }
    }

    /** After {@link ConfigDataEnvironmentPostProcessor}, so that every configuration source is already loaded. */
    @Override
    public int getOrder() {
        return ConfigDataEnvironmentPostProcessor.ORDER + 1;
    }
}
