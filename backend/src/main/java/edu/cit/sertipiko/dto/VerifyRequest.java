package edu.cit.sertipiko.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifyRequest(
        @NotBlank(message = "Enter the verification code printed on the certificate.")
        @Size(max = 40, message = "That code is too long.")
        String code,

        String recaptchaToken
) {
}
