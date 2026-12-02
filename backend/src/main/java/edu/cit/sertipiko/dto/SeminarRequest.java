package edu.cit.sertipiko.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record SeminarRequest(
        @NotBlank(message = "Title is required.")
        @Size(max = 150, message = "Title must be at most 150 characters.")
        String title,

        @NotBlank(message = "Description is required.")
        @Size(max = 2000, message = "Description must be at most 2000 characters.")
        String description,

        @NotBlank(message = "Venue is required.")
        @Size(max = 150, message = "Venue must be at most 150 characters.")
        String venue,

        @NotNull(message = "Start date and time is required.")
        Instant startTime,

        @NotNull(message = "End date and time is required.")
        Instant endTime,

        @NotNull(message = "Capacity is required.")
        @Min(value = 1, message = "Capacity must be at least 1.")
        @Max(value = 5000, message = "Capacity must be at most 5000.")
        Integer capacity
) {
}
