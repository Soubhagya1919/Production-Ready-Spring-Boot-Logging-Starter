package com.soubhagya.logging.util;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Utility for generating correlation IDs with multiple strategies.
 *
 * Logic:
 * 1. Default UUID strategy for guaranteed uniqueness
 * 2. Short alphanumeric for performance-sensitive scenarios
 * 3. Timestamp-based for temporal correlation
 * 4. Validation methods for incoming correlation IDs
 */
@Component
public class CorrelationIdGenerator {

    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final int DEFAULT_LENGTH = 12;

    /**
     * Primary method - generates UUID-based correlation ID
     * Logic: UUID provides 128-bit uniqueness, remove hyphens for cleaner logs
     */
    public String generate() {
        return generateUuid();
    }

    /**
     * UUID-based generation (most reliable)
     * Use case: When uniqueness is critical
     */
    public String generateUuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * Short alphanumeric generation (performance optimized)
     * Logic: ThreadLocalRandom is faster than Random in concurrent environments
     * Use case: High-throughput scenarios where readability matters
     */
    public String generateShort() {
        return generateShort(DEFAULT_LENGTH);
    }

    public String generateShort(int length) {
        StringBuilder sb = new StringBuilder(length);
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }

        return sb.toString();
    }

    /**
     * Timestamp-based generation (temporal ordering)
     * Logic: Timestamp prefix enables chronological sorting in logs
     * Use case: When you need to trace request timing patterns
     */
    public String generateTimestampBased() {
        long timestamp = Instant.now().toEpochMilli();
        String randomSuffix = generateShort(6);
        return timestamp + "-" + randomSuffix;
    }

    /**
     * Prefixed generation (service identification)
     * Use case: When you want to identify which service generated the ID
     */
    public String generateWithPrefix(String prefix) {
        return prefix + "-" + generateShort(8);
    }

    /**
     * Validation logic for incoming correlation IDs
     * Logic: Multiple regex patterns for different ID formats we support
     */
    public boolean isValidCorrelationId(String correlationId) {
        if (correlationId == null || correlationId.trim().isEmpty()) {
            return false;
        }

        String trimmed = correlationId.trim();

        // UUID format validation
        if (trimmed.matches("[a-fA-F0-9]{8}-?[a-fA-F0-9]{4}-?[a-fA-F0-9]{4}-?[a-fA-F0-9]{4}-?[a-fA-F0-9]{12}")) {
            return true;
        }

        // Alphanumeric format validation
        if (trimmed.matches("[a-zA-Z0-9]+") && trimmed.length() >= 6 && trimmed.length() <= 32) {
            return true;
        }

        // Timestamp-based format validation
        return trimmed.matches("\\d{13}-[a-zA-Z0-9]{6}");
    }
}
