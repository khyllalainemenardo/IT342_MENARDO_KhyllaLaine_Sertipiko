package edu.cit.sertipiko.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CertificateResponse(
        Long id,
        String verificationCode,
        String holderName,
        String seminarTitle,
        Instant seminarDate,
        String issuingDepartment,
        Instant issuedAt,
        String emailStatus,
        String verifyUrl
) {
}
