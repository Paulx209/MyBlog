package cn.timothy.blog.service;

import cn.timothy.blog.api.ClientRequestInfo;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class LoginAttemptLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int ACCOUNT_LIMIT = 5;
    private static final int IP_LIMIT = 30;
    private static final String ACCOUNT_SCOPE = "auth-account";
    private static final String IP_SCOPE = "auth-ip";

    private final BoundedFixedWindowRateLimiter limiter;
    private final ClientRequestInfo clientRequestInfo;

    public LoginAttemptLimiter(BoundedFixedWindowRateLimiter limiter, ClientRequestInfo clientRequestInfo) {
        this.limiter = limiter;
        this.clientRequestInfo = clientRequestInfo;
    }

    public void checkAllowed(HttpServletRequest request, String username) {
        Keys keys = keys(request, username);
        if (!limiter.canProceed(ACCOUNT_SCOPE, keys.accountKey(), ACCOUNT_LIMIT, WINDOW)
            || !limiter.canProceed(IP_SCOPE, keys.ip(), IP_LIMIT, WINDOW)) {
            throw BlogException.tooManyRequests("登录尝试过于频繁，请稍后再试");
        }
    }

    public void recordFailure(HttpServletRequest request, String username) {
        Keys keys = keys(request, username);
        boolean accountRecorded = limiter.record(ACCOUNT_SCOPE, keys.accountKey(), WINDOW);
        boolean ipRecorded = limiter.record(IP_SCOPE, keys.ip(), WINDOW);
        if (!accountRecorded || !ipRecorded) {
            throw BlogException.tooManyRequests("登录尝试过于频繁，请稍后再试");
        }
    }

    public void recordSuccess(HttpServletRequest request, String username) {
        Keys keys = keys(request, username);
        limiter.clear(ACCOUNT_SCOPE, keys.accountKey());
    }

    private Keys keys(HttpServletRequest request, String username) {
        String ip = clientRequestInfo.clientIp(request);
        return new Keys(ip, ip + ':' + digest(normalizeUsername(username)));
    }

    private String normalizeUsername(String username) {
        String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        return normalized.length() > 64 ? normalized.substring(0, 64) : normalized;
    }

    private String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private record Keys(String ip, String accountKey) {
    }
}
