package edu.cit.sertipiko.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record TemplateLayoutRequest(
        @NotNull(message = "Name position is required.")
        @Min(value = 0, message = "Name position must be inside the image.")
        Integer nameX,

        @NotNull(message = "Name position is required.")
        @Min(value = 0, message = "Name position must be inside the image.")
        Integer nameY,

        @NotNull(message = "Font size is required.")
        @Min(value = 8, message = "Font size must be at least 8.")
        @Max(value = 1000, message = "Font size is too large.")
        Integer fontSize,

        @NotNull(message = "Text color is required.")
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Text color must be a hex color like #1F1D1B.")
        String textColor,

        @NotNull(message = "Choose whether to print the seminar title and date.")
        Boolean showDetails
) {
}
