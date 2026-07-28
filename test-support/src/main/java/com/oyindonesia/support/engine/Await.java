package com.oyindonesia.support.engine;

import java.time.Duration;

/**
 * Retries a probe until it stops throwing or the budget runs out.
 *
 * <p>Integration assertions observe side effects that arrive on their own schedule —
 * a consumer writing a row, a cache being populated. Checking once, immediately,
 * tests how fast the machine happened to be rather than whether the system works.
 * Every assertion in the engine goes through here so that behaviour is uniform
 * instead of being a per-assertion afterthought.</p>
 *
 * <p>A zero budget means "check exactly once", which keeps assertions on already
 * captured state (an HTTP response, say) from paying for pointless retries.</p>
 */
public final class Await {

    /** A check that either returns normally or signals failure by throwing. */
    @FunctionalInterface
    public interface Probe {
        void run() throws Exception;
    }

    private Await() {
    }

    /**
     * Runs {@code probe} until it succeeds or {@code timeout} elapses, waiting
     * {@code pollInterval} between attempts.
     *
     * <p>On exhaustion the <em>last</em> failure is rethrown rather than a generic
     * timeout error, so the reported message is the real mismatch — "expected 2 but
     * was 3" — not "condition was not fulfilled within 5 seconds".</p>
     */
    public static void until(Duration timeout, Duration pollInterval, Probe probe) throws Exception {
        long deadlineNanos = System.nanoTime() + Math.max(0L, timeout.toNanos());
        long sleepMillis = Math.max(1L, pollInterval.toMillis());

        Throwable lastFailure;
        while (true) {
            try {
                probe.run();
                return;
            } catch (Exception | AssertionError failure) {
                lastFailure = failure;
            }

            if (System.nanoTime() >= deadlineNanos) {
                break;
            }
            try {
                Thread.sleep(sleepMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while awaiting an assertion", e);
            }
        }

        if (lastFailure instanceof AssertionError assertionError) {
            throw assertionError;
        }
        if (lastFailure instanceof RuntimeException runtimeException) {
            throw runtimeException;
        }
        throw (Exception) lastFailure;
    }
}
