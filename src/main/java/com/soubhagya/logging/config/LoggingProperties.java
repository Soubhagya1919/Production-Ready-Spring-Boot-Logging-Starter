package com.soubhagya.logging.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for microservices logging starter.
 *
 * Logic:
 * 1. Uses record for immutability and automatic getters
 * 2. Validation annotations ensure configuration correctness
 * 3. Nested records organize related settings
 * 4. Default values ensure starter works out-of-box
 */
@ConfigurationProperties(prefix = "microservices.logging")
@Validated
public record LoggingProperties(

        // Core Settings
        @DefaultValue("true")
        boolean enabled,

        @NotBlank
        @DefaultValue("${spring.application.name:unknown-service}")
        String serviceName,

        @NotBlank
        @DefaultValue("${spring.profiles.active:default}")
        String environment,

        // HTTP Logging Settings
        @DefaultValue("true")
        boolean includeRequestResponse,

        @DefaultValue("true")
        boolean includeHeaders,

        @DefaultValue("false")
        boolean includeSensitiveHeaders,

        @DefaultValue("true")
        boolean includePayload,

        @Min(100) @Max(50000)
        @DefaultValue("1000")
        int maxPayloadLength,

        // Correlation ID Settings
        @DefaultValue("true")
        boolean enableCorrelationId,

        @Pattern(regexp = "^[A-Za-z0-9-_]+$")
        @DefaultValue("X-Correlation-ID")
        String correlationIdHeader,

        // Method Logging Settings
        @DefaultValue("true")
        boolean enableMethodLogging,

        @Min(100)
        @DefaultValue("5000")
        long slowExecutionThresholdMs,

        // Security Settings
        @NotEmpty
        @DefaultValue("password,authorization,x-api-key,token,secret")
        String[] sensitiveFields,

        // Nested Configuration Records
        @Valid
        Performance performance,

        @Valid
        Security security,

        @Valid
        Metrics metrics
) {

    /**
     * Performance monitoring configuration
     */
    public record Performance(
            @DefaultValue("true")
            boolean enabled,

            @Min(50)
            @DefaultValue("1000")
            long slowQueryThresholdMs,

            @DefaultValue("true")
            boolean trackMemoryUsage
    ) {}

    /**
     * Security configuration for data protection
     */
    public record Security(
            @DefaultValue("true")
            boolean enableDataMasking,

            @DefaultValue("true")
            boolean enableIpMasking,

            @Pattern(regexp = "^(FULL|PARTIAL|HASH)$")
            @DefaultValue("PARTIAL")
            String maskingStrategy
    ) {}

    /**
     * Metrics integration configuration
     */
    public record Metrics(
            @DefaultValue("true")
            boolean enabled,

            @NotEmpty
            @DefaultValue("logging")
            String meterPrefix
    ) {}

    /**
     * Default constructor for Spring Boot auto-configuration
     */
    public LoggingProperties() {
        this(true, "unknown-service", "default", true, true, false, true, 1000,
                true, "X-Correlation-ID", true, 5000,
                new String[]{"password", "authorization", "x-api-key", "token", "secret"},
                new Performance(true, 1000, true),
                new Security(true, true, "PARTIAL"),
                new Metrics(true, "logging"));
    }
}
