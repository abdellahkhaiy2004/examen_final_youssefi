package org.sid.chatbotservice.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.logging.DeferredLogs;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class OpenAiApiKeyEnvironmentPostProcessorTest {

    private final OpenAiApiKeyEnvironmentPostProcessor postProcessor =
            new OpenAiApiKeyEnvironmentPostProcessor(new DeferredLogs());

    private String apiKeyAfterPostProcessing(MockEnvironment environment) {
        postProcessor.postProcessEnvironment(environment, new SpringApplication());
        return environment.getProperty(OpenAiApiKeyEnvironmentPostProcessor.API_KEY_PROPERTY);
    }

    @Test
    void anEmptyOrBlankKeyBecomesNotSet() {
        for (String blank : new String[]{"", "   "}) {
            MockEnvironment environment = new MockEnvironment()
                    .withProperty(OpenAiApiKeyEnvironmentPostProcessor.API_KEY_PROPERTY, blank);
            assertThat(apiKeyAfterPostProcessing(environment)).isEqualTo("not-set");
        }
    }

    @Test
    void aPlaceholderResolvedToAnEmptyVariableBecomesNotSet() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("OPENAI_API_KEY", "")
                .withProperty(OpenAiApiKeyEnvironmentPostProcessor.API_KEY_PROPERTY, "${OPENAI_API_KEY:not-set}");

        assertThat(apiKeyAfterPostProcessing(environment)).isEqualTo("not-set");
    }

    @Test
    void aRealKeyIsLeftUntouched() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty(OpenAiApiKeyEnvironmentPostProcessor.API_KEY_PROPERTY, "sk-test-123");

        assertThat(apiKeyAfterPostProcessing(environment)).isEqualTo("sk-test-123");
        assertThat(environment.getPropertySources()
                .contains(OpenAiApiKeyEnvironmentPostProcessor.PROPERTY_SOURCE_NAME)).isFalse();
    }

    @Test
    void runsAfterTheConfigurationFilesAreLoaded() {
        assertThat(postProcessor.getOrder())
                .isGreaterThan(ConfigDataEnvironmentPostProcessor.ORDER);
    }
}
