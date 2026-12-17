package cn.timothy.blog.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class BoundedFixedWindowRateLimiterTests {

    @Test
    void enforcesThresholdAndResetsAtExactWindowBoundary() {
        MutableClock clock = new MutableClock(Instant.parse("2026-08-13T00:00:00Z"));
        BoundedFixedWindowRateLimiter limiter = new BoundedFixedWindowRateLimiter(clock, 10);

        assertThat(limiter.tryAcquire("presence", "ip", 2, Duration.ofMinutes(1))).isTrue();
        assertThat(limiter.tryAcquire("presence", "ip", 2, Duration.ofMinutes(1))).isTrue();
        assertThat(limiter.tryAcquire("presence", "ip", 2, Duration.ofMinutes(1))).isFalse();

        clock.advance(Duration.ofMinutes(1));
        assertThat(limiter.tryAcquire("presence", "ip", 2, Duration.ofMinutes(1))).isTrue();
    }

    @Test
    void clearOnlyRemovesRequestedKey() {
        MutableClock clock = new MutableClock(Instant.EPOCH);
        BoundedFixedWindowRateLimiter limiter = new BoundedFixedWindowRateLimiter(clock, 10);
        limiter.record("auth-account", "a", Duration.ofMinutes(15));
        limiter.record("auth-ip", "ip", Duration.ofMinutes(15));

        limiter.clear("auth-account", "a");

        assertThat(limiter.size()).isEqualTo(1);
        assertThat(limiter.canProceed("auth-account", "a", 5, Duration.ofMinutes(15))).isTrue();
    }

    @Test
    void capacityFailsClosedAndExpiredKeysAreReclaimed() {
        MutableClock clock = new MutableClock(Instant.EPOCH);
        BoundedFixedWindowRateLimiter limiter = new BoundedFixedWindowRateLimiter(clock, 1);
        assertThat(limiter.record("auth", "first", Duration.ofSeconds(10))).isTrue();
        assertThat(limiter.canProceed("auth", "second", 5, Duration.ofSeconds(10))).isFalse();
        assertThat(limiter.tryAcquire("auth", "second", 5, Duration.ofSeconds(10))).isFalse();

        clock.advance(Duration.ofSeconds(10));
        assertThat(limiter.record("auth", "second", Duration.ofSeconds(10))).isTrue();
        assertThat(limiter.size()).isEqualTo(1);
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
