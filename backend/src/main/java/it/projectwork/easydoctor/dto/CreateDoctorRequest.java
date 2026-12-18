package it.projectwork.easydoctor.dto;

import it.projectwork.easydoctor.constants.MedicalSpecialization;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;

public record CreateDoctorRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Email @Size(max = 160) String username,
        @NotBlank @Size(min = 8, max = 80) String password,
        @NotNull MedicalSpecialization specialization,
        @NotBlank @Size(max = 1200) String bio,
        @NotNull @DecimalMin("0.01") @Digits(integer = 6, fraction = 2) BigDecimal consultationFee,
        Long medicalCenterId) {
}
