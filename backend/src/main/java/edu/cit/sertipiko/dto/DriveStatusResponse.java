package edu.cit.sertipiko.dto;

import java.time.Instant;

/**
 * Whether certificate delivery can work right now: Google Drive (configured on the server and
 * connected by this organizer) and email (Brevo configured on the server). Shown before release
 * so the organizer knows in advance what will be skipped (ISS-01).
 */
public record DriveStatusResponse(
        boolean available,
        boolean connected,
        Instant connectedAt,
        boolean emailConfigured
) {
}
