package cn.timothy.blog.service;

import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/**
 * Serializes a rate-limit check and its write on a bounded set of JVM-local locks.
 * The current chat event topology is single-instance; a distributed deployment must
 * replace this guard with a shared gateway or datastore-backed limiter.
 */
@Component
public class RateLimitGuard {

    private static final int STRIPE_COUNT = 128;
    private final Object[] locks = IntStream.range(0, STRIPE_COUNT)
        .mapToObj(ignored -> new Object())
        .toArray();

    public <T> T execute(String scope, String key, Supplier<T> action) {
        Objects.requireNonNull(action, "action");
        int index = Math.floorMod(Objects.hash(scope, key), locks.length);
        synchronized (locks[index]) {
            return action.get();
        }
    }
}
