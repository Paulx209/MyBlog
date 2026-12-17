package cn.timothy.blog.service;

import cn.timothy.blog.config.BlogBosProperties;
import cn.timothy.blog.config.BlogUploadProperties;
import com.baidubce.BceClientException;
import com.baidubce.services.bos.BosClient;
import com.baidubce.services.bos.model.ObjectMetadata;
import com.baidubce.services.bos.model.PutObjectRequest;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@ConditionalOnProperty(prefix = "blog.uploads", name = "provider", havingValue = "bos")
public class BosStorageService implements StorageService {

    private final BosClient client;
    private final BccStsCredentialsProvider credentials;
    private final BlogBosProperties properties;
    private final ImageUploadValidator validator;

    public BosStorageService(BosClient client, BccStsCredentialsProvider credentials,
                             BlogBosProperties properties, BlogUploadProperties uploads) {
        this.client = client;
        this.credentials = credentials;
        this.properties = properties;
        this.validator = new ImageUploadValidator(uploads);
    }

    @Override
    public StoredFile saveImage(MultipartFile file) {
        ImageUploadValidator.ValidatedImage image = validator.validate(file);
        String key = properties.getKeyPrefix() + "/" + image.storageKey();
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType(image.contentType());
        metadata.setContentLength(image.size());
        try (InputStream input = file.getInputStream()) {
            PutObjectRequest request = new PutObjectRequest(properties.getBucket(), key, input, metadata);
            request.setRequestCredentials(credentials.getCredentials());
            client.putObject(request);
        } catch (IOException | BceClientException ex) {
            // Avoid logging SDK request details, which may contain signing headers or session tokens.
            throw new BlogException(HttpStatus.BAD_GATEWAY, "UPLOAD_FAILED", "图片上传至 BOS 失败，请稍后重试");
        }
        String base = properties.getPublicBaseUrl().replaceAll("/+$", "");
        return image.stored(key, base + "/" + key);
    }

    @Override
    public boolean isReady() {
        try {
            credentials.getCredentials();
            return true;
        } catch (BlogException ex) {
            return false;
        }
    }
}
