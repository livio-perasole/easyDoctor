package it.projectwork.easydoctor.dto;

public record DoctorSummaryResponse(
        Long id,
        String name,
        String specialization,
        String specialty,
        MedicalCenterResponse medicalCenter
) {
}
