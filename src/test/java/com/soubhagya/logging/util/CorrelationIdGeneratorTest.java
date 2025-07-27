package com.soubhagya.logging.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdGeneratorTest {

    private CorrelationIdGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new CorrelationIdGenerator();
    }

    @Test
    void shouldGenerateUniqueIds() {
        String id1 = generator.generate();
        String id2 = generator.generate();

        assertThat(id1).isNotEqualTo(id2);
        assertThat(id1).hasSize(32); // UUID without hyphens
        assertThat(id2).hasSize(32);
    }

    @Test
    void shouldGenerateShortIds() {
        String shortId = generator.generateShort(8);

        assertThat(shortId).hasSize(8);
        assertThat(shortId).matches("[a-zA-Z0-9]+");
    }

    @Test
    void shouldGenerateTimestampBasedIds() {
        String timestampId = generator.generateTimestampBased();

        assertThat(timestampId).matches("\\d{13}-[a-zA-Z0-9]{6}");
    }

    @Test
    void shouldValidateCorrelationIds() {
        // Valid UUIDs
        assertThat(generator.isValidCorrelationId("123e4567-e89b-12d3-a456-426614174000")).isTrue();
        assertThat(generator.isValidCorrelationId("123e4567e89b12d3a456426614174000")).isTrue();

        // Valid alphanumeric
        assertThat(generator.isValidCorrelationId("ABC123DEF456")).isTrue();

        // Valid timestamp-based
        assertThat(generator.isValidCorrelationId("1640995200000-ABC123")).isTrue();

        // Invalid cases
        assertThat(generator.isValidCorrelationId(null)).isFalse();
        assertThat(generator.isValidCorrelationId("")).isFalse();
        assertThat(generator.isValidCorrelationId("ABC")).isFalse(); // Too short
    }
}
