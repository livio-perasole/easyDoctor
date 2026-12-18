package it.projectwork.easydoctor.dto;

import java.time.Instant;

public record HealthResponse(
        String status,
        Instant timestamp
) {
}
