package com.soubhagya.logging.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.soubhagya.logging.config.LoggingProperties;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.util.*;

/**
 * Filter for comprehensive HTTP request/response logging.
 *
 * Logic:
 * 1. Runs after CorrelationIdFilter (Order = 2)
 * 2. Uses ContentCaching wrappers to capture request/response bodies
 * 3. Selectively logs based on endpoint patterns
 * 4. Sanitizes sensitive data before logging
 * 5. Outputs structured JSON for log aggregation tools
 */
@Component
@Order(2) // After CorrelationIdFilter
public class RequestResponseLoggingFilter implements Filter {

    private static final Logger logger = LoggerFactory.getLogger(RequestResponseLoggingFilter.class);

    private final LoggingProperties properties;
    private final ObjectMapper objectMapper;

    public RequestResponseLoggingFilter(LoggingProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    /**
     * Main filter logic with caching wrappers for body capture
     */
    @Override
    public void doFilter(ServletRequest request, ServletResponse response,
                         FilterChain chain) throws IOException, ServletException {

        // Early exit conditions
        if (!properties.enabled() || !properties.includeRequestResponse()) {
            chain.doFilter(request, response);
            return;
        }

        if (!(request instanceof HttpServletRequest) || !(response instanceof HttpServletResponse)) {
            chain.doFilter(request, response);
            return;
        }

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        // Skip logging for certain endpoints
        if (shouldSkipLogging(httpRequest)) {
            chain.doFilter(request, response);
            return;
        }

        // Wrap request/response to enable body caching
        ContentCachingRequestWrapper wrappedRequest = new ContentCachingRequestWrapper(httpRequest);
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(httpResponse);

        try {
            // Phase 1: Log the incoming request
            logRequest(wrappedRequest);

            // Phase 2: Process the request through the chain
            chain.doFilter(wrappedRequest, wrappedResponse);

            // Phase 3: Log the outgoing response
            logResponse(wrappedRequest, wrappedResponse);

        } finally {
            // Phase 4: Copy cached response body back to original response
            // This is critical - without this, the client gets an empty response
            wrappedResponse.copyBodyToResponse();
        }
    }

    /**
     * Logs incoming HTTP request with full context
     * Logic: Builds structured map and serializes to JSON
     */
    private void logRequest(ContentCachingRequestWrapper request) {
        Map<String, Object> requestLog = new HashMap<>();
        requestLog.put("type", "HTTP_REQUEST");
        requestLog.put("method", request.getMethod());
        requestLog.put("uri", request.getRequestURI());
        requestLog.put("queryString", request.getQueryString());
        requestLog.put("remoteAddr", request.getRemoteAddr());

        // Add headers if configured
        if (properties.includeHeaders()) {
            Map<String, String> headers = new HashMap<>();
            Collections.list(request.getHeaderNames()).forEach(headerName -> {
                String headerValue = request.getHeader(headerName);
                if (isSensitiveHeader(headerName)) {
                    headers.put(headerName, properties.includeSensitiveHeaders() ? headerValue : "[REDACTED]");
                } else {
                    headers.put(headerName, headerValue);
                }
            });
            requestLog.put("headers", headers);
        }

        // Add request parameters
        if (!request.getParameterMap().isEmpty()) {
            Map<String, Object> parameters = new HashMap<>();
            request.getParameterMap().forEach((key, values) -> {
                if (isSensitiveParameter(key)) {
                    parameters.put(key, "[REDACTED]");
                } else {
                    parameters.put(key, values.length == 1 ? values[0] : Arrays.asList(values));
                }
            });
            requestLog.put("parameters", parameters);
        }

        // Add request body if configured and present
        if (properties.includePayload() && hasBody(request)) {
            String requestBody = getRequestBody(request);
            if (requestBody != null && !requestBody.isEmpty()) {
                requestLog.put("body", truncateIfNeeded(sanitizePayload(requestBody)));
            }
        }

        // Serialize and log
        try {
            String logMessage = objectMapper.writeValueAsString(requestLog);
            logger.info("HTTP Request: {}", logMessage);
        } catch (Exception e) {
            logger.warn("Failed to log request: {}", e.getMessage());
        }
    }

    /**
     * Logs outgoing HTTP response with context
     */
    private void logResponse(ContentCachingRequestWrapper request, ContentCachingResponseWrapper response) {
        Map<String, Object> responseLog = new HashMap<>();
        responseLog.put("type", "HTTP_RESPONSE");
        responseLog.put("method", request.getMethod());
        responseLog.put("uri", request.getRequestURI());
        responseLog.put("status", response.getStatus());
        responseLog.put("contentType", response.getContentType());

        // Add response headers if configured
        if (properties.includeHeaders()) {
            Map<String, String> headers = new HashMap<>();
            response.getHeaderNames().forEach(headerName -> {
                String headerValue = response.getHeader(headerName);
                if (isSensitiveHeader(headerName)) {
                    headers.put(headerName, properties.includeSensitiveHeaders() ? headerValue : "[REDACTED]");
                } else {
                    headers.put(headerName, headerValue);
                }
            });
            responseLog.put("headers", headers);
        }

        // Add response body if configured and present
        if (properties.includePayload() && hasResponseBody(response)) {
            String responseBody = getResponseBody(response);
            if (responseBody != null && !responseBody.isEmpty()) {
                responseLog.put("body", truncateIfNeeded(sanitizePayload(responseBody)));
            }
        }

        // Serialize and log
        try {
            String logMessage = objectMapper.writeValueAsString(responseLog);
            logger.info("HTTP Response: {}", logMessage);
        } catch (Exception e) {
            logger.warn("Failed to log response: {}", e.getMessage());
        }
    }

    /**
     * Determines whether to skip logging for certain endpoints
     * Logic: Reduces log noise by filtering out infrastructure endpoints
     */
    private boolean shouldSkipLogging(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.startsWith("/actuator") ||
                uri.startsWith("/health") ||
                uri.startsWith("/metrics") ||
                uri.contains("/swagger") ||
                uri.contains("/api-docs") ||
                uri.endsWith(".css") ||
                uri.endsWith(".js") ||
                uri.endsWith(".ico") ||
                uri.endsWith(".png") ||
                uri.endsWith(".jpg") ||
                uri.endsWith(".gif");
    }

    /**
     * Checks if request has a body based on content length and method
     */
    private boolean hasBody(ContentCachingRequestWrapper request) {
        return request.getContentLength() > 0 ||
                "POST".equalsIgnoreCase(request.getMethod()) ||
                "PUT".equalsIgnoreCase(request.getMethod()) ||
                "PATCH".equalsIgnoreCase(request.getMethod());
    }

    private boolean hasResponseBody(ContentCachingResponseWrapper response) {
        return response.getContentSize() > 0;
    }

    /**
     * Extracts request body from cached wrapper
     * Logic: Handles character encoding properly
     */
    private String getRequestBody(ContentCachingRequestWrapper request) {
        byte[] content = request.getContentAsByteArray();
        if (content.length > 0) {
            try {
                return new String(content, request.getCharacterEncoding());
            } catch (UnsupportedEncodingException e) {
                return new String(content); // Use platform default encoding
            }
        }
        return null;
    }

    private String getResponseBody(ContentCachingResponseWrapper response) {
        byte[] content = response.getContentAsByteArray();
        if (content.length > 0) {
            try {
                return new String(content, response.getCharacterEncoding());
            } catch (UnsupportedEncodingException e) {
                return new String(content);
            }
        }
        return null;
    }

    /**
     * Truncates content if it exceeds maximum payload length
     */
    private String truncateIfNeeded(String content) {
        if (content != null && content.length() > properties.maxPayloadLength()) {
            return content.substring(0, properties.maxPayloadLength()) + "... [TRUNCATED]";
        }
        return content;
    }

    /**
     * Sanitizes payload by redacting sensitive fields
     * Logic: Uses regex to find and replace sensitive JSON fields
     */
    private String sanitizePayload(String payload) {
        if (payload == null) {
            return null;
        }

        String sanitized = payload;
        for (String sensitiveField : properties.sensitiveFields()) {
            // Regex pattern to match JSON field: "fieldName":"value"
            String pattern = "\"" + sensitiveField + "\"\\s*:\\s*\"[^\"]*\"";
            sanitized = sanitized.replaceAll("(?i)" + pattern, "\"" + sensitiveField + "\":\"[REDACTED]\"");
        }

        return sanitized;
    }

    /**
     * Checks if header name is in sensitive fields list
     */
    private boolean isSensitiveHeader(String headerName) {
        if (headerName == null) {
            return false;
        }

        String lowerCaseHeader = headerName.toLowerCase();
        return Arrays.stream(properties.sensitiveFields())
                .anyMatch(field -> lowerCaseHeader.contains(field.toLowerCase()));
    }

    private boolean isSensitiveParameter(String paramName) {
        if (paramName == null) {
            return false;
        }

        String lowerCaseParam = paramName.toLowerCase();
        return Arrays.stream(properties.sensitiveFields())
                .anyMatch(field -> lowerCaseParam.contains(field.toLowerCase()));
    }
}
