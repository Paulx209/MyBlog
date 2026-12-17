package cn.timothy.blog.api;

import cn.timothy.blog.service.StorageService;
import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {

    private static final int DATABASE_VALIDATION_TIMEOUT_SECONDS = 2;

    private final DataSource dataSource;
    private final StorageService storageService;

    public HealthController(DataSource dataSource, StorageService storageService) {
        this.dataSource = dataSource;
        this.storageService = storageService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        boolean databaseReady = databaseReady();
        boolean storageReady = storageReady();
        boolean ready = databaseReady && storageReady;

        Map<String, Object> checks = new LinkedHashMap<>();
        checks.put("database", databaseReady ? "up" : "down");
        checks.put("storage", storageReady ? "up" : "down");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", ready ? "ok" : "degraded");
        body.put("service", "my-blog-backend");
        body.put("time", Instant.now().toString());
        body.put("checks", checks);
        return ResponseEntity.status(ready ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }

    private boolean databaseReady() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(DATABASE_VALIDATION_TIMEOUT_SECONDS);
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean storageReady() {
        try {
            return storageService.isReady();
        } catch (Exception ex) {
            return false;
        }
    }
}
