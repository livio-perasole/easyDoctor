package it.projectwork.easydoctor.dto;

import java.math.BigDecimal;

public record DoctorAdminResponse(Long id, String name, String username, String specialization,
                                  String specialty, String bio, BigDecimal consultationFee, boolean active,
                                  MedicalCenterResponse medicalCenter) {
}
