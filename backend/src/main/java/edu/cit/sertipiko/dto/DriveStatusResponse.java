package edu.cit.sertipiko.dto;

import java.time.Instant;

public record DriveStatusResponse(
        boolean available,
        boolean connected,
        Instant connectedAt
) {
}
