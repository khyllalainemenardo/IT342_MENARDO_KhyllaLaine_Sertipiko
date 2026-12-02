package edu.cit.sertipiko.dto;

import java.time.LocalDate;
import java.util.List;

public record SystemReport(
        LocalDate from,
        LocalDate to,
        List<DepartmentReportRow> rows,
        DepartmentReportRow totals
) {
}
