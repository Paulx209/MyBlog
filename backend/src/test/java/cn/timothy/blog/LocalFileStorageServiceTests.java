package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.timothy.blog.config.BlogUploadProperties;
import cn.timothy.blog.service.BlogException;
import cn.timothy.blog.service.LocalFileStorageService;
import cn.timothy.blog.service.StoredFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class LocalFileStorageServiceTests {

    @TempDir
    Path uploadRoot;

    private LocalFileStorageService storageService;

    @BeforeEach
    void setUp() {
        BlogUploadProperties properties = new BlogUploadProperties();
        properties.setRootDir(uploadRoot.toString());
        properties.setPublicPath("/uploads");
        storageService = new LocalFileStorageService(properties);
    }

    @Test
    void acceptsSupportedImageSignatures() throws Exception {
        assertStored("photo.jpg", "image/jpeg", bytes(0xFF, 0xD8, 0xFF, 0xE0));
        assertStored("photo.png", "image/png", bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A));
        assertStored("photo.gif", "image/gif", "GIF89a".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        assertStored("photo.webp", "image/webp", new byte[] {
            'R', 'I', 'F', 'F', 0x04, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'
        });

        try (Stream<Path> files = Files.walk(uploadRoot)) {
            assertThat(files.filter(Files::isRegularFile)).hasSize(4);
        }
    }

    @Test
    void rejectsPayloadWhenSignatureDoesNotMatchDeclaredType() {
        MockMultipartFile disguisedHtml = new MockMultipartFile(
            "file",
            "attack.jpg",
            "image/jpeg",
            "<html><script>alert(1)</script></html>".getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> storageService.saveImage(disguisedHtml))
            .isInstanceOf(BlogException.class)
            .hasMessage("图片内容与文件类型不匹配");
    }

    @Test
    void rejectsSignatureForAnotherAllowedImageType() {
        MockMultipartFile pngDisguisedAsJpeg = new MockMultipartFile(
            "file",
            "photo.jpg",
            "image/jpeg",
            bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        );

        assertThatThrownBy(() -> storageService.saveImage(pngDisguisedAsJpeg))
            .isInstanceOf(BlogException.class)
            .hasMessage("图片内容与文件类型不匹配");
    }

    private void assertStored(String filename, String contentType, byte[] content) {
        StoredFile stored = storageService.saveImage(
            new MockMultipartFile("file", filename, contentType, content)
        );
        assertThat(stored.contentType()).isEqualTo(contentType);
        assertThat(stored.publicUrl()).startsWith("/uploads/");
        assertThat(uploadRoot.resolve(stored.storageKey())).exists();
    }

    private byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int index = 0; index < values.length; index++) {
            result[index] = (byte) values[index];
        }
        return result;
    }
}
