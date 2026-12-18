package it.projectwork.easydoctor.dto;

import jakarta.validation.constraints.NotNull;

public record DoctorActiveRequest(@NotNull Boolean active) {
}
