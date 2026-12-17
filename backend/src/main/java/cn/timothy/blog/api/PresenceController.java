package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.PresenceStatusResponse;
import cn.timothy.blog.api.dto.PresenceStatusUpdateRequest;
import cn.timothy.blog.api.dto.PresenceViewerHeartbeatRequest;
import cn.timothy.blog.config.BlogPresenceProperties;
import cn.timothy.blog.service.BlogException;
import cn.timothy.blog.service.PresenceService;
import cn.timothy.blog.service.BoundedFixedWindowRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayDeque;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/presence")
public class PresenceController {

    private static final String REPORT_TOKEN_HEADER = "X-Presence-Token";

    private final PresenceService presenceService;
    private final byte[] reportToken;
    private final ClientRequestInfo clientRequestInfo;
    private final BoundedFixedWindowRateLimiter rateLimiter;
    private final ArrayDeque<Long> waves = new ArrayDeque<>();

    public PresenceController(
        PresenceService presenceService,
        BlogPresenceProperties properties,
        ClientRequestInfo clientRequestInfo,
        BoundedFixedWindowRateLimiter rateLimiter
    ) {
        this.presenceService = presenceService;
        this.clientRequestInfo = clientRequestInfo;
        this.rateLimiter = rateLimiter;
        String configuredToken = properties.getReportToken();
        this.reportToken = StringUtils.hasText(configuredToken)
            ? configuredToken.getBytes(StandardCharsets.UTF_8)
            : new byte[0];
    }

    @GetMapping
    PresenceStatusResponse status() {
        return presenceService.getStatus();
    }

    @PostMapping
    PresenceStatusResponse updateStatus(
        @RequestHeader(name = REPORT_TOKEN_HEADER, required = false) String suppliedToken,
        @Valid @RequestBody PresenceStatusUpdateRequest request
    ) {
        if (!isValidReportToken(suppliedToken)) {
            throw new BlogException(
                HttpStatus.UNAUTHORIZED,
                "PRESENCE_REPORT_UNAUTHORIZED",
                "Invalid presence report token"
            );
        }
        return presenceService.updateStatus(request);
    }

    @PostMapping("/viewers")
    PresenceStatusResponse viewerHeartbeat(
        @Valid @RequestBody PresenceViewerHeartbeatRequest request,
        HttpServletRequest httpRequest
    ) {
        if (!rateLimiter.tryAcquire(
            "presence-viewer",
            clientRequestInfo.clientIp(httpRequest),
            30,
            Duration.ofMinutes(1)
        )) {
            throw BlogException.tooManyRequests("访客心跳过于频繁，请稍后再试");
        }
        return presenceService.recordViewer(request.visitorId());
    }

    // No visitor identity or message is sent to the desktop. Acknowledge after notification.
    public record WaveBatch(long cursor, int count) {}

    @PostMapping("/wave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void wave(@Valid @RequestBody PresenceViewerHeartbeatRequest request, HttpServletRequest httpRequest) {
        Duration window = Duration.ofMinutes(5);
        if (!rateLimiter.tryAcquire("wave-ip", clientRequestInfo.clientIp(httpRequest), 6, window)
                || !rateLimiter.tryAcquire("wave-visitor", request.visitorId().trim(), 1, window)) {
            throw BlogException.tooManyRequests("刚刚已经打过招呼了，稍后再来吧");
        }
        synchronized (waves) {
            if (waves.size() >= 100) waves.removeFirst();
            waves.addLast(Math.max(System.currentTimeMillis(), waves.isEmpty() ? 0 : waves.getLast() + 1));
        }
    }

    @PostMapping("/waves")
    WaveBatch pollWaves(@RequestHeader(name = REPORT_TOKEN_HEADER, required = false) String token,
                        @RequestBody WaveBatch ack) {
        if (!isValidReportToken(token)) {
            throw new BlogException(HttpStatus.UNAUTHORIZED, "PRESENCE_REPORT_UNAUTHORIZED", "Invalid presence report token");
        }
        synchronized (waves) {
            long cutoff = Math.max(ack.cursor(), System.currentTimeMillis() - Duration.ofHours(1).toMillis());
            while (!waves.isEmpty() && waves.getFirst() <= cutoff) waves.removeFirst();
            return new WaveBatch(waves.isEmpty() ? 0 : waves.getLast(), waves.size());
        }
    }

    private boolean isValidReportToken(String suppliedToken) {
        if (reportToken.length == 0 || !StringUtils.hasText(suppliedToken)) {
            return false;
        }
        return MessageDigest.isEqual(reportToken, suppliedToken.getBytes(StandardCharsets.UTF_8));
    }
}
