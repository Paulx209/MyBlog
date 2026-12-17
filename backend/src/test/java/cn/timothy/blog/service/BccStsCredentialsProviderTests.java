package cn.timothy.blog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baidubce.auth.BceSessionCredentials;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BccStsCredentialsProviderTests {

    private static final Instant NOW = Instant.parse("2026-12-10T12:00:00Z");
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void cachesOneCompleteSnapshotAndRefreshesBeforeExpiry() {
        MutableClock clock = new MutableClock(NOW);
        AtomicInteger reads = new AtomicInteger();
        BccStsCredentialsProvider provider = new BccStsCredentialsProvider(
            () -> credential("test-" + reads.incrementAndGet(), clock.instant().plusSeconds(300)), clock
        );
        BceSessionCredentials first = provider.getCredentials();
        clock.now = NOW.plusSeconds(239);
        assertThat(provider.getCredentials()).isSameAs(first);
        clock.now = NOW.plusSeconds(241);
        BceSessionCredentials next = provider.getCredentials();
        assertThat(reads.get()).isEqualTo(2);
        assertThat(next.getAccessKeyId()).isEqualTo("test-2-ak");
        assertThat(next.getSecretKey()).isEqualTo("test-2-sk");
        assertThat(next.getSessionToken()).isEqualTo("test-2-token");
        assertThat(first.getSessionToken()).isEqualTo("test-1-token");
    }

    @Test
    void refreshIsSerializedForConcurrentUploads() throws Exception {
        AtomicInteger reads = new AtomicInteger();
        BccStsCredentialsProvider provider = new BccStsCredentialsProvider(() -> {
            reads.incrementAndGet();
            return credential("test", NOW.plusSeconds(3600));
        }, Clock.fixed(NOW, ZoneOffset.UTC));
        var executor = Executors.newFixedThreadPool(4);
        try {
            Callable<BceSessionCredentials> task = provider::getCredentials;
            var results = executor.invokeAll(List.of(task, task, task, task));
            for (var result : results) {
                assertThat(result.get()).isSameAs(results.get(0).get());
            }
            assertThat(reads.get()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rejectsExpiredIncompleteAndUnavailableCredentialsWithoutLeakingTheirValues() {
        for (ObjectNode invalid : List.of(
            credential("test", NOW.minusSeconds(1)),
            credential("test", NOW.plusSeconds(10)),
            credential("test", NOW.plusSeconds(3600)).put("sessionToken", ""),
            mapper.createObjectNode()
        )) {
            BccStsCredentialsProvider provider = new BccStsCredentialsProvider(() -> invalid,
                Clock.fixed(NOW, ZoneOffset.UTC));
            assertThatThrownBy(provider::getCredentials).isInstanceOf(BlogException.class)
                .hasNoCause().hasMessageNotContaining("test-sk");
        }
        BccStsCredentialsProvider unavailable = new BccStsCredentialsProvider(() -> {
            throw new IllegalStateException("SECRET_RESPONSE_BODY");
        }, Clock.fixed(NOW, ZoneOffset.UTC));
        assertThatThrownBy(unavailable::getCredentials).hasNoCause()
            .hasMessageNotContaining("SECRET_RESPONSE_BODY");
    }

    @Test
    void doesNotReuseAnExpiredSnapshotWhenRefreshFails() {
        MutableClock clock = new MutableClock(NOW);
        AtomicInteger reads = new AtomicInteger();
        BccStsCredentialsProvider provider = new BccStsCredentialsProvider(() -> {
            if (reads.incrementAndGet() > 1) {
                throw new IllegalStateException();
            }
            return credential("test", NOW.plusSeconds(60));
        }, clock);
        provider.getCredentials();
        clock.now = NOW.plusSeconds(61);
        assertThatThrownBy(provider::getCredentials).isInstanceOf(BlogException.class);
    }

    private ObjectNode credential(String prefix, Instant expiration) {
        return mapper.createObjectNode().put("accessKeyId", prefix + "-ak")
            .put("secretAccessKey", prefix + "-sk").put("sessionToken", prefix + "-token")
            .put("expiration", expiration.toString());
    }

    private static final class MutableClock extends Clock {
        private Instant now;
        private MutableClock(Instant now) { this.now = now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
