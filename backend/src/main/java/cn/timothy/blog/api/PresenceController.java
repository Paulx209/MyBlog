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
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/presence")
public class PresenceController {

    private static final String REPORT_TOKEN_HEADER = "X-Presence-Token";

    private final PresenceService presenceService;
    private final byte[] reportToken;
    private final ClientRequestInfo clientRequestInfo;
    private final BoundedFixedWindowRateLimiter rateLimiter;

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

    private boolean isValidReportToken(String suppliedToken) {
        if (reportToken.length == 0 || !StringUtils.hasText(suppliedToken)) {
            return false;
        }
        return MessageDigest.isEqual(reportToken, suppliedToken.getBytes(StandardCharsets.UTF_8));
    }
}
