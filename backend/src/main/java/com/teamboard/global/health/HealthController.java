package com.teamboard.global.health;

import java.time.Instant;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 프론트엔드와 collab 서버가 백엔드 연결을 확인할 때 쓰는 가벼운 엔드포인트.
 * DB·스토리지까지 포함한 상세 상태는 /actuator/health 를 보세요.
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    @GetMapping
    public HealthResponse health() {
        return new HealthResponse("UP", "teamboard-backend", Instant.now());
    }

    public record HealthResponse(String status, String service, Instant time) {
    }
}
