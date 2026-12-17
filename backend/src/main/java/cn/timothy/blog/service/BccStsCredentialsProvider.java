package cn.timothy.blog.service;

import com.baidubce.auth.BceSessionCredentials;
import com.baidubce.auth.DefaultBceSessionCredentials;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import org.springframework.http.HttpStatus;

/** Credentials never leave the backend. Every request receives one immutable AK/SK/token snapshot. */
public class BccStsCredentialsProvider {

    private static final URI METADATA = URI.create("http://169.254.169.254/latest/meta-data/sts-credential");
    private static final int MAX_RESPONSE_BYTES = 16 * 1024;
    private final MetadataReader reader;
    private final Clock clock;
    private BceSessionCredentials cached;
    private Instant refreshAt = Instant.MIN;

    public BccStsCredentialsProvider(ObjectMapper mapper) {
        this(() -> readMetadata(mapper), Clock.systemUTC());
    }

    BccStsCredentialsProvider(MetadataReader reader, Clock clock) {
        this.reader = reader;
        this.clock = clock;
    }

    public synchronized BceSessionCredentials getCredentials() {
        Instant now = clock.instant();
        if (cached != null && now.isBefore(refreshAt)) {
            return cached;
        }
        try {
            JsonNode json = reader.read();
            Instant expiration = Instant.parse(required(json, "expiration"));
            if (!expiration.isAfter(now.plusSeconds(30))) {
                throw new IllegalStateException();
            }
            BceSessionCredentials next = new DefaultBceSessionCredentials(
                required(json, "accessKeyId"), required(json, "secretAccessKey"), required(json, "sessionToken")
            );
            cached = next;
            Instant beforeExpiration = expiration.minusSeconds(30);
            Instant periodicRefresh = now.plusSeconds(240);
            refreshAt = beforeExpiration.isBefore(periodicRefresh) ? beforeExpiration : periodicRefresh;
            return next;
        } catch (Exception ex) {
            // Parsing and SDK exceptions can contain credentials. Do not attach their messages or causes.
            throw new BlogException(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_CREDENTIALS_UNAVAILABLE",
                "无法获取有效的 BOS 临时凭证，请检查 BCC 实例角色");
        }
    }

    private static String required(JsonNode node, String name) {
        JsonNode value = node == null ? null : node.get(name);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw new IllegalStateException();
        }
        return value.asText();
    }

    private static JsonNode readMetadata(ObjectMapper mapper) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) METADATA.toURL().openConnection(Proxy.NO_PROXY);
        connection.setConnectTimeout(2000);
        connection.setReadTimeout(2000);
        connection.setInstanceFollowRedirects(false);
        try {
            if (connection.getResponseCode() != 200) {
                throw new IllegalStateException();
            }
            try (InputStream input = connection.getInputStream()) {
                byte[] body = input.readNBytes(MAX_RESPONSE_BYTES + 1);
                if (body.length == 0 || body.length > MAX_RESPONSE_BYTES) {
                    throw new IllegalStateException();
                }
                return mapper.readTree(body);
            }
        } finally {
            connection.disconnect();
        }
    }

    @FunctionalInterface
    interface MetadataReader {
        JsonNode read() throws Exception;
    }
}
