package cn.timothy.blog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "blog.github")
public class BlogGitHubProperties {

    private String token = "";
    private int cacheMinutes = 30;
    private int timeoutSeconds = 6;
    private int maxRepositories = 20;

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public int getCacheMinutes() {
        return cacheMinutes;
    }

    public void setCacheMinutes(int cacheMinutes) {
        this.cacheMinutes = cacheMinutes;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public int getMaxRepositories() {
        return maxRepositories;
    }

    public void setMaxRepositories(int maxRepositories) {
        this.maxRepositories = maxRepositories;
    }
}
