package cn.timothy.blog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "blog.analytics")
public class BlogAnalyticsProperties {

    private int readDedupeWindowMinutes = 30;
    private int eventRetentionDays = 90;

    public int getReadDedupeWindowMinutes() {
        return readDedupeWindowMinutes;
    }

    public void setReadDedupeWindowMinutes(int readDedupeWindowMinutes) {
        this.readDedupeWindowMinutes = readDedupeWindowMinutes;
    }

    public int getEventRetentionDays() {
        return eventRetentionDays;
    }

    public void setEventRetentionDays(int eventRetentionDays) {
        this.eventRetentionDays = eventRetentionDays;
    }
}
