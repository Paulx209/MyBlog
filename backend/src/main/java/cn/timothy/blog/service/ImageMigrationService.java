package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.FeishuImportWarning;
import cn.timothy.blog.config.BlogFeishuProperties;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImageMigrationService {

    private final StorageService storageService;
    private final RestClient externalHttpClient;
    private final BlogFeishuProperties feishuProperties;

    public ImageMigrationService(
            StorageService storageService,
            RestClient.Builder restClientBuilder,
            BlogFeishuProperties feishuProperties) {
        this.storageService = storageService;
        this.feishuProperties = feishuProperties;
        this.externalHttpClient = restClientBuilder
                .requestFactory(new org.springframework.http.client.SimpleClientHttpRequestFactory())
                .build();
    }

    public MigrationResult migrateImages(List<String> feishuImageUrls) {
        List<String> cosUrls = new ArrayList<>();
        List<FeishuImportWarning> warnings = new ArrayList<>();

        for (int i = 0; i < feishuImageUrls.size(); i++) {
            String url = feishuImageUrls.get(i);
            try {
                byte[] imageBytes = downloadImage(url);
                String originalFilename = guessFilename(url, imageBytes);
                String contentType = contentTypeFromFilename(originalFilename);
                MultipartFile file = new ByteArrayMultipartFile("file", originalFilename, contentType, imageBytes);
                StoredFile stored = storageService.saveImage(file);
                cosUrls.add(stored.publicUrl());
            } catch (Exception ex) {
                cosUrls.add(null); // placeholder so indices align
                warnings.add(new FeishuImportWarning("IMAGE_DOWNLOAD_FAILED",
                        "图片下载失败，已替换为占位符: " + url));
            }
        }

        return new MigrationResult(cosUrls, warnings);
    }

    private byte[] downloadImage(String url) {
        return externalHttpClient.get()
                .uri(url)
                .retrieve()
                .body(byte[].class);
    }

    private String guessFilename(String url, byte[] bytes) {
        // Try to get extension from URL path
        String path = url;
        int queryStart = url.indexOf('?');
        if (queryStart > 0) {
            path = url.substring(0, queryStart);
        }
        int lastSlash = path.lastIndexOf('/');
        String name = lastSlash >= 0 ? path.substring(lastSlash + 1) : path;
        if (name.contains(".")) {
            return name;
        }
        // Infer from magic bytes
        if (bytes.length >= 3) {
            if (bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8) return "image.jpg";
            if (bytes[0] == (byte) 0x89 && bytes[1] == (byte) 0x50) return "image.png";
            if (bytes[0] == (byte) 0x47 && bytes[1] == (byte) 0x49) return "image.gif";
            if (bytes[0] == (byte) 0x52 && bytes[1] == (byte) 0x49 && bytes[8] == (byte) 0x57) return "image.webp";
        }
        return "image.dat";
    }

    private String contentTypeFromFilename(String filename) {
        String ext = "";
        int dot = filename.lastIndexOf('.');
        if (dot >= 0 && dot < filename.length() - 1) {
            ext = filename.substring(dot + 1).toLowerCase();
        }
        return switch (ext) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            default -> "application/octet-stream";
        };
    }

    public record MigrationResult(List<String> cosUrls, List<FeishuImportWarning> warnings) {}
}
