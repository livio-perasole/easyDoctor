package it.projectwork.easydoctor.dto;

public record AdminSummaryResponse(
        long total,
        long requested,
        long confirmed,
        long cancelled,
        long availableFutureSlots
) {
}
