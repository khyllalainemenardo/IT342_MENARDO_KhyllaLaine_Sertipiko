package edu.cit.sertipiko.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AttendanceRow(
        Long registrationId,
        String fullName,
        String email,
        String department,
        Instant registeredAt,
        Instant checkInAt,
        Instant checkOutAt,
        String completionStatus,
        Long certificateId,
        String verificationCode,
        String emailStatus,
        String emailError,
        String driveStatus,
        String driveError
) {
}
