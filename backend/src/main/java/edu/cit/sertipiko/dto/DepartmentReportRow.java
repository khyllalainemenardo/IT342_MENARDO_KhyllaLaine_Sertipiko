package edu.cit.sertipiko.dto;

public record DepartmentReportRow(
        String department,
        long seminars,
        long participants,
        long completed,
        long certificates
) {
}
