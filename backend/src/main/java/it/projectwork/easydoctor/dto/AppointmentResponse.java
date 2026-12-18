package it.projectwork.easydoctor.dto;

import it.projectwork.easydoctor.constants.AppointmentStatus;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;

public record AppointmentResponse(
        Long id,
        String bookingCode,
        SlotResponse slot,
        String patientName,
        String patientEmail,
        String patientPhone,
        String notes,
        String cancellationReason,
        AppointmentStatus status,
        BigDecimal cost,
        LocalDateTime createdAt,
        List<MedicalReportResponse> reports
) {
}
