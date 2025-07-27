package com.soubhagya.logging.aspect;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.soubhagya.logging.annotation.Loggable;
import com.soubhagya.logging.config.LoggingProperties;
import com.soubhagya.logging.metrics.LoggingMetrics;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.util.StopWatch;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * AOP aspect for method-level logging.
 *
 * Logic:
 * 1. Around advice wraps method execution for entry/exit logging
 * 2. Pointcuts define which methods to intercept
 * 3. Serialization converts objects to structured JSON
 * 4. Exception handling preserves original semantics while logging
 * 5. Performance tracking identifies slow methods
 */
@Aspect
@Component
public class LoggingAspect {

    private static final Logger logger = LoggerFactory.getLogger(LoggingAspect.class);

    private final ObjectMapper objectMapper;
    private final LoggingProperties properties;
    private final LoggingMetrics loggingMetrics;

    /**
     * Constructor injection with null-safe metrics handling
     */
    public LoggingAspect(ObjectMapper objectMapper,
                         LoggingProperties properties,
                         LoggingMetrics loggingMetrics) {
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.loggingMetrics = loggingMetrics; // Can be null if Micrometer not present
    }

    /**
     * Pointcut 1: Methods annotated with @Loggable
     * Logic: Declarative logging - developers explicitly request logging
     */
    @Around("@annotation(loggable)")
    public Object logAnnotatedMethods(ProceedingJoinPoint joinPoint, Loggable loggable) throws Throwable {
        if (!properties.enabled() || !properties.enableMethodLogging()) {
            return joinPoint.proceed(); // Skip logging but execute method
        }

        return executeWithLogging(joinPoint, loggable);
    }

    /**
     * Pointcut 2: All service layer methods (pattern-based)
     * Logic: Automatic logging for service beans without requiring annotations
     * Pattern matches: com.soubhagya.**.service..**(..)
     */
    @Around("execution(* com.soubhagya..service..*(..))")
    public Object logServiceMethods(ProceedingJoinPoint joinPoint) throws Throwable {
        if (!properties.enabled() || !properties.enableMethodLogging()) {
            return joinPoint.proceed();
        }

        // Create default Loggable configuration for service methods
        Loggable defaultLoggable = new Loggable() {
            public Class<? extends java.lang.annotation.Annotation> annotationType() { return Loggable.class; }
            public boolean logArgs() { return false; } // Don't log args by default for auto-detection
            public boolean logResult() { return false; }
            public LogLevel level() { return LogLevel.DEBUG; }
            public String value() { return ""; }
            public boolean logExecutionTime() { return true; }
            public boolean performanceSensitive() { return false; }
        };

        return executeWithLogging(joinPoint, defaultLoggable);
    }

    /**
     * Core method execution logic with comprehensive logging
     */
    private Object executeWithLogging(ProceedingJoinPoint joinPoint, Loggable loggable) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        String className = joinPoint.getTarget().getClass().getSimpleName();
        String methodName = method.getName();
        String fullMethodName = className + "." + methodName;

        StopWatch stopWatch = new StopWatch();

        try {
            // Phase 1: Log method entry
            if (loggable.logArgs()) {
                logMethodEntry(fullMethodName, joinPoint.getArgs(), signature.getParameterNames());
            } else {
                logger.info("Entering method: {}", fullMethodName);
            }

            // Phase 2: Execute the actual method
            stopWatch.start();
            Object result = joinPoint.proceed(); // This calls the actual method
            stopWatch.stop();

            long executionTimeMs = stopWatch.getTotalTimeMillis();

            // Phase 3: Update MDC with method context
            MDC.put("methodName", fullMethodName);
            MDC.put("executionTime", String.valueOf(executionTimeMs));

            // Phase 4: Log method exit
            if (loggable.logResult() && result != null) {
                logMethodExit(fullMethodName, result, executionTimeMs);
            } else {
                logger.info("Exiting method: {} - Execution time: {}ms", fullMethodName, executionTimeMs);
            }

            // Phase 5: Check for slow execution
            if (executionTimeMs > properties.slowExecutionThresholdMs()) {
                logger.warn("Slow method execution detected: {} - Duration: {}ms", fullMethodName, executionTimeMs);
            }

            return result;

        } catch (Exception e) {
            // Phase 6: Handle exceptions
            stopWatch.stop();
            long executionTimeMs = stopWatch.getTotalTimeMillis();

            // Log the exception with context
            logger.error("Exception in method: {} - Execution time: {}ms - Error: {}",
                    fullMethodName, executionTimeMs, e.getMessage(), e);

            // Add error context to MDC for this log event
            MDC.put("errorClass", e.getClass().getSimpleName());
            MDC.put("errorMessage", e.getMessage());

            // Update error metrics
            if (loggingMetrics != null) {
                loggingMetrics.incrementErrorCount();
            }

            throw e; // Re-throw to maintain original exception handling

        } finally {
            // Phase 7: Clean up method-specific MDC entries
            MDC.remove("methodName");
            MDC.remove("executionTime");
            MDC.remove("errorClass");
            MDC.remove("errorMessage");
        }
    }

    /**
     * Logs method entry with parameter details
     * Logic: Creates structured JSON with method context and sanitized parameters
     */
    private void logMethodEntry(String methodName, Object[] args, String[] paramNames) {
        Map<String, Object> methodContext = new HashMap<>();
        methodContext.put("method", methodName);
        methodContext.put("phase", "ENTRY");

        // Add parameters if available
        if (args != null && args.length > 0 && paramNames != null) {
            Map<String, Object> parameters = new HashMap<>();

            for (int i = 0; i < Math.min(args.length, paramNames.length); i++) {
                Object arg = args[i];
                String paramName = paramNames[i];

                // Security: Redact sensitive parameters
                if (isSensitiveParameter(paramName)) {
                    parameters.put(paramName, "[REDACTED]");
                } else {
                    parameters.put(paramName, sanitizeObject(arg));
                }
            }
            methodContext.put("parameters", parameters);
        }

        // Serialize to JSON with error handling
        try {
            String contextJson = objectMapper.writeValueAsString(methodContext);
            logger.info("Method entry: {}", contextJson);
        } catch (JsonProcessingException e) {
            // Fallback to simple logging if JSON serialization fails
            logger.info("Entering method: {} (failed to serialize parameters)", methodName);
        }
    }

    /**
     * Logs method exit with return value and execution time
     */
    private void logMethodExit(String methodName, Object result, long executionTimeMs) {
        Map<String, Object> methodContext = new HashMap<>();
        methodContext.put("method", methodName);
        methodContext.put("phase", "EXIT");
        methodContext.put("executionTimeMs", executionTimeMs);
        methodContext.put("result", sanitizeObject(result));

        try {
            String contextJson = objectMapper.writeValueAsString(methodContext);
            logger.info("Method exit: {}", contextJson);
        } catch (JsonProcessingException e) {
            logger.info("Exiting method: {} - Execution time: {}ms (failed to serialize result)",
                    methodName, executionTimeMs);
        }
    }

    /**
     * Sanitizes objects for logging to prevent huge log entries
     * Logic: Limits size and removes sensitive information
     */
    private Object sanitizeObject(Object obj) {
        if (obj == null) {
            return null;
        }

        String objString = obj.toString();

        // Truncate if too long
        if (objString.length() > properties.maxPayloadLength()) {
            return objString.substring(0, properties.maxPayloadLength()) + "... [TRUNCATED]";
        }

        return obj;
    }

    /**
     * Checks if a parameter name indicates sensitive data
     * Logic: Case-insensitive matching against configured sensitive fields
     */
    private boolean isSensitiveParameter(String paramName) {
        if (paramName == null) {
            return false;
        }

        String lowerCaseParam = paramName.toLowerCase();
        return Arrays.stream(properties.sensitiveFields())
                .anyMatch(field -> lowerCaseParam.contains(field.toLowerCase()));
    }
}
