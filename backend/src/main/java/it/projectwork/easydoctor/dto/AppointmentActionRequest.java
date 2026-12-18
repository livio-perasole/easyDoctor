package it.projectwork.easydoctor.dto;

import it.projectwork.easydoctor.constants.AppointmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AppointmentActionRequest(@NotNull AppointmentStatus status, @Size(max = 500) String reason) {
}
