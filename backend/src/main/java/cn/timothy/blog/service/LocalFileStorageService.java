package cn.timothy.blog.service;

import cn.timothy.blog.config.BlogUploadProperties;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.stereotype.Service;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.multipart.MultipartFile;

@Service
@ConditionalOnProperty(prefix = "blog.uploads", name = "provider", havingValue = "local", matchIfMissing = true)
public class LocalFileStorageService implements StorageService {

    private final BlogUploadProperties properties;

    public LocalFileStorageService(BlogUploadProperties properties) {
        this.properties = properties;
    }

    @Override
    public StoredFile saveImage(MultipartFile file) {
        ImageUploadValidator.ValidatedImage image = new ImageUploadValidator(properties).validate(file);
        String storageKey = image.storageKey();
        Path target = rootDir().resolve(storageKey.replace("/", java.io.File.separator)).normalize();
        ensureTargetInsideRoot(target);

        try {
            Files.createDirectories(target.getParent());
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new BlogException(
                org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                "UPLOAD_FAILED",
                "图片写入失败",
                ex
            );
        }

        return image.stored(storageKey, publicPath() + "/" + storageKey);
    }

    @Override
    public boolean isReady() {
        try {
            Files.createDirectories(rootDir());
            return Files.isDirectory(rootDir()) && Files.isWritable(rootDir());
        } catch (Exception ex) {
            return false;
        }
    }

    private Path rootDir() {
        return Path.of(properties.getRootDir()).toAbsolutePath().normalize();
    }

    private String publicPath() {
        String path = properties.getPublicPath();
        if (path == null || path.isBlank()) {
            return "/uploads";
        }
        String prefixed = path.startsWith("/") ? path : "/" + path;
        return prefixed.endsWith("/") ? prefixed.substring(0, prefixed.length() - 1) : prefixed;
    }

    private void ensureTargetInsideRoot(Path target) {
        if (!target.startsWith(rootDir())) {
            throw BlogException.badRequest("图片路径不合法");
        }
    }
}
