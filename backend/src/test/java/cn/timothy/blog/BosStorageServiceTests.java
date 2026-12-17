package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cn.timothy.blog.config.BlogBosProperties;
import cn.timothy.blog.config.BlogUploadProperties;
import cn.timothy.blog.service.BccStsCredentialsProvider;
import cn.timothy.blog.service.BlogException;
import cn.timothy.blog.service.BosStorageService;
import com.baidubce.BceClientException;
import com.baidubce.auth.DefaultBceSessionCredentials;
import com.baidubce.services.bos.BosClient;
import com.baidubce.services.bos.model.PutObjectRequest;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class BosStorageServiceTests {

    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
    private final BosClient client = mock(BosClient.class);
    private final BccStsCredentialsProvider credentials = mock(BccStsCredentialsProvider.class);
    private BosStorageService storage;

    @BeforeEach
    void setUp() {
        BlogBosProperties bos = new BlogBosProperties();
        bos.setBucket("etge209");
        bos.setPublicBaseUrl("https://etge209.bj.bcebos.com/");
        storage = new BosStorageService(client, credentials, bos, new BlogUploadProperties());
    }

    @Test
    void uploadsValidatedBytesWithStsAndReturnsStablePublicUrl() throws Exception {
        var session = new DefaultBceSessionCredentials("test-ak", "test-sk", "test-token");
        when(credentials.getCredentials()).thenReturn(session);
        doAnswer(call -> {
            PutObjectRequest request = call.getArgument(0);
            assertThat(request.getBucketName()).isEqualTo("etge209");
            assertThat(request.getKey()).matches("blog-images/\\d{4}/\\d{2}/[a-f0-9-]{36}\\.png");
            assertThat(request.getRequestCredentials()).isSameAs(session);
            assertThat(request.getObjectMetadata().getContentType()).isEqualTo("image/png");
            assertThat(request.getObjectMetadata().getContentLength()).isEqualTo(PNG.length);
            assertThat(request.getInputStream().readAllBytes()).isEqualTo(PNG);
            return null;
        }).when(client).putObject(any(PutObjectRequest.class));

        var stored = storage.saveImage(png());
        assertThat(stored.publicUrl()).isEqualTo("https://etge209.bj.bcebos.com/" + stored.storageKey());
        assertThat(stored.publicUrl()).doesNotContain("?", "token", "signature");
    }

    @Test
    void rejectsInvalidImagesBeforeRequestingCredentialsOrMakingNetworkCalls() {
        MockMultipartFile html = new MockMultipartFile("file", "fake.png", "image/png",
            "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> storage.saveImage(html)).isInstanceOf(BlogException.class);
        assertThatThrownBy(() -> storage.saveImage(new MockMultipartFile("file", "wrong.jpg", "image/jpeg", PNG)))
            .isInstanceOf(BlogException.class);
        assertThatThrownBy(() -> storage.saveImage(new MockMultipartFile("file", "big.png", "image/png",
            new byte[5 * 1024 * 1024 + 1]))).isInstanceOf(BlogException.class);
        verifyNoInteractions(client, credentials);
    }

    @Test
    void propagatesCloudFailureSafelyInsteadOfReturningSuccessOrFallingBackToLocal() {
        when(credentials.getCredentials()).thenReturn(new DefaultBceSessionCredentials("test-ak", "test-sk", "test-token"));
        when(client.putObject(any(PutObjectRequest.class))).thenThrow(new BceClientException("SECRET_HEADER"));
        assertThatThrownBy(() -> storage.saveImage(png())).isInstanceOf(BlogException.class)
            .hasNoCause().hasMessageNotContaining("SECRET_HEADER");
    }

    private MockMultipartFile png() {
        return new MockMultipartFile("file", "photo.png", "image/png", PNG);
    }
}
