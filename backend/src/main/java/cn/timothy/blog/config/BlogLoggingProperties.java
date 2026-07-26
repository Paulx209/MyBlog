package cn.timothy.blog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "blog.logging")
public class BlogLoggingProperties {

    private boolean accessEnabled = true;
    private boolean skipHealth = true;
    private boolean trustForwardedHeaders = false;
    private String requestIdHeader = "X-Request-Id";
    private int maxUserAgentLength = 160;

    public boolean isAccessEnabled() {
        return accessEnabled;
    }

    public void setAccessEnabled(boolean accessEnabled) {
        this.accessEnabled = accessEnabled;
    }

    public boolean isSkipHealth() {
        return skipHealth;
    }

    public void setSkipHealth(boolean skipHealth) {
        this.skipHealth = skipHealth;
    }

    public boolean isTrustForwardedHeaders() {
        return trustForwardedHeaders;
    }

    public void setTrustForwardedHeaders(boolean trustForwardedHeaders) {
        this.trustForwardedHeaders = trustForwardedHeaders;
    }

    public String getRequestIdHeader() {
        return requestIdHeader;
    }

    public void setRequestIdHeader(String requestIdHeader) {
        this.requestIdHeader = requestIdHeader;
    }

    public int getMaxUserAgentLength() {
        return maxUserAgentLength;
    }

    public void setMaxUserAgentLength(int maxUserAgentLength) {
        this.maxUserAgentLength = maxUserAgentLength;
    }
}
