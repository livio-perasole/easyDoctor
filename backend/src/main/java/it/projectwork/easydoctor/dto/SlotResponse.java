package it.projectwork.easydoctor.dto;

import java.time.LocalDateTime;

public record SlotResponse(
        Long id,
        DoctorSummaryResponse doctor,
        LocalDateTime startAt,
        LocalDateTime endAt,
        boolean booked
) {
}
