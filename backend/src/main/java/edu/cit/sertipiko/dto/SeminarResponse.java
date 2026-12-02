package edu.cit.sertipiko.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SeminarResponse(
        Long id,
        String title,
        String description,
        String venue,
        Instant startTime,
        Instant endTime,
        int capacity,
        String status,
        String phase,
        long registeredCount,
        long seatsLeft,
        String organizerName,
        String organizerDepartment,
        String rejectionReason,
        Instant certificatesReleasedAt,
        Instant createdAt,
        Boolean hasTemplate,
        String myRegistrationStatus
) {
}
