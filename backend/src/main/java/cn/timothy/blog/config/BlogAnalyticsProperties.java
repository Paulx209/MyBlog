package cn.timothy.blog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "blog.analytics")
public class BlogAnalyticsProperties {

    private int readDedupeWindowMinutes = 30;
    private int duplicateRetentionDays = 7;

    public int getReadDedupeWindowMinutes() {
        return readDedupeWindowMinutes;
    }

    public void setReadDedupeWindowMinutes(int readDedupeWindowMinutes) {
        this.readDedupeWindowMinutes = readDedupeWindowMinutes;
    }

    public int getDuplicateRetentionDays() {
        return duplicateRetentionDays;
    }

    public void setDuplicateRetentionDays(int duplicateRetentionDays) {
        this.duplicateRetentionDays = duplicateRetentionDays;
    }
}
