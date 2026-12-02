package edu.cit.sertipiko.dto;

/** FR-46: per-seminar counts. */
public record AttendanceSummary(
        long registered,
        long checkedIn,
        long completed,
        long incomplete,
        long certificatesIssued,
        long emailsSent,
        long emailsFailed,
        long emailsPending,
        long driveUploaded,
        long driveFailed
) {
}
