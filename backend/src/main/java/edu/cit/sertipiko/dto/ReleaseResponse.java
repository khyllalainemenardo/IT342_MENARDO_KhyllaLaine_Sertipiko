package edu.cit.sertipiko.dto;

public record ReleaseResponse(
        int issued,
        int alreadyIssued,
        int queuedForDelivery,
        String message
) {
}
