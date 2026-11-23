package com.familytree.auth;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AttemptLimiterTest {

    @Test
    void allowsUnknownKey() {
        assertDoesNotThrow(() -> new AttemptLimiter().check("a"));
    }

    @Test
    void blocksAfterTenFailures() {
        AttemptLimiter limiter = new AttemptLimiter();
        for (int i = 0; i < 9; i++) {
            limiter.failure("a");
        }
        assertDoesNotThrow(() -> limiter.check("a"));
        limiter.failure("a");
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> limiter.check("a"));
        assertEquals(429, e.getStatusCode().value());
    }

    @Test
    void successResetsTheKey() {
        AttemptLimiter limiter = new AttemptLimiter();
        for (int i = 0; i < 10; i++) {
            limiter.failure("a");
        }
        limiter.success("a");
        assertDoesNotThrow(() -> limiter.check("a"));
    }

    @Test
    void keysAreIndependent() {
        AttemptLimiter limiter = new AttemptLimiter();
        for (int i = 0; i < 10; i++) {
            limiter.failure("a");
        }
        assertDoesNotThrow(() -> limiter.check("b"));
    }
}
