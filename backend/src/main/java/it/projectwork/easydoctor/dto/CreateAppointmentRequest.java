package it.projectwork.easydoctor.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateAppointmentRequest(
        @NotNull(message = "Lo slot è obbligatorio")
        @Positive(message = "Lo slot non è valido")
        Long slotId,

        @NotBlank(message = "Il nome del paziente è obbligatorio")
        @Size(max = 120, message = "Il nome del paziente non può superare 120 caratteri")
        String patientName,

        @NotBlank(message = "L'email è obbligatoria")
        @Email(message = "L'email non è valida")
        @Size(max = 160, message = "L'email non può superare 160 caratteri")
        String patientEmail,

        @NotBlank(message = "Il telefono è obbligatorio")
        @Size(min = 5, max = 40, message = "Il telefono deve contenere tra 5 e 40 caratteri")
        String patientPhone,

        @Size(max = 1200, message = "Le note non possono superare 1200 caratteri")
        String notes
) {
}
