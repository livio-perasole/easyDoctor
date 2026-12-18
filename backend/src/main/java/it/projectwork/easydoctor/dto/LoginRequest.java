package it.projectwork.easydoctor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Il nome utente è obbligatorio")
        @Size(max = 160, message = "Il nome utente non può superare 160 caratteri")
        String username,

        @NotBlank(message = "La password è obbligatoria")
        @Size(max = 200, message = "La password non può superare 200 caratteri")
        String password
) {
}
