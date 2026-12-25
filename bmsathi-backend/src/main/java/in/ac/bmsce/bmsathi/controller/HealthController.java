package in.ac.bmsce.bmsathi.controller;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class HealthController {

    private final JdbcTemplate jdbc;

    public HealthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/")
    public ResponseEntity<?> root() {
        Resource index = new ClassPathResource("static/index.html");
        if (index.exists() && index.isReadable()) {
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_HTML)
                    .body(index);
        }
        return ResponseEntity.ok(Map.of(
                "message", "Welcome to BMSathi Java Spring Boot Backend!",
                "stack", "Spring Boot + JDBC + MySQL"
        ));
    }

    @GetMapping("/api")
    public Map<String, Object> apiRoot() {
        return Map.of("message", "Welcome to BMSathi Java Spring Boot Backend!", "stack", "Spring Boot + JDBC + MySQL");
    }

    @GetMapping("/api/test")
    public Map<String, Object> test() {
        return Map.of("success", true, "message", "BMSathi Java API is working!");
    }

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        try {
            Integer ping = jdbc.queryForObject("SELECT 1", Integer.class);
            body.put("success", true);
            body.put("database", ping != null && ping == 1 ? "connected" : "unknown");
        } catch (Exception e) {
            body.put("success", false);
            body.put("database", "disconnected");
            body.put("message", "MySQL is not reachable.");
        }
        return body;
    }
}
