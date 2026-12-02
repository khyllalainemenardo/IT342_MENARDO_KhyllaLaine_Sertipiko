package edu.cit.sertipiko.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectSeminarRequest(
        @NotBlank(message = "Please give a reason so the organizer can fix the seminar.")
        @Size(max = 500, message = "Reason must be at most 500 characters.")
        String reason
) {
}
