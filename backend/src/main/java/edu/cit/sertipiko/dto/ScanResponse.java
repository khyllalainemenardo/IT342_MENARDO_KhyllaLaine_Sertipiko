package edu.cit.sertipiko.dto;

import java.time.Instant;

/** FR-21: shown to the organizer after every accepted scan. */
public record ScanResponse(
        String action,
        String fullName,
        String department,
        Instant time,
        String completionStatus,
        String message
) {
}
