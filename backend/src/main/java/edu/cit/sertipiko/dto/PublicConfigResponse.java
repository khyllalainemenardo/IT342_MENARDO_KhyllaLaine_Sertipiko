package edu.cit.sertipiko.dto;

public record PublicConfigResponse(
        String recaptchaSiteKey,
        String schoolDomain
) {
}
