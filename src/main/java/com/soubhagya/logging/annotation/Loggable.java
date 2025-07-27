package com.soubhagya.logging.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation for declarative method logging.
 *
 * Logic:
 * 1. Target METHOD ensures it can only be applied to methods
 * 2. Runtime retention allows AOP proxies to detect it
 * 3. Configuration options provide fine-grained control
 * 4. Default values work for most common use cases
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Loggable {

    /**
     * Whether to log method arguments
     * Logic: Disabled for performance-sensitive methods or sensitive data
     */
    boolean logArgs() default true;

    /**
     * Whether to log method return value
     * Logic: Disabled for large return objects or sensitive data
     */
    boolean logResult() default true;

    /**
     * Custom log level for this specific method
     * Logic: Allows different verbosity levels per method
     */
    LogLevel level() default LogLevel.INFO;

    /**
     * Custom message prefix for identifying this operation
     * Logic: Helps distinguish similar methods in logs
     */
    String value() default "";

    /**
     * Whether to log execution time
     * Logic: Always useful for performance analysis
     */
    boolean logExecutionTime() default true;

    /**
     * Whether this method is performance sensitive
     * Logic: Reduces logging overhead for high-frequency methods
     */
    boolean performanceSensitive() default false;

    /**
     * Available log levels matching SLF4J levels
     */
    enum LogLevel {
        TRACE, DEBUG, INFO, WARN, ERROR
    }
}
