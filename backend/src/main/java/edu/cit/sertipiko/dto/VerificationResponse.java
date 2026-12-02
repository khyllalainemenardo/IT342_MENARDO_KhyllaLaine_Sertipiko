package edu.cit.sertipiko.dto;

import java.time.Instant;

/** FR-42/FR-44: only what is printed on the certificate; never the holder's email. */
public record VerificationResponse(
        boolean valid,
        String verificationCode,
        String holderName,
        String seminarTitle,
        Instant seminarDate,
        String issuingDepartment,
        Instant issuedAt
) {
}
