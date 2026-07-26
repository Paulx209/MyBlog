package cn.timothy.blog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "blog.site")
public class BlogSiteProperties {

    private String defaultSiteName = "/home/etge";
    private String defaultDisplayName = "Sonicge";
    private String siteUrl = "http://localhost:5173";
    private String defaultShareImage = "";

    public String getDefaultSiteName() {
        return defaultSiteName;
    }

    public void setDefaultSiteName(String defaultSiteName) {
        this.defaultSiteName = defaultSiteName;
    }

    public String getDefaultDisplayName() {
        return defaultDisplayName;
    }

    public void setDefaultDisplayName(String defaultDisplayName) {
        this.defaultDisplayName = defaultDisplayName;
    }

    public String getSiteUrl() {
        return siteUrl;
    }

    public void setSiteUrl(String siteUrl) {
        this.siteUrl = siteUrl;
    }

    public String getDefaultShareImage() {
        return defaultShareImage;
    }

    public void setDefaultShareImage(String defaultShareImage) {
        this.defaultShareImage = defaultShareImage;
    }
}
