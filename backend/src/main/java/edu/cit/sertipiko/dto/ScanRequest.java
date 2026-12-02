package edu.cit.sertipiko.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ScanRequest(
        @NotBlank(message = "No QR code was read.")
        @Size(max = 128, message = "This is not a Sertipiko QR code.")
        String qrToken
) {
}
