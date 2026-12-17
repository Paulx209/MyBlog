package cn.timothy.blog.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.timothy.blog.api.ClientRequestInfo;
import cn.timothy.blog.config.BlogLoggingProperties;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class LoginAttemptLimiterTests {

    @Test
    void sixthAccountAttemptIsBlockedAndSuccessClearsOnlyAccountState() {
        BoundedFixedWindowRateLimiter counter = new BoundedFixedWindowRateLimiter(Clock.systemUTC(), 100);
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(counter, clientRequestInfo());
        MockHttpServletRequest request = request("203.0.113.10");

        for (int attempt = 0; attempt < 5; attempt++) {
            assertThatCode(() -> limiter.checkAllowed(request, " Admin ")).doesNotThrowAnyException();
            limiter.recordFailure(request, " Admin ");
        }
        assertThatThrownBy(() -> limiter.checkAllowed(request, "admin"))
            .isInstanceOf(BlogException.class)
            .extracting(ex -> ((BlogException) ex).getCode())
            .isEqualTo("RATE_LIMITED");

        limiter.recordSuccess(request, "ADMIN");
        assertThatCode(() -> limiter.checkAllowed(request, "admin")).doesNotThrowAnyException();
        // The IP-wide failure record remains; only the account combination was cleared.
        assertThatCode(() -> limiter.checkAllowed(request, "another-user")).doesNotThrowAnyException();
    }

    @Test
    void thirtyFirstFailureFromSameIpIsBlockedAcrossAccounts() {
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(
            new BoundedFixedWindowRateLimiter(Clock.systemUTC(), 1_000),
            clientRequestInfo()
        );
        MockHttpServletRequest request = request("203.0.113.20");
        for (int attempt = 0; attempt < 30; attempt++) {
            String username = "user-" + attempt;
            limiter.checkAllowed(request, username);
            limiter.recordFailure(request, username);
        }

        assertThatThrownBy(() -> limiter.checkAllowed(request, "new-user"))
            .isInstanceOf(BlogException.class)
            .extracting(ex -> ((BlogException) ex).getStatus().value())
            .isEqualTo(429);
    }

    private ClientRequestInfo clientRequestInfo() {
        BlogLoggingProperties properties = new BlogLoggingProperties();
        properties.setTrustForwardedHeaders(false);
        return new ClientRequestInfo(properties);
    }

    private MockHttpServletRequest request(String remoteAddress) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddress);
        return request;
    }
}
