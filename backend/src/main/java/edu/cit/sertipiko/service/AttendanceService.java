package edu.cit.sertipiko.service;

import edu.cit.sertipiko.dto.AttendanceReport;
import edu.cit.sertipiko.dto.AttendanceRow;
import edu.cit.sertipiko.dto.AttendanceSummary;
import edu.cit.sertipiko.dto.DepartmentReportRow;
import edu.cit.sertipiko.dto.ScanResponse;
import edu.cit.sertipiko.dto.SystemReport;
import edu.cit.sertipiko.entity.Attendance;
import edu.cit.sertipiko.entity.Certificate;
import edu.cit.sertipiko.entity.CompletionStatus;
import edu.cit.sertipiko.entity.DriveStatus;
import edu.cit.sertipiko.entity.EmailStatus;
import edu.cit.sertipiko.entity.Registration;
import edu.cit.sertipiko.entity.RegistrationStatus;
import edu.cit.sertipiko.entity.Seminar;
import edu.cit.sertipiko.entity.SeminarStatus;
import edu.cit.sertipiko.entity.User;
import edu.cit.sertipiko.exception.ApiException;
import edu.cit.sertipiko.repository.AttendanceRepository;
import edu.cit.sertipiko.repository.CertificateRepository;
import edu.cit.sertipiko.repository.RegistrationRepository;
import edu.cit.sertipiko.repository.SeminarRepository;
import edu.cit.sertipiko.repository.UserRepository;
import edu.cit.sertipiko.config.AppProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/** QR check-in/out (FR-17 to FR-23), completion rules (FR-24 to FR-27), and reports (FR-46 to FR-49). */
@Service
public class AttendanceService {

    private final SeminarService seminarService;
    private final SeminarRepository seminars;
    private final RegistrationRepository registrations;
    private final AttendanceRepository attendance;
    private final CertificateRepository certificates;
    private final UserRepository users;
    private final AppProperties props;

    public AttendanceService(SeminarService seminarService, SeminarRepository seminars,
                             RegistrationRepository registrations, AttendanceRepository attendance,
                             CertificateRepository certificates, UserRepository users, AppProperties props) {
        this.seminarService = seminarService;
        this.seminars = seminars;
        this.registrations = registrations;
        this.attendance = attendance;
        this.certificates = certificates;
        this.users = users;
        this.props = props;
    }

    @Transactional
    public ScanResponse scan(Long organizerId, Long seminarId, String qrToken) {
        Seminar s = seminarService.requireOwned(organizerId, seminarId);
        Instant now = Instant.now();
        if (s.getStatus() != SeminarStatus.APPROVED) {
            throw SeminarService.conflict("Scanning is only available for approved seminars.");
        }
        if (!s.isWithinEventTime(now)) { // FR-26
            throw SeminarService.conflict("Scanning is open only from " + TimeFormat.format(s.getStartTime())
                    + " to " + TimeFormat.format(s.getEndTime()) + ".");
        }
        User person = users.findByQrToken(qrToken == null ? "" : qrToken.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "This QR code is not recognized."));
        if (!person.isActive()) {
            throw SeminarService.conflict(person.getFullName() + "'s account is disabled.");
        }
        Registration reg = registrations.findBySeminar_IdAndUser_Id(seminarId, person.getId())
                .filter(Registration::isActive)
                .orElseThrow(() -> SeminarService.conflict(person.getFullName() + " is not registered for this seminar."));
        User scanner = users.getReferenceById(organizerId);
        Attendance a = attendance.findByRegistration_Id(reg.getId()).orElse(null);

        if (a == null) {
            a = attendance.saveAndFlush(new Attendance(reg, now, scanner));
            return result("CHECK_IN", person, now, a, "Checked in " + person.getFullName() + ".");
        }
        if (a.getCheckOutAt() != null) { // FR-22
            throw SeminarService.conflict(person.getFullName() + " has already checked in and checked out.");
        }
        Instant opens = a.getCheckInAt().plus(Duration.ofMinutes(props.minCheckoutMinutes()));
        if (now.isBefore(opens)) {
            throw SeminarService.conflict(person.getFullName() + " already checked in at "
                    + TimeFormat.format(a.getCheckInAt()) + ". Check-out opens at " + TimeFormat.format(opens) + ".");
        }
        a.recordCheckOut(now, scanner);
        a.evaluateCompletion(s); // FR-24
        return result("CHECK_OUT", person, now, a, "Checked out " + person.getFullName() + ".");
    }

    private static ScanResponse result(String action, User u, Instant at, Attendance a, String msg) {
        return new ScanResponse(action, u.getFullName(), u.getDepartment(), at, a.getCompletionStatus().name(), msg);
    }

    @Transactional(readOnly = true)
    public AttendanceReport report(Long organizerId, Long seminarId) {
        Seminar s = seminarService.requireOwned(organizerId, seminarId);
        List<Registration> regs = registrations.findBySeminarWithUser(seminarId, RegistrationStatus.REGISTERED);
        Map<Long, Attendance> att = attendance.findByRegistration_Seminar_Id(seminarId).stream()
                .collect(Collectors.toMap(a -> a.getRegistration().getId(), Function.identity()));
        Map<Long, Certificate> certs = certificates.findBySeminarWithUser(seminarId).stream()
                .collect(Collectors.toMap(c -> c.getRegistration().getId(), Function.identity()));

        List<AttendanceRow> rows = new ArrayList<>();
        long checkedIn = 0, completed = 0, sent = 0, failed = 0, pending = 0, uploaded = 0, driveFailed = 0;
        for (Registration r : regs) {
            Attendance a = att.get(r.getId());
            Certificate c = certs.get(r.getId());
            User u = r.getUser();
            if (a != null) {
                checkedIn++;
                if (a.getCompletionStatus() == CompletionStatus.COMPLETED) completed++;
            }
            if (c != null) {
                if (c.getEmailStatus() == EmailStatus.SENT) sent++;
                else if (c.getEmailStatus() == EmailStatus.FAILED) failed++;
                else pending++;
                if (c.getDriveStatus() == DriveStatus.UPLOADED) uploaded++;
                else if (c.getDriveStatus() == DriveStatus.FAILED) driveFailed++;
            }
            rows.add(new AttendanceRow(r.getId(), u.getFullName(), u.getEmail(), u.getDepartment(),
                    r.getRegisteredAt(), a == null ? null : a.getCheckInAt(), a == null ? null : a.getCheckOutAt(),
                    a == null ? "ABSENT" : a.getCompletionStatus().name(),
                    c == null ? null : c.getId(), c == null ? null : VerificationCodes.format(c.getVerificationCode()),
                    c == null ? null : c.getEmailStatus().name(), c == null ? null : c.getEmailError(),
                    c == null ? null : c.getDriveStatus().name(), c == null ? null : c.getDriveError()));
        }
        AttendanceSummary summary = new AttendanceSummary(regs.size(), checkedIn, completed, regs.size() - completed,
                certs.size(), sent, failed, pending, uploaded, driveFailed);
        return new AttendanceReport(seminarService.toResponse(s), summary, rows);
    }

    /** CSV export of the attendance report (FR-47), safe to open in Excel. */
    @Transactional(readOnly = true)
    public String exportCsv(Long organizerId, Long seminarId) {
        AttendanceReport report = report(organizerId, seminarId);
        StringBuilder sb = new StringBuilder("﻿");
        sb.append("Name,Email,Department,Registered,Check-in,Check-out,Status,Certificate code,Email status\r\n");
        for (AttendanceRow r : report.rows()) {
            sb.append(String.join(",", List.of(cell(r.fullName()), cell(r.email()), cell(r.department()),
                    cell(TimeFormat.format(r.registeredAt())), cell(TimeFormat.format(r.checkInAt())),
                    cell(TimeFormat.format(r.checkOutAt())), cell(r.completionStatus()),
                    cell(r.verificationCode()), cell(r.emailStatus())))).append("\r\n");
        }
        return sb.toString();
    }

    private static String cell(String v) {
        if (v == null) return "";
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) v = "'" + v; // formula injection guard
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    /** Admin summary grouped by the organizer's department (FR-49). */
    @Transactional(readOnly = true)
    public SystemReport systemReport(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw ApiException.field("to", "The end date must be on or after the start date.");
        }
        List<Seminar> list = seminars.findInRange(List.of(SeminarStatus.APPROVED, SeminarStatus.COMPLETED),
                from.atStartOfDay(TimeFormat.zone()).toInstant(),
                to.plusDays(1).atStartOfDay(TimeFormat.zone()).toInstant());
        List<Long> ids = list.stream().map(Seminar::getId).toList();
        Map<Long, Long> regs = Map.of(), done = Map.of(), certs = Map.of();
        if (!ids.isEmpty()) {
            regs = SeminarService.countMap(registrations.countBySeminarIds(ids, RegistrationStatus.REGISTERED));
            done = SeminarService.countMap(attendance.countByStatusForSeminarIds(ids, RegistrationStatus.REGISTERED,
                    CompletionStatus.COMPLETED));
            certs = SeminarService.countMap(certificates.countBySeminarIds(ids));
        }
        Map<String, long[]> byDept = new TreeMap<>();
        for (Seminar s : list) {
            String dept = s.getOrganizer().getDepartment() == null ? "Unassigned" : s.getOrganizer().getDepartment();
            long[] t = byDept.computeIfAbsent(dept, k -> new long[4]);
            t[0]++;
            t[1] += regs.getOrDefault(s.getId(), 0L);
            t[2] += done.getOrDefault(s.getId(), 0L);
            t[3] += certs.getOrDefault(s.getId(), 0L);
        }
        long[] total = new long[4];
        List<DepartmentReportRow> rows = new ArrayList<>();
        byDept.forEach((dept, t) -> {
            rows.add(new DepartmentReportRow(dept, t[0], t[1], t[2], t[3]));
            for (int i = 0; i < 4; i++) total[i] += t[i];
        });
        return new SystemReport(from, to, rows, new DepartmentReportRow("All departments", total[0], total[1], total[2], total[3]));
    }
}
