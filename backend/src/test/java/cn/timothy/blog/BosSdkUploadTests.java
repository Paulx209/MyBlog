package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.timothy.blog.config.BlogBosProperties;
import cn.timothy.blog.config.BlogUploadProperties;
import cn.timothy.blog.service.BccStsCredentialsProvider;
import cn.timothy.blog.service.BosStorageService;
import com.baidubce.auth.DefaultBceSessionCredentials;
import com.baidubce.services.bos.BosClient;
import com.baidubce.services.bos.BosClientConfiguration;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/** Exercise the real SDK signing/HTTP path against a loopback receiver, with fake STS credentials only. */
class BosSdkUploadTests {

    @Test
    void sendsSessionTokenSignatureAndOriginalImageThroughTheRealSdk() throws Exception {
        HttpServer receiver = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicReference<String> token = new AtomicReference<>();
        AtomicReference<String> signature = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<byte[]> received = new AtomicReference<>();
        receiver.createContext("/", request -> {
            token.set(request.getRequestHeaders().getFirst("x-bce-security-token"));
            signature.set(request.getRequestHeaders().getFirst("Authorization"));
            contentType.set(request.getRequestHeaders().getFirst("Content-Type"));
            path.set(request.getRequestURI().getPath());
            received.set(request.getRequestBody().readAllBytes());
            request.getResponseHeaders().add("ETag", "\"test-etag\"");
            request.getResponseHeaders().add("x-bce-request-id", "test-request");
            request.sendResponseHeaders(200, -1);
            request.close();
        });
        receiver.start();
        BosClient client = null;
        try {
            BosClientConfiguration config = new BosClientConfiguration();
            config.setEndpoint("http://127.0.0.1:" + receiver.getAddress().getPort());
            config.setPathStyleAccessEnable(true);
            config.setConnectionTimeoutInMillis(1000);
            config.setSocketTimeoutInMillis(2000);
            client = new BosClient(config);
            BccStsCredentialsProvider credentials = mock(BccStsCredentialsProvider.class);
            when(credentials.getCredentials()).thenReturn(new DefaultBceSessionCredentials("test-ak", "test-sk", "test-token"));
            BlogBosProperties bos = new BlogBosProperties();
            bos.setBucket("etge209");
            bos.setPublicBaseUrl("https://etge209.bj.bcebos.com");
            BosStorageService storage = new BosStorageService(client, credentials, bos, new BlogUploadProperties());
            byte[] image = {'G', 'I', 'F', '8', '9', 'a'};
            var stored = storage.saveImage(new MockMultipartFile("file", "test.gif", "image/gif", image));

            assertThat(token.get()).isEqualTo("test-token");
            assertThat(signature.get()).startsWith("bce-auth-v1/test-ak/");
            assertThat(contentType.get()).isEqualTo("image/gif");
            assertThat(path.get()).isEqualTo("/v1/etge209/" + stored.storageKey());
            assertThat(received.get()).isEqualTo(image);
        } finally {
            if (client != null) { client.shutdown(); }
            receiver.stop(0);
        }
    }
}
