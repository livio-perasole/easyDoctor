package it.projectwork.easydoctor.dto;

import it.projectwork.easydoctor.constants.AppointmentStatus;
import jakarta.validation.constraints.NotNull;

public record AppointmentStatusUpdateRequest(
        @NotNull(message = "Lo stato è obbligatorio")
        AppointmentStatus status
) {
}
