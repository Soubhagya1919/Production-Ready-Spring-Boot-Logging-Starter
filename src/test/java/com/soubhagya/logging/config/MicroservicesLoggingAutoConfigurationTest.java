package com.soubhagya.logging.config;

import com.soubhagya.logging.filter.CorrelationIdFilter;
import com.soubhagya.logging.util.CorrelationIdGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class MicroservicesLoggingAutoConfigurationTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(MicroservicesLoggingAutoConfiguration.class));

    @Test
    void shouldAutoConfigureWhenLoggingEnabled() {
        contextRunner
                .withPropertyValues("microservices.logging.enabled=true")
                .run(context -> {
                    assertThat(context).hasSingleBean(LoggingProperties.class);
                    assertThat(context).hasSingleBean(CorrelationIdGenerator.class);
                    assertThat(context).hasBean("correlationIdFilter");
                    assertThat(context).hasBean("requestResponseLoggingFilter");
                    assertThat(context).hasBean("loggingObjectMapper");
                });
    }

    @Test
    void shouldNotAutoConfigureWhenLoggingDisabled() {
        contextRunner
                .withPropertyValues("microservices.logging.enabled=false")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(CorrelationIdFilter.class);
                });
    }

    @Test
    void shouldConfigureWithCustomProperties() {
        contextRunner
                .withPropertyValues(
                        "microservices.logging.enabled=true",
                        "microservices.logging.service-name=test-service",
                        "microservices.logging.correlation-id-header=X-Custom-ID"
                )
                .run(context -> {
                    LoggingProperties properties = context.getBean(LoggingProperties.class);
                    assertThat(properties.serviceName()).isEqualTo("test-service");
                    assertThat(properties.correlationIdHeader()).isEqualTo("X-Custom-ID");
                });
    }
}
