package it.projectwork.easydoctor.dto;

public record AccountMeResponse(String username, String displayName, String email, String phone,
                                String role, Long doctorId) {
}
