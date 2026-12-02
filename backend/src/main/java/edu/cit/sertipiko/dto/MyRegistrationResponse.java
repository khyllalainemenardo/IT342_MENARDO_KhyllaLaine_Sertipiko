package edu.cit.sertipiko.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MyRegistrationResponse(
        Long registrationId,
        String status,
        Instant registeredAt,
        Long seminarId,
        String seminarTitle,
        String venue,
        Instant startTime,
        Instant endTime,
        String seminarStatus,
        String phase,
        String organizerDepartment,
        Instant checkInAt,
        Instant checkOutAt,
        String completionStatus,
        boolean canCancel
) {
}
