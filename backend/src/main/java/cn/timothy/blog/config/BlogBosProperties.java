package cn.timothy.blog.config;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "blog.bos")
public class BlogBosProperties {

    private String endpoint = "https://bj.bcebos.com";
    private String bucket;
    private String publicBaseUrl;
    private String keyPrefix = "blog-images";

    public void validate() {
        requireHttpsOrigin(endpoint, "blog.bos.endpoint");
        requireHttpsOrigin(publicBaseUrl, "blog.bos.public-base-url");
        if (bucket == null || !bucket.matches("[a-z0-9][a-z0-9-]{1,61}[a-z0-9]")) {
            throw new IllegalArgumentException("blog.bos.bucket must be a valid bucket name");
        }
        if (keyPrefix == null || !keyPrefix.matches("[a-zA-Z0-9_-]+(?:/[a-zA-Z0-9_-]+)*")) {
            throw new IllegalArgumentException("blog.bos.key-prefix must contain safe path segments");
        }
    }

    private void requireHttpsOrigin(String value, String name) {
        try {
            URI uri = URI.create(value);
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null
                || !(uri.getPath().isEmpty() || uri.getPath().equals("/"))) {
                throw new IllegalArgumentException();
            }
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(name + " must be an HTTPS origin");
        }
    }

    public String getEndpoint() { return endpoint; }
    public void setEndpoint(String endpoint) { this.endpoint = endpoint; }
    public String getBucket() { return bucket; }
    public void setBucket(String bucket) { this.bucket = bucket; }
    public String getPublicBaseUrl() { return publicBaseUrl; }
    public void setPublicBaseUrl(String publicBaseUrl) { this.publicBaseUrl = publicBaseUrl; }
    public String getKeyPrefix() { return keyPrefix; }
    public void setKeyPrefix(String keyPrefix) { this.keyPrefix = keyPrefix; }
}
