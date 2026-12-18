package it.projectwork.easydoctor.dto;

import java.time.LocalDateTime;

public record MedicalReportResponse(
        Long id,
        String filename,
        String contentType,
        long size,
        LocalDateTime uploadedAt
) {
}
