package edu.cit.sertipiko.controller;

import edu.cit.sertipiko.dto.RejectSeminarRequest;
import edu.cit.sertipiko.dto.SeminarResponse;
import edu.cit.sertipiko.dto.SystemReport;
import edu.cit.sertipiko.entity.SeminarStatus;
import edu.cit.sertipiko.security.AppUserDetails;
import edu.cit.sertipiko.service.AttendanceService;
import edu.cit.sertipiko.service.SeminarService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSeminarController {

    private final SeminarService seminars;
    private final AttendanceService attendance;

    public AdminSeminarController(SeminarService seminars, AttendanceService attendance) {
        this.seminars = seminars;
        this.attendance = attendance;
    }

    @GetMapping("/seminars")
    public List<SeminarResponse> list(@RequestParam(required = false) SeminarStatus status) {
        return seminars.listForAdmin(status);
    }

    @PostMapping("/seminars/{id}/approve")
    public SeminarResponse approve(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        return seminars.decide(me.getId(), id, true, null);
    }

    @PostMapping("/seminars/{id}/reject")
    public SeminarResponse reject(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                                  @Valid @RequestBody RejectSeminarRequest req) {
        return seminars.decide(me.getId(), id, false, req.reason());
    }

    @GetMapping("/reports")
    public SystemReport report(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return attendance.systemReport(from, to);
    }
}
