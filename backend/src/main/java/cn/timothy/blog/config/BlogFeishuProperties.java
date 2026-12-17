package cn.timothy.blog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "blog.feishu")
public class BlogFeishuProperties {

    private String publicDocEndpoint = "https://feishu.cn/doc-api/raw";
    private int imageDownloadTimeoutSeconds = 15;
    private int documentFetchTimeoutSeconds = 30;

    public String getPublicDocEndpoint() {
        return publicDocEndpoint;
    }

    public void setPublicDocEndpoint(String publicDocEndpoint) {
        this.publicDocEndpoint = publicDocEndpoint;
    }

    public int getImageDownloadTimeoutSeconds() {
        return imageDownloadTimeoutSeconds;
    }

    public void setImageDownloadTimeoutSeconds(int imageDownloadTimeoutSeconds) {
        this.imageDownloadTimeoutSeconds = imageDownloadTimeoutSeconds;
    }

    public int getDocumentFetchTimeoutSeconds() {
        return documentFetchTimeoutSeconds;
    }

    public void setDocumentFetchTimeoutSeconds(int documentFetchTimeoutSeconds) {
        this.documentFetchTimeoutSeconds = documentFetchTimeoutSeconds;
    }
}
