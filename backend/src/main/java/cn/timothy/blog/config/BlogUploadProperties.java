package cn.timothy.blog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

@ConfigurationProperties(prefix = "blog.uploads")
public class BlogUploadProperties {

    public enum Provider { LOCAL, BOS }

    private Provider provider = Provider.LOCAL;
    private String rootDir = "../data/uploads";
    private String publicPath = "/uploads";
    private DataSize maxImageSize = DataSize.ofMegabytes(5);

    public Provider getProvider() {
        return provider;
    }

    public void setProvider(Provider provider) {
        this.provider = provider;
    }

    public String getRootDir() {
        return rootDir;
    }

    public void setRootDir(String rootDir) {
        this.rootDir = rootDir;
    }

    public String getPublicPath() {
        return publicPath;
    }

    public void setPublicPath(String publicPath) {
        this.publicPath = publicPath;
    }

    public DataSize getMaxImageSize() {
        return maxImageSize;
    }

    public void setMaxImageSize(DataSize maxImageSize) {
        this.maxImageSize = maxImageSize;
    }
}
