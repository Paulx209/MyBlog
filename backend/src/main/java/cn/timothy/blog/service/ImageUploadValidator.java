package cn.timothy.blog.service;

import cn.timothy.blog.config.BlogUploadProperties;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

final class ImageUploadValidator {

    private static final DateTimeFormatter MONTH_PATH = DateTimeFormatter.ofPattern("yyyy/MM");
    private static final Map<String, Set<String>> ALLOWED_CONTENT_TYPES = Map.of(
        "image/jpeg", Set.of("jpg", "jpeg"),
        "image/png", Set.of("png"),
        "image/gif", Set.of("gif"),
        "image/webp", Set.of("webp")
    );

    private final BlogUploadProperties properties;

    ImageUploadValidator(BlogUploadProperties properties) {
        this.properties = properties;
    }

    ValidatedImage validate(MultipartFile file) {
        validateFile(file);
        String originalFilename = safeOriginalFilename(file);
        String contentType = normalizeContentType(file.getContentType());
        String extension = extensionOf(originalFilename);
        validateType(contentType, extension);
        validateMagicBytes(file, contentType);
        String storedFilename = UUID.randomUUID() + "." + extension;
        String key = MONTH_PATH.format(LocalDate.now()) + "/" + storedFilename;
        return new ValidatedImage(originalFilename, storedFilename, key, contentType, file.getSize());
    }

    record ValidatedImage(String originalFilename, String storedFilename, String storageKey,
                          String contentType, long size) {
        StoredFile stored(String key, String publicUrl) {
            return new StoredFile(originalFilename, storedFilename, key, publicUrl, contentType, size);
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BlogException.badRequest("请选择要上传的图片");
        }
        if (file.getSize() > properties.getMaxImageSize().toBytes()) {
            throw BlogException.badRequest("图片不能超过 5MB");
        }
    }

    private void validateType(String contentType, String extension) {
        Set<String> extensions = ALLOWED_CONTENT_TYPES.get(contentType);
        if (extensions == null || !extensions.contains(extension)) {
            throw BlogException.badRequest("仅支持 jpg、jpeg、png、gif、webp 图片");
        }
    }

    private void validateMagicBytes(MultipartFile file, String contentType) {
        byte[] header;
        try (InputStream input = file.getInputStream()) {
            header = input.readNBytes(12);
        } catch (IOException ex) {
            throw new BlogException(
                org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                "UPLOAD_FAILED",
                "图片读取失败",
                ex
            );
        }

        boolean matches = switch (contentType) {
            case "image/jpeg" -> startsWith(header, 0xFF, 0xD8, 0xFF);
            case "image/png" -> startsWith(header, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
            case "image/gif" -> startsWithAscii(header, "GIF87a") || startsWithAscii(header, "GIF89a");
            case "image/webp" -> startsWithAscii(header, "RIFF") && asciiAt(header, 8, "WEBP");
            default -> false;
        };
        if (!matches) {
            throw BlogException.badRequest("图片内容与文件类型不匹配");
        }
    }

    private boolean startsWith(byte[] value, int... expected) {
        if (value.length < expected.length) {
            return false;
        }
        for (int index = 0; index < expected.length; index++) {
            if (Byte.toUnsignedInt(value[index]) != expected[index]) {
                return false;
            }
        }
        return true;
    }

    private boolean startsWithAscii(byte[] value, String expected) {
        return asciiAt(value, 0, expected);
    }

    private boolean asciiAt(byte[] value, int offset, String expected) {
        if (value.length < offset + expected.length()) {
            return false;
        }
        for (int index = 0; index < expected.length(); index++) {
            if (value[offset + index] != (byte) expected.charAt(index)) {
                return false;
            }
        }
        return true;
    }

    private String safeOriginalFilename(MultipartFile file) {
        String original = file.getOriginalFilename();
        if (original == null || original.isBlank()) {
            return "image";
        }
        return Path.of(original).getFileName().toString();
    }

    private String normalizeContentType(String contentType) {
        if (contentType == null) {
            return "";
        }
        int parameters = contentType.indexOf(';');
        String mediaType = parameters < 0 ? contentType : contentType.substring(0, parameters);
        return mediaType.trim().toLowerCase(Locale.ROOT);
    }

    private String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            throw BlogException.badRequest("图片文件需要包含扩展名");
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

}
