package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.VisitReport;
import cn.timothy.blog.api.dto.ErrorResponse;
import cn.timothy.blog.service.BlogException;
import cn.timothy.blog.service.BoundedFixedWindowRateLimiter;
import cn.timothy.blog.service.VisitRecorder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class VisitController {
    private static final Pattern BOT = Pattern.compile("bot\\b|spider|crawler|preview|headlesschrome|bingbot", Pattern.CASE_INSENSITIVE);
    private final ClientRequestInfo client;
    private final BoundedFixedWindowRateLimiter limiter;
    private final VisitRecorder recorder;

    public VisitController(ClientRequestInfo client, BoundedFixedWindowRateLimiter limiter, VisitRecorder recorder) {
        this.client = client;
        this.limiter = limiter;
        this.recorder = recorder;
    }

    @PostMapping("/api/analytics/page")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void report(@Valid @RequestBody VisitReport body, HttpServletRequest request) {
        String agent = request.getHeader("User-Agent");
        if (request.getUserPrincipal() != null || "1".equals(request.getHeader("DNT"))
            || "1".equals(request.getHeader("Sec-GPC")) || "cross-site".equals(request.getHeader("Sec-Fetch-Site"))
            || agent == null || BOT.matcher(agent).find()) return;
        String ip = client.clientIp(request);
        if (!limiter.tryAcquire("analytics", ip, 180, Duration.ofMinutes(1))) {
            throw BlogException.tooManyRequests("访问上报过于频繁");
        }
        recorder.record(body, ip, agent);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorResponse invalidBody() {
        return new ErrorResponse("BAD_REQUEST", "访问数据格式无效", LocalDateTime.now());
    }
}
