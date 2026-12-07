package org.sid.discoveryservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;
import org.springframework.core.io.ClassPathResource;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Offline checks of the discovery service setup (no server is started).
 */
class DiscoveryServiceConfigurationTest {

    private static Properties applicationYml() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        return yaml.getObject();
    }

    @Test
    void applicationIsAnEurekaServer() {
        assertThat(DiscoveryServiceApplication.class.isAnnotationPresent(EnableEurekaServer.class)).isTrue();
    }

    @Test
    void listensOnPort8761() {
        assertThat(applicationYml().getProperty("server.port")).isEqualTo("8761");
    }

    @Test
    void doesNotRegisterItself() {
        Properties props = applicationYml();
        assertThat(props.getProperty("eureka.client.register-with-eureka")).isEqualTo("false");
        assertThat(props.getProperty("eureka.client.fetch-registry")).isEqualTo("false");
    }

    @Test
    void evictsExpiredLeasesForLocalDevelopment() {
        Properties props = applicationYml();
        assertThat(props.getProperty("eureka.server.enable-self-preservation")).isEqualTo("false");
        assertThat(props.getProperty("eureka.server.eviction-interval-timer-in-ms")).isEqualTo("10000");
        // Must match eureka.instance.lease-renewal-interval-in-seconds of the clients (config-repo/application.yml)
        assertThat(props.getProperty("eureka.server.expected-client-renewal-interval-seconds")).isEqualTo("10");
    }
}
