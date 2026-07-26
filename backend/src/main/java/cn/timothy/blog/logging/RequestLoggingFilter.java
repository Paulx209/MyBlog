package cn.timothy.blog.logging;

import cn.timothy.blog.api.ClientRequestInfo;
import cn.timothy.blog.config.BlogLoggingProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_MDC_KEY = "requestId";
    private static final String DEFAULT_REQUEST_ID_HEADER = "X-Request-Id";
    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{7,63}");
    private static final Pattern HEADER_NAME_PATTERN = Pattern.compile("[A-Za-z0-9-]{1,64}");
    private static final Logger LOGGER = LoggerFactory.getLogger(RequestLoggingFilter.class);
    private static final String ACCESS_LOG = "event=HTTP_ACCESS method={} path={} hasQuery={} status={} "
        + "durationMs={} clientIp={} actor={} userAgent={} failure={}";

    private final BlogLoggingProperties properties;
    private final ClientRequestInfo clientRequestInfo;

    public RequestLoggingFilter(BlogLoggingProperties properties, ClientRequestInfo clientRequestInfo) {
        this.properties = properties;
        this.clientRequestInfo = clientRequestInfo;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String headerName = requestIdHeaderName();
        String requestId = requestId(request, headerName);
        String previousRequestId = MDC.get(REQUEST_ID_MDC_KEY);
        long startedAt = System.nanoTime();
        Throwable failure = null;

        response.setHeader(headerName, requestId);
        MDC.put(REQUEST_ID_MDC_KEY, requestId);
        try {
            filterChain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException ex) {
            failure = ex;
            throw ex;
        } finally {
            try {
                logAccess(request, response, startedAt, failure);
            } finally {
                restorePreviousRequestId(previousRequestId);
            }
        }
    }

    private void logAccess(
        HttpServletRequest request,
        HttpServletResponse response,
        long startedAt,
        Throwable failure
    ) {
        if (!properties.isAccessEnabled() || shouldSkipAccessLog(request)) {
            return;
        }

        int status = response.getStatus();
        if (failure != null && status < 400) {
            status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
        }
        long durationMs = Math.max(0L, (System.nanoTime() - startedAt) / 1_000_000L);
        Object[] values = {
            LogSanitizer.value(request.getMethod(), 12, "UNKNOWN"),
            LogSanitizer.path(request.getRequestURI()),
            request.getQueryString() != null,
            status,
            durationMs,
            clientRequestInfo.clientIp(request),
            actor(),
            LogSanitizer.value(request.getHeader("User-Agent"), properties.getMaxUserAgentLength(), "-"),
            failure == null ? "-" : LogSanitizer.value(failure.getClass().getSimpleName(), 80, "unknown")
        };

        if (status >= 500) {
            LOGGER.error(ACCESS_LOG, values);
        } else if (status == 401 || status == 403 || status == 429) {
            LOGGER.warn(ACCESS_LOG, values);
        } else if (isMutatingRequest(request.getMethod())) {
            LOGGER.info(ACCESS_LOG, values);
        } else {
            LOGGER.debug(ACCESS_LOG, values);
        }
    }

    private String actor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
            || !authentication.isAuthenticated()
            || authentication instanceof AnonymousAuthenticationToken) {
            return "anonymous";
        }
        return LogSanitizer.value(authentication.getName(), 80, "authenticated");
    }

    private boolean shouldSkipAccessLog(HttpServletRequest request) {
        return properties.isSkipHealth() && "/api/health".equals(request.getRequestURI());
    }

    private boolean isMutatingRequest(String method) {
        return switch (method.toUpperCase(Locale.ROOT)) {
            case "POST", "PUT", "PATCH", "DELETE" -> true;
            default -> false;
        };
    }

    private String requestId(HttpServletRequest request, String headerName) {
        String incoming = request.getHeader(headerName);
        if (incoming != null && REQUEST_ID_PATTERN.matcher(incoming).matches()) {
            return incoming;
        }
        return UUID.randomUUID().toString();
    }

    private String requestIdHeaderName() {
        String configured = properties.getRequestIdHeader();
        if (configured != null && HEADER_NAME_PATTERN.matcher(configured).matches()) {
            return configured;
        }
        return DEFAULT_REQUEST_ID_HEADER;
    }

    private void restorePreviousRequestId(String previousRequestId) {
        if (previousRequestId == null) {
            MDC.remove(REQUEST_ID_MDC_KEY);
        } else {
            MDC.put(REQUEST_ID_MDC_KEY, previousRequestId);
        }
    }
}
