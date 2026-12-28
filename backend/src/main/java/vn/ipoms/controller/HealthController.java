package vn.ipoms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Tag(name = "Health", description = "Service liveness check")
@RestController
@RequestMapping("/api/health")
public class HealthController {

    @Value("${spring.application.name:ipoms-backend}")
    private String appName;

    @Value("${spring.profiles.active:default}")
    private String activeProfile;

    @Operation(summary = "Check service health",
            description = "Returns status, service name, active profile, server timestamp and version. Public.")
    @SecurityRequirements
    @GetMapping
    public ResponseEntity<Map<String, Object>> checkHealth() {
        Map<String, Object> status = new HashMap<>();
        status.put("status", "UP");
        status.put("service", appName);
        status.put("profile", activeProfile);
        status.put("timestamp", Instant.now().toString());
        status.put("version", "1.0.0");
        return ResponseEntity.ok(status);

    }
}
