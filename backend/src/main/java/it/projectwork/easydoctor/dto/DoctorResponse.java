package it.projectwork.easydoctor.dto;

import java.math.BigDecimal;

public record DoctorResponse(
        Long id,
        String name,
        String specialization,
        String specialty,
        String bio,
        BigDecimal consultationFee,
        boolean active,
        MedicalCenterResponse medicalCenter
) {
}
