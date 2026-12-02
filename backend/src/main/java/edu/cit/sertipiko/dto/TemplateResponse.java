package edu.cit.sertipiko.dto;

import java.time.Instant;

public record TemplateResponse(
        int imageWidth,
        int imageHeight,
        int nameX,
        int nameY,
        int fontSize,
        String textColor,
        boolean showDetails,
        Instant uploadedAt
) {
}
