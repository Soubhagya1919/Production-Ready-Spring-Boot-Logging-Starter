package com.soubhagya.logging.filter;

import com.soubhagya.logging.config.LoggingProperties;
import com.soubhagya.logging.metrics.LoggingMetrics;
import com.soubhagya.logging.util.CorrelationIdGenerator;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.time.Instant;

/**
 * Primary filter for establishing request context and distributed tracing.
 *
 * Execution Logic:
 * 1. Runs FIRST (Ordered.HIGHEST_PRECEDENCE) before security, CORS, etc.
 * 2. Extracts or generates correlation ID for this request
 * 3. Populates MDC with request context for all logging in this thread
 * 4. Measures request duration and detects slow requests
 * 5. Cleans up MDC to prevent thread-local memory leaks
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter implements Filter {

    private static final Logger logger = LoggerFactory.getLogger(CorrelationIdFilter.class);

    // MDC keys - constants prevent typos and enable refactoring
    public static final String CORRELATION_ID_KEY = "correlationId";
    public static final String TRACE_ID_KEY = "traceId";
    public static final String SERVICE_NAME_KEY = "serviceName";
    public static final String ENVIRONMENT_KEY = "environment";
    public static final String REQUEST_START_TIME = "requestStartTime";
    public static final String REQUEST_URI = "requestUri";
    public static final String REQUEST_METHOD = "requestMethod";
    public static final String REMOTE_ADDR = "remoteAddr";

    private final LoggingProperties properties;
    private final CorrelationIdGenerator correlationIdGenerator;
    private final LoggingMetrics loggingMetrics;

    /**
     * Constructor injection - Spring provides these beans
     * LoggingMetrics is optional to prevent startup failures
     */
    public CorrelationIdFilter(LoggingProperties properties,
                               CorrelationIdGenerator correlationIdGenerator,
                               LoggingMetrics loggingMetrics) {
        this.properties = properties;
        this.correlationIdGenerator = correlationIdGenerator;
        this.loggingMetrics = loggingMetrics;
    }

    /**
     * Main filter logic - wraps the entire request processing
     */
    @Override
    public void doFilter(ServletRequest request, ServletResponse response,
                         FilterChain chain) throws IOException, ServletException {

        // Early exit if logging is disabled
        if (!properties.enabled() || !properties.enableCorrelationId()) {
            chain.doFilter(request, response);
            return;
        }

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String correlationId = null;
        long startTime = System.nanoTime();

        try {
            // Phase 1: Setup request context
            correlationId = setupRequestContext(httpRequest, httpResponse);

            logger.info("Request started: {} {} from {}",
                    httpRequest.getMethod(),
                    httpRequest.getRequestURI(),
                    getMaskedClientIp(httpRequest));

            // Phase 2: Execute the rest of the filter chain + controller
            chain.doFilter(request, response);

            // Phase 3: Log successful completion
            logRequestCompletion(httpRequest, httpResponse, startTime);

        } catch (Exception e) {
            // Phase 4: Handle and log any errors
            handleRequestException(httpRequest, e, startTime);
            throw e; // Re-throw to maintain error handling semantics
        } finally {
            // Phase 5: Always clean up MDC
            cleanupRequestContext(correlationId);
        }
    }

    /**
     * Sets up MDC context for this request thread
     * Logic: All subsequent logging in this thread will include these values
     *
     * @return correlation ID for this request
     */
    private String setupRequestContext(HttpServletRequest request, HttpServletResponse response) {
        // Extract or generate correlation ID
        String correlationId = extractOrGenerateCorrelationId(request);
        String traceId = extractTraceId(request, correlationId);

        // Populate MDC for logging context
        MDC.put(CORRELATION_ID_KEY, correlationId);
        MDC.put(TRACE_ID_KEY, traceId);
        MDC.put(SERVICE_NAME_KEY, properties.serviceName());
        MDC.put(ENVIRONMENT_KEY, properties.environment());
        MDC.put(REQUEST_START_TIME, String.valueOf(Instant.now().toEpochMilli()));
        MDC.put(REQUEST_URI, request.getRequestURI());
        MDC.put(REQUEST_METHOD, request.getMethod());
        MDC.put(REMOTE_ADDR, getMaskedClientIp(request));

        // Set response headers for downstream services
        response.setHeader(properties.correlationIdHeader(), correlationId);
        response.setHeader("X-Trace-ID", traceId);
        response.setHeader("X-Service-Name", properties.serviceName());

        return correlationId;
    }

    /**
     * Correlation ID extraction/generation logic
     * Logic: Reuse existing ID for request tracing, generate new one if missing
     */
    private String extractOrGenerateCorrelationId(HttpServletRequest request) {
        String correlationId = request.getHeader(properties.correlationIdHeader());

        if (!StringUtils.hasText(correlationId)) {
            correlationId = correlationIdGenerator.generate();
            if (loggingMetrics != null) {
                loggingMetrics.incrementCorrelationIdGenerated();
            }
            logger.debug("Generated new correlation ID: {}", correlationId);
        } else {
            if (loggingMetrics != null) {
                loggingMetrics.incrementCorrelationIdPropagated();
            }
            logger.debug("Using existing correlation ID: {}", correlationId);
        }

        return correlationId;
    }

    /**
     * Extract trace ID for distributed tracing integration (Zipkin, Jaeger)
     */
    private String extractTraceId(HttpServletRequest request, String correlationId) {
        String traceId = request.getHeader("X-Trace-ID");
        return StringUtils.hasText(traceId) ? traceId : correlationId;
    }

    /**
     * Logs successful request completion with performance metrics
     */
    private void logRequestCompletion(HttpServletRequest request,
                                      HttpServletResponse response,
                                      long startTime) {
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        // Update metrics
        if (loggingMetrics != null) {
            loggingMetrics.recordRequestDuration(durationMs);
            loggingMetrics.incrementRequestCount(response.getStatus());
        }

        logger.info("Request completed: {} {} - Duration: {}ms - Status: {}",
                request.getMethod(),
                request.getRequestURI(),
                durationMs,
                response.getStatus());

        // Alert on slow requests
        if (durationMs > properties.slowExecutionThresholdMs()) {
            if (loggingMetrics != null) {
                loggingMetrics.incrementSlowRequestCount();
            }
            logger.warn("Slow request detected: {} {} - Duration: {}ms",
                    request.getMethod(),
                    request.getRequestURI(),
                    durationMs);
        }
    }

    /**
     * Handles and logs request processing errors
     */
    private void handleRequestException(HttpServletRequest request, Exception e, long startTime) {
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        if (loggingMetrics != null) {
            loggingMetrics.incrementErrorCount();
        }

        logger.error("Request failed: {} {} - Duration: {}ms - Error: {}",
                request.getMethod(),
                request.getRequestURI(),
                durationMs,
                e.getMessage());
    }

    /**
     * Cleans up MDC to prevent memory leaks
     * Logic: Servlet containers reuse threads, so leftover MDC data would contaminate subsequent requests
     */
    private void cleanupRequestContext(String correlationId) {
        if (correlationId != null) {
            logger.debug("Cleaning up context for correlation ID: {}", correlationId);
        }
        MDC.clear(); // Critical: prevents thread-local memory leaks
    }

    /**
     * Client IP extraction with privacy protection
     * Logic: Checks proxy headers first, then falls back to direct connection
     */
    private String getMaskedClientIp(HttpServletRequest request) {
        String clientIp = getClientIpAddress(request);

        if (!properties.security().enableIpMasking()) {
            return clientIp;
        }

        return maskIpAddress(clientIp);
    }

    private String getClientIpAddress(HttpServletRequest request) {
        // Check proxy headers first
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(xForwardedFor)) {
            return xForwardedFor.split(",")[0].trim();
        }

        String xRealIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(xRealIp)) {
            return xRealIp;
        }

        return request.getRemoteAddr();
    }

    /**
     * IP masking for privacy compliance (GDPR, etc.)
     */
    private String maskIpAddress(String ip) {
        if (ip == null) return "unknown";

        return switch (properties.security().maskingStrategy()) {
            case "FULL" -> "***.***.***.**";
            case "HASH" -> "hash:" + Integer.toHexString(ip.hashCode());
            case "PARTIAL" -> {
                String[] parts = ip.split("\\.");
                if (parts.length == 4) {
                    yield parts[0] + "." + parts[1] + ".***.**";
                }
                yield ip;
            }
            default -> ip;
        };
    }
}
