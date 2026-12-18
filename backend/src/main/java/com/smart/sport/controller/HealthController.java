package com.smart.sport.controller;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final String commit;

    /** Render tu dat RENDER_GIT_COMMIT; CI/CD dua vao do de biet ban moi da chay chua. */
    public HealthController(@Value("${RENDER_GIT_COMMIT:}") String commit) {
        this.commit = commit;
    }

    record Health(String status, double uptime, Instant timestamp, String commit) {
    }

    @GetMapping("/health")
    Health health() {
        return new Health("ok", ManagementFactory.getRuntimeMXBean().getUptime() / 1000.0, Instant.now(), commit);
    }

    @GetMapping("/")
    Map<String, String> root() {
        return Map.of("message", "Sport Shop API (Java + Spring Boot) is running!");
    }
}
