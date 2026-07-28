package com.oyindonesia.support.engine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AwaitTest {

    private static final Duration POLL = Duration.ofMillis(5);

    @Test
    @DisplayName("returns as soon as the probe passes")
    void succeedsImmediately() {
        AtomicInteger attempts = new AtomicInteger();

        assertDoesNotThrow(() -> Await.until(Duration.ofSeconds(1), POLL, attempts::incrementAndGet));

        assertEquals(1, attempts.get());
    }

    @Test
    @DisplayName("keeps retrying until the probe stops failing")
    void retriesUntilSuccess() {
        AtomicInteger attempts = new AtomicInteger();

        assertDoesNotThrow(() -> Await.until(Duration.ofSeconds(2), POLL, () -> {
            if (attempts.incrementAndGet() < 3) {
                throw new AssertionError("not yet");
            }
        }));

        assertEquals(3, attempts.get());
    }

    @Test
    @DisplayName("a zero budget means check exactly once")
    void zeroBudgetChecksOnce() {
        AtomicInteger attempts = new AtomicInteger();

        assertThrows(AssertionError.class, () -> Await.until(Duration.ZERO, POLL, () -> {
            attempts.incrementAndGet();
            throw new AssertionError("nope");
        }));

        assertEquals(1, attempts.get());
    }

    @Test
    @DisplayName("reports the last real failure, not a generic timeout")
    void rethrowsTheLastFailure() {
        AssertionError thrown = assertThrows(AssertionError.class,
                () -> Await.until(Duration.ofMillis(20), POLL, () -> {
                    throw new AssertionError("expected 2 but was 3");
                }));

        // The message a developer needs is the mismatch itself.
        assertEquals("expected 2 but was 3", thrown.getMessage());
    }

    @Test
    @DisplayName("a checked exception from the probe survives the retry loop")
    void rethrowsCheckedExceptions() {
        Exception thrown = assertThrows(Exception.class,
                () -> Await.until(Duration.ZERO, POLL, () -> {
                    throw new java.sql.SQLException("connection refused");
                }));

        assertEquals("connection refused", thrown.getMessage());
    }
}
