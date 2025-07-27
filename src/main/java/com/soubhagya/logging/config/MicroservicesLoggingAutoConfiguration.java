package com.soubhagya.logging.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.soubhagya.logging.aspect.LoggingAspect;
import com.soubhagya.logging.filter.CorrelationIdFilter;
import com.soubhagya.logging.filter.RequestResponseLoggingFilter;
import com.soubhagya.logging.metrics.LoggingMetrics;
import com.soubhagya.logging.util.CorrelationIdGenerator;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.DispatcherServlet;

/**
 * Auto-configuration class for the logging starter.
 *
 * Logic:
 * 1. Conditional activation based on web application context
 * 2. Bean registration with proper ordering and dependencies
 * 3. Graceful handling of optional dependencies (Micrometer)
 * 4. Filter registration with servlet container
 */
@AutoConfiguration
@ConditionalOnClass(DispatcherServlet.class) // Only activate in web applications
@ConditionalOnWebApplication
@ConditionalOnProperty(prefix = "microservices.logging", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(LoggingProperties.class)
public class MicroservicesLoggingAutoConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(MicroservicesLoggingAutoConfiguration.class);

    /**
     * Core utility bean for generating correlation IDs
     */
    @Bean
    @ConditionalOnMissingBean
    public CorrelationIdGenerator correlationIdGenerator() {
        logger.info("🚀 Initializing CorrelationIdGenerator");
        return new CorrelationIdGenerator();
    }

    /**
     * ObjectMapper for JSON serialization in logging
     * Logic: Configured with all available modules for proper serialization
     */
    @Bean
    @ConditionalOnMissingBean
    public ObjectMapper loggingObjectMapper() {
        logger.info("🚀 Initializing ObjectMapper for logging");
        ObjectMapper mapper = new ObjectMapper();
        mapper.findAndRegisterModules(); // Registers JSR310 time module, etc.
        return mapper;
    }

    /**
     * Metrics bean - only created when Micrometer is available
     * Logic: ConditionalOnClass ensures graceful degradation
     */
    @Bean
    @ConditionalOnClass(MeterRegistry.class)
    @ConditionalOnMissingBean
    public LoggingMetrics loggingMetrics(MeterRegistry meterRegistry) {
        logger.info("📊 Initializing LoggingMetrics");
        return new LoggingMetrics(meterRegistry);
    }

    /**
     * Correlation ID filter registration
     * Logic: FilterRegistrationBean gives us control over filter ordering
     */
    @Bean
    @ConditionalOnProperty(prefix = "microservices.logging", name = "enable-correlation-id", havingValue = "true", matchIfMissing = true)
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter(
            LoggingProperties properties,
            CorrelationIdGenerator correlationIdGenerator,
            LoggingMetrics loggingMetrics) { // Can be null

        logger.info("🔗 Registering CorrelationIdFilter");
        FilterRegistrationBean<CorrelationIdFilter> registrationBean = new FilterRegistrationBean<>();

        // Create filter with null-safe metrics
        CorrelationIdFilter filter = new CorrelationIdFilter(
                properties,
                correlationIdGenerator,
                loggingMetrics != null ? loggingMetrics : new NoOpLoggingMetrics()
        );

        registrationBean.setFilter(filter);
        registrationBean.setOrder(Ordered.HIGHEST_PRECEDENCE); // Run first
        registrationBean.addUrlPatterns("/*"); // Apply to all URLs

        return registrationBean;
    }

    /**
     * Request/Response logging filter registration
     */
    @Bean
    @ConditionalOnProperty(prefix = "microservices.logging", name = "include-request-response", havingValue = "true", matchIfMissing = true)
    public FilterRegistrationBean<RequestResponseLoggingFilter> requestResponseLoggingFilter(
            LoggingProperties properties,
            ObjectMapper objectMapper) {

        logger.info("📝 Registering RequestResponseLoggingFilter");
        FilterRegistrationBean<RequestResponseLoggingFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(new RequestResponseLoggingFilter(properties, objectMapper));
        registrationBean.setOrder(Ordered.HIGHEST_PRECEDENCE + 1); // After correlation filter
        registrationBean.addUrlPatterns("/*");

        return registrationBean;
    }

    /**
     * AOP configuration - only when AspectJ is available
     */
    @Configuration
    @ConditionalOnClass(name = "org.aspectj.lang.ProceedingJoinPoint")
    @ConditionalOnProperty(prefix = "microservices.logging", name = "enable-method-logging", havingValue = "true", matchIfMissing = true)
    static class AspectConfiguration {

        @Bean
        @ConditionalOnMissingBean
        public LoggingAspect loggingAspect(ObjectMapper objectMapper,
                                           LoggingProperties properties,
                                           LoggingMetrics loggingMetrics) {
            logger.info("🎯 Initializing LoggingAspect");
            return new LoggingAspect(objectMapper, properties, loggingMetrics);
        }
    }

    /**
     * No-op metrics implementation when Micrometer is not available
     * Logic: Prevents NullPointerExceptions while maintaining functionality
     */
    private static class NoOpLoggingMetrics extends LoggingMetrics {
        public NoOpLoggingMetrics() {
            super(null); // This will cause issues, so we override all methods
        }

        @Override
        public void incrementCorrelationIdGenerated() {}
        @Override
        public void incrementCorrelationIdPropagated() {}
        @Override
        public void incrementRequestCount(int status) {}
        @Override
        public void incrementErrorCount() {}
        @Override
        public void incrementSlowRequestCount() {}
        @Override
        public void recordRequestDuration(long durationMs) {}
    }
}
