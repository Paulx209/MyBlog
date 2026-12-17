package cn.timothy.blog.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;

/**
 * JVM-local fixed-window limiter with bounded memory. A multi-instance deployment
 * must replace this with a shared limiter.
 */
public final class BoundedFixedWindowRateLimiter {

    private static final int CLEANUP_INTERVAL = 256;

    private final Clock clock;
    private final int maxKeys;
    private final Map<String, Window> windows = new HashMap<>();
    private long operations;

    public BoundedFixedWindowRateLimiter(Clock clock, int maxKeys) {
        this.clock = Objects.requireNonNull(clock, "clock");
        if (maxKeys < 1) {
            throw new IllegalArgumentException("maxKeys must be positive");
        }
        this.maxKeys = maxKeys;
    }

    /** Returns false without allocating when the key is blocked or capacity is exhausted. */
    public synchronized boolean canProceed(String scope, String key, int limit, Duration duration) {
        validate(limit, duration);
        Instant now = clock.instant();
        maintain(now);
        String namespacedKey = namespaced(scope, key);
        Window current = activeWindow(namespacedKey, now);
        if (current != null) {
            return current.count < limit;
        }
        cleanupExpired(now);
        return windows.size() < maxKeys;
    }

    /** Acquires one request permit. Capacity exhaustion fails closed. */
    public synchronized boolean tryAcquire(String scope, String key, int limit, Duration duration) {
        validate(limit, duration);
        Instant now = clock.instant();
        maintain(now);
        String namespacedKey = namespaced(scope, key);
        Window current = activeWindow(namespacedKey, now);
        if (current == null) {
            cleanupExpired(now);
            if (windows.size() >= maxKeys) {
                return false;
            }
            windows.put(namespacedKey, new Window(now, now.plus(duration), 1));
            return true;
        }
        if (current.count >= limit) {
            return false;
        }
        current.count++;
        return true;
    }

    /** Records a failure; false means no state could be allocated and callers must fail closed. */
    public synchronized boolean record(String scope, String key, Duration duration) {
        validate(1, duration);
        Instant now = clock.instant();
        maintain(now);
        String namespacedKey = namespaced(scope, key);
        Window current = activeWindow(namespacedKey, now);
        if (current == null) {
            cleanupExpired(now);
            if (windows.size() >= maxKeys) {
                return false;
            }
            windows.put(namespacedKey, new Window(now, now.plus(duration), 1));
        } else {
            current.count++;
        }
        return true;
    }

    public synchronized void clear(String scope, String key) {
        operations++;
        windows.remove(namespaced(scope, key));
        if (operations % CLEANUP_INTERVAL == 0) {
            cleanupExpired(clock.instant());
        }
    }

    synchronized int size() {
        return windows.size();
    }

    private Window activeWindow(String key, Instant now) {
        Window current = windows.get(key);
        if (current != null && !now.isBefore(current.endExclusive)) {
            windows.remove(key);
            return null;
        }
        return current;
    }

    private void maintain(Instant now) {
        operations++;
        if (operations % CLEANUP_INTERVAL == 0) {
            cleanupExpired(now);
        }
    }

    private void cleanupExpired(Instant now) {
        Iterator<Window> iterator = windows.values().iterator();
        while (iterator.hasNext()) {
            if (!now.isBefore(iterator.next().endExclusive)) {
                iterator.remove();
            }
        }
    }

    private String namespaced(String scope, String key) {
        return Objects.requireNonNull(scope, "scope") + '\u0000' + Objects.requireNonNull(key, "key");
    }

    private void validate(int limit, Duration duration) {
        if (limit < 1 || duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException("limit and duration must be positive");
        }
    }

    private static final class Window {
        private final Instant startInclusive;
        private final Instant endExclusive;
        private int count;

        private Window(Instant startInclusive, Instant endExclusive, int count) {
            this.startInclusive = startInclusive;
            this.endExclusive = endExclusive;
            this.count = count;
        }
    }
}
