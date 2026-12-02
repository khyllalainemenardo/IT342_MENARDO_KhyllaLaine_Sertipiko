package edu.cit.sertipiko.dto;

import java.util.List;

public record AttendanceReport(
        SeminarResponse seminar,
        AttendanceSummary summary,
        List<AttendanceRow> rows
) {
}
