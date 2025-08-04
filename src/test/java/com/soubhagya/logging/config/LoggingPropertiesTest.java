package com.soubhagya.logging.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.context.properties.source.ConfigurationPropertySource;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoggingPropertiesTest {

    @Test
    void shouldCreatePropertiesWithDefaults() {
        LoggingProperties properties = new LoggingProperties();

        assertThat(properties.enabled()).isTrue();
        assertThat(properties.serviceName()).isEqualTo("unknown-service");
        assertThat(properties.correlationIdHeader()).isEqualTo("X-Correlation-ID");
        assertThat(properties.maxPayloadLength()).isEqualTo(1000);
        assertThat(properties.sensitiveFields()).contains("password", "authorization");
    }

    @Test
    void shouldBindFromConfiguration() {
        Map<String, Object> config = Map.of(
                "microservices.logging.enabled", "true",
                "microservices.logging.serviceName", "test-service",        // ✅ Changed from service-name
                "microservices.logging.maxPayloadLength", "2000"            // ✅ Changed from max-payload-length
        );

        ConfigurationPropertySource source = new MapConfigurationPropertySource(config);
        Binder binder = new Binder(source);

        LoggingProperties properties = binder.bind("microservices.logging", LoggingProperties.class)
                .orElse(new LoggingProperties());

        assertThat(properties.enabled()).isTrue();
        assertThat(properties.serviceName()).isEqualTo("test-service");
        assertThat(properties.maxPayloadLength()).isEqualTo(2000);
    }

    @Test
    void shouldValidateMaxPayloadLength() {
        Map<String, Object> config = Map.of(
                "microservices.logging.max-payload-length", "99" // Below minimum
        );

        ConfigurationPropertySource source = new MapConfigurationPropertySource(config);
        Binder binder = new Binder(source);

        assertThatThrownBy(() ->
                binder.bind("microservices.logging", LoggingProperties.class)
                        .orElse(new LoggingProperties())
        ).isInstanceOf(BindValidationException.class);
    }
}
