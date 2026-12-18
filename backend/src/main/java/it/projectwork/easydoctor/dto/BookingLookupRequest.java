package it.projectwork.easydoctor.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BookingLookupRequest(
        @NotBlank(message = "Il codice prenotazione è obbligatorio")
        @Size(max = 24, message = "Il codice prenotazione non è valido")
        String bookingCode,

        @NotBlank(message = "L'email è obbligatoria")
        @Email(message = "L'email non è valida")
        @Size(max = 160, message = "L'email non può superare 160 caratteri")
        String email
) {
}
