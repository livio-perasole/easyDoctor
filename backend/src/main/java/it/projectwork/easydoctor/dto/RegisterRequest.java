package it.projectwork.easydoctor.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "L'email è obbligatoria")
        @Email(message = "Inserisci un indirizzo email valido")
        @Size(max = 160, message = "L'email non può superare 160 caratteri")
        String email,

        @NotBlank(message = "Il nome è obbligatorio")
        @Size(max = 120, message = "Il nome non può superare 120 caratteri")
        String firstName,

        @NotBlank(message = "Il cognome è obbligatorio")
        @Size(max = 120, message = "Il cognome non può superare 120 caratteri")
        String lastName,

        @NotBlank(message = "La password è obbligatoria")
        @Size(min = 8, max = 72, message = "La password deve contenere da 8 a 72 caratteri")
        String password
) {
}
