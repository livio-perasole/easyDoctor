package it.projectwork.easydoctor.dto;

import java.util.List;

public record MedicalCenterResponse(
        Long id,
        String name,
        String address,
        String phone,
        Double latitude,
        Double longitude,
        List<SpecializationResponse> specializations
) {
}
