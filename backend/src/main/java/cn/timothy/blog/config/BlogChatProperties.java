package cn.timothy.blog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "blog.chat")
public class BlogChatProperties {

    private int rateLimitMinutes = 1;
    private int maxMessagesPerWindow = 8;
    private int maxSseConnectionsPerConversation = 3;
    private int maxSseConnectionsPerIp = 6;
    private int maxPublicSseConnections = 100;
    private int maxAdminSseConnections = 5;

    public int getRateLimitMinutes() {
        return rateLimitMinutes;
    }

    public void setRateLimitMinutes(int rateLimitMinutes) {
        this.rateLimitMinutes = rateLimitMinutes;
    }

    public int getMaxMessagesPerWindow() {
        return maxMessagesPerWindow;
    }

    public void setMaxMessagesPerWindow(int maxMessagesPerWindow) {
        this.maxMessagesPerWindow = maxMessagesPerWindow;
    }

    public int getMaxSseConnectionsPerConversation() {
        return maxSseConnectionsPerConversation;
    }

    public void setMaxSseConnectionsPerConversation(int value) {
        this.maxSseConnectionsPerConversation = value;
    }

    public int getMaxSseConnectionsPerIp() {
        return maxSseConnectionsPerIp;
    }

    public void setMaxSseConnectionsPerIp(int value) {
        this.maxSseConnectionsPerIp = value;
    }

    public int getMaxPublicSseConnections() {
        return maxPublicSseConnections;
    }

    public void setMaxPublicSseConnections(int value) {
        this.maxPublicSseConnections = value;
    }

    public int getMaxAdminSseConnections() {
        return maxAdminSseConnections;
    }

    public void setMaxAdminSseConnections(int value) {
        this.maxAdminSseConnections = value;
    }
}
