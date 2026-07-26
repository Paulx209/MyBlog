package cn.timothy.blog.logging;

import cn.timothy.blog.api.ClientRequestInfo;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SecurityEventLogger {

    private static final Logger LOGGER = LoggerFactory.getLogger(SecurityEventLogger.class);
    private static final String SECURITY_LOG = "event=SECURITY_EVENT type={} result={} clientIp={} "
        + "actor={} path={} reason={} sizeBytes={} contentType={}";

    private final ClientRequestInfo clientRequestInfo;

    public SecurityEventLogger(ClientRequestInfo clientRequestInfo) {
        this.clientRequestInfo = clientRequestInfo;
    }

    public void loginSucceeded(HttpServletRequest request, String username) {
        LOGGER.info(SECURITY_LOG, values(request, "AUTH_LOGIN", "SUCCESS", username, "-", -1L, "-"));
    }

    public void loginFailed(HttpServletRequest request, String username, String reason) {
        LOGGER.warn(SECURITY_LOG, values(request, "AUTH_LOGIN", "FAILURE", username, reason, -1L, "-"));
    }

    public void logout(HttpServletRequest request, String username) {
        LOGGER.info(SECURITY_LOG, values(request, "AUTH_LOGOUT", "SUCCESS", username, "-", -1L, "-"));
    }

    public void uploadRejected(HttpServletRequest request, String reason, long sizeBytes, String contentType) {
        LOGGER.warn(
            SECURITY_LOG,
            values(request, "UPLOAD", "REJECTED", authenticatedActor(request), reason, sizeBytes, contentType)
        );
    }

    public void uploadFailed(HttpServletRequest request, String reason, long sizeBytes, String contentType) {
        LOGGER.error(
            SECURITY_LOG,
            values(request, "UPLOAD", "FAILURE", authenticatedActor(request), reason, sizeBytes, contentType)
        );
    }

    private Object[] values(
        HttpServletRequest request,
        String type,
        String result,
        String actor,
        String reason,
        long sizeBytes,
        String contentType
    ) {
        return new Object[] {
            type,
            result,
            clientRequestInfo.clientIp(request),
            LogSanitizer.value(actor, 80, "anonymous"),
            LogSanitizer.path(request.getRequestURI()),
            LogSanitizer.value(reason, 80, "-"),
            sizeBytes < 0 ? "-" : sizeBytes,
            LogSanitizer.value(contentType, 80, "-")
        };
    }

    private String authenticatedActor(HttpServletRequest request) {
        return request.getUserPrincipal() == null ? "anonymous" : request.getUserPrincipal().getName();
    }
}
