package cn.timothy.blog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "blog.comments")
public class BlogCommentProperties {

    private int rateLimitMinutes = 10;
    private int maxSubmissionsPerWindow = 5;
    private Moderation moderation = new Moderation();

    public int getRateLimitMinutes() {
        return rateLimitMinutes;
    }

    public void setRateLimitMinutes(int rateLimitMinutes) {
        this.rateLimitMinutes = rateLimitMinutes;
    }

    public int getMaxSubmissionsPerWindow() {
        return maxSubmissionsPerWindow;
    }

    public void setMaxSubmissionsPerWindow(int maxSubmissionsPerWindow) {
        this.maxSubmissionsPerWindow = maxSubmissionsPerWindow;
    }

    public Moderation getModeration() {
        return moderation;
    }

    public void setModeration(Moderation moderation) {
        this.moderation = moderation;
    }

    public static class Moderation {

        private boolean enabled = false;
        private String provider = "openai-compatible";
        private String endpoint = "https://api.openai.com/v1/chat/completions";
        private String apiKey = "";
        private String model = "gpt-4o-mini";
        private int timeoutSeconds = 8;
        private String mockVerdict = "";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        public void setTimeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
        }

        public String getMockVerdict() {
            return mockVerdict;
        }

        public void setMockVerdict(String mockVerdict) {
            this.mockVerdict = mockVerdict;
        }
    }
}
