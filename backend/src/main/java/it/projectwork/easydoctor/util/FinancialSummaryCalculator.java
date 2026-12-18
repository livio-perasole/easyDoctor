package it.projectwork.easydoctor.util;

import it.projectwork.easydoctor.constants.AppointmentStatus;
import it.projectwork.easydoctor.dto.FinancialSummaryResponse;
import it.projectwork.easydoctor.entity.Appointment;

import java.math.BigDecimal;
import java.util.Collection;

public final class FinancialSummaryCalculator {

    private FinancialSummaryCalculator() {
    }

    public static FinancialSummaryResponse calculate(Collection<Appointment> appointments) {
        BigDecimal completed = BigDecimal.ZERO;
        BigDecimal scheduled = BigDecimal.ZERO;
        BigDecimal cancelled = BigDecimal.ZERO;
        long completedAppointments = 0;
        long scheduledAppointments = 0;
        long cancelledAppointments = 0;

        for (Appointment appointment : appointments) {
            BigDecimal cost = appointment.getCost() == null ? BigDecimal.ZERO : appointment.getCost();
            if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
                completed = completed.add(cost);
                completedAppointments++;
            } else if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
                cancelled = cancelled.add(cost);
                cancelledAppointments++;
            } else {
                scheduled = scheduled.add(cost);
                scheduledAppointments++;
            }
        }

        return new FinancialSummaryResponse(completed.add(scheduled), completed, scheduled, cancelled,
                completedAppointments, scheduledAppointments, cancelledAppointments);
    }
}
