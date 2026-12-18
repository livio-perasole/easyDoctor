package it.projectwork.easydoctor.dto;

import java.math.BigDecimal;

public record FinancialSummaryResponse(
        BigDecimal total,
        BigDecimal completed,
        BigDecimal scheduled,
        BigDecimal cancelled,
        long completedAppointments,
        long scheduledAppointments,
        long cancelledAppointments
) {
}
