package cn.timothy.blog.api;

import cn.timothy.blog.config.BlogLoggingProperties;
import cn.timothy.blog.logging.LogSanitizer;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
public class ClientRequestInfo {

    private final BlogLoggingProperties loggingProperties;

    public ClientRequestInfo(BlogLoggingProperties loggingProperties) {
        this.loggingProperties = loggingProperties;
    }

    public String clientIp(HttpServletRequest request) {
        if (loggingProperties.isTrustForwardedHeaders()) {
            String forwardedFor = request.getHeader("X-Forwarded-For");
            if (forwardedFor != null && !forwardedFor.isBlank()) {
                return safeIp(forwardedFor.split(",")[0]);
            }
            String realIp = request.getHeader("X-Real-IP");
            if (realIp != null && !realIp.isBlank()) {
                return safeIp(realIp);
            }
        }
        return safeIp(request.getRemoteAddr());
    }

    private String safeIp(String value) {
        return LogSanitizer.value(value, 64, "unknown");
    }
}
