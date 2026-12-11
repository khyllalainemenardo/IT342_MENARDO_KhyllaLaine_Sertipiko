package edu.cit.sertipiko.service;

import edu.cit.sertipiko.dto.MyRegistrationResponse;
import edu.cit.sertipiko.dto.PageResponse;
import edu.cit.sertipiko.dto.SeminarRequest;
import edu.cit.sertipiko.dto.SeminarResponse;
import edu.cit.sertipiko.entity.Attendance;
import edu.cit.sertipiko.entity.Registration;
import edu.cit.sertipiko.entity.RegistrationStatus;
import edu.cit.sertipiko.entity.Seminar;
import edu.cit.sertipiko.entity.SeminarStatus;
import edu.cit.sertipiko.entity.User;
import edu.cit.sertipiko.exception.ApiException;
import edu.cit.sertipiko.repository.AttendanceRepository;
import edu.cit.sertipiko.repository.CertificateTemplateRepository;
import edu.cit.sertipiko.repository.RegistrationRepository;
import edu.cit.sertipiko.repository.SeminarRepository;
import edu.cit.sertipiko.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Seminar lifecycle (FR-08 to FR-16): create, edit, approve or reject, cancel, register. */
@Service
public class SeminarService {

    private final SeminarRepository seminars;
    private final RegistrationRepository registrations;
    private final AttendanceRepository attendance;
    private final CertificateTemplateRepository templates;
    private final UserRepository users;
    private final EmailService email;

    public SeminarService(SeminarRepository seminars, RegistrationRepository registrations,
                          AttendanceRepository attendance, CertificateTemplateRepository templates,
                          UserRepository users, EmailService email) {
        this.seminars = seminars;
        this.registrations = registrations;
        this.attendance = attendance;
        this.templates = templates;
        this.users = users;
        this.email = email;
    }

    // ---------- organizer ----------

    @Transactional(readOnly = true)
    public PageResponse<SeminarResponse> listForOrganizer(Long organizerId, SeminarStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startTime"));
        return PageResponse.of(seminars.pageByOrganizer(organizerId, status, pageable), l -> toResponses(l, null));
    }

    @Transactional(readOnly = true)
    public SeminarResponse getForOrganizer(Long organizerId, Long id) {
        return toResponse(requireOwned(organizerId, id));
    }

    @Transactional
    public SeminarResponse create(Long organizerId, SeminarRequest req) {
        Seminar s = new Seminar();
        s.setOrganizer(users.getReferenceById(organizerId));
        apply(s, req, 0);
        return toResponse(seminars.save(s));
    }

    @Transactional
    public SeminarResponse update(Long organizerId, Long id, SeminarRequest req) {
        Seminar s = requireOwned(organizerId, id);
        if (s.getStatus() != SeminarStatus.PENDING && s.getStatus() != SeminarStatus.APPROVED
                && s.getStatus() != SeminarStatus.REJECTED) {
            throw conflict("Only pending, approved, or rejected seminars can be edited.");
        }
        if (s.hasStarted(Instant.now())) {
            throw conflict("A seminar cannot be edited after it starts.");
        }
        apply(s, req, registrations.countBySeminar_IdAndStatus(id, RegistrationStatus.REGISTERED));
        if (s.getStatus() == SeminarStatus.REJECTED) {
            s.setStatus(SeminarStatus.PENDING); // resubmitted for approval
            s.setRejectionReason(null);
        }
        return toResponse(s);
    }

    @Transactional
    public SeminarResponse cancel(Long organizerId, Long id) {
        Seminar s = requireOwned(organizerId, id);
        if (s.getStatus() == SeminarStatus.CANCELLED || s.getStatus() == SeminarStatus.COMPLETED
                || s.hasStarted(Instant.now())) {
            throw conflict("Only seminars that have not started can be cancelled.");
        }
        s.setStatus(SeminarStatus.CANCELLED);
        for (Registration r : registrations.findBySeminarWithUser(id, RegistrationStatus.REGISTERED)) {
            User u = r.getUser();
            String title = s.getTitle();
            AfterCommit.run(() -> email.notify(u.getEmail(), u.getFullName(), "Seminar cancelled: " + title,
                    "The seminar \"" + title + "\" you registered for has been cancelled by the organizer."));
        }
        return toResponse(s);
    }

    /** Loads a seminar for its organizer: 404 if missing, 403 if it belongs to someone else (FR-23). */
    public Seminar requireOwned(Long organizerId, Long id) {
        Seminar s = seminars.findWithOrganizer(id).orElseThrow(SeminarService::notFound);
        if (!s.isOwnedBy(organizerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only manage your own seminars.");
        }
        return s;
    }

    private void apply(Seminar s, SeminarRequest req, long registered) {
        Instant start = req.startTime().truncatedTo(ChronoUnit.MINUTES);
        Instant end = req.endTime().truncatedTo(ChronoUnit.MINUTES);
        Instant now = Instant.now();
        if (!start.isAfter(now)) {
            throw ApiException.field("startTime", "Start time must be in the future.");
        }
        if (start.isAfter(now.plus(Duration.ofDays(366)))) {
            throw ApiException.field("startTime", "Start time must be within the next 12 months.");
        }
        if (!end.isAfter(start)) {
            throw ApiException.field("endTime", "End time must be after the start time.");
        }
        if (Duration.between(start, end).compareTo(Duration.ofDays(7)) > 0) {
            throw ApiException.field("endTime", "A seminar can last at most 7 days.");
        }
        java.util.Set<String> missing = CertificateFonts.unsupported(req.title());
        if (!missing.isEmpty()) {
            throw ApiException.field("title", "The title is printed on certificates and these characters cannot be printed: "
                    + String.join(" ", missing) + ".");
        }
        if (req.capacity() < registered) {
            throw ApiException.field("capacity", "Capacity cannot be lower than the " + registered + " current registrations.");
        }
        s.setTitle(req.title().trim());
        s.setDescription(req.description().trim());
        s.setVenue(req.venue().trim());
        s.setStartTime(start);
        s.setEndTime(end);
        s.setCapacity(req.capacity());
    }

    // ---------- admin ----------

    @Transactional(readOnly = true)
    public PageResponse<SeminarResponse> listForAdmin(SeminarStatus status, int page, int size) {
        // A status filter (for example the pending queue) lists the soonest first; "all" lists the newest first.
        Sort sort = status == null ? Sort.by(Sort.Direction.DESC, "createdAt") : Sort.by(Sort.Direction.ASC, "startTime");
        return PageResponse.of(seminars.pageForAdmin(status, PageRequest.of(page, size, sort)), l -> toResponses(l, null));
    }

    @Transactional
    public SeminarResponse decide(Long adminId, Long id, boolean approve, String reason) {
        Seminar s = seminars.findWithOrganizer(id).orElseThrow(SeminarService::notFound);
        if (s.getStatus() != SeminarStatus.PENDING) {
            throw conflict("This seminar has already been reviewed.");
        }
        if (approve && s.hasStarted(Instant.now())) {
            throw conflict("This seminar's start time has passed. Ask the organizer to update it.");
        }
        if (!approve && !StringUtils.hasText(reason)) {
            throw ApiException.field("reason", "Please give a reason for rejecting the seminar.");
        }
        s.setStatus(approve ? SeminarStatus.APPROVED : SeminarStatus.REJECTED);
        s.setApprovedBy(users.getReferenceById(adminId));
        s.setRejectionReason(approve ? null : reason.trim());
        return toResponse(s);
    }

    // ---------- participant ----------

    @Transactional(readOnly = true)
    public List<SeminarResponse> browse(Long userId) {
        List<Seminar> list = seminars.findUpcoming(SeminarStatus.APPROVED, Instant.now());
        Map<Long, String> mine = registrations.findByUserWithSeminar(userId).stream()
                .collect(Collectors.toMap(r -> r.getSeminar().getId(), r -> r.getStatus().name()));
        return toResponses(list, mine);
    }

    @Transactional
    public SeminarResponse register(Long userId, Long seminarId) {
        Seminar s = seminars.findByIdForUpdate(seminarId).orElseThrow(SeminarService::notFound);
        Instant now = Instant.now();
        if (s.getStatus() != SeminarStatus.APPROVED || s.hasStarted(now)) {
            throw conflict("Registration is closed for this seminar.");
        }
        Registration existing = registrations.findBySeminar_IdAndUser_Id(seminarId, userId).orElse(null);
        if (existing != null && existing.isActive()) {
            throw conflict("You are already registered for this seminar."); // FR-14
        }
        if (registrations.countBySeminar_IdAndStatus(seminarId, RegistrationStatus.REGISTERED) >= s.getCapacity()) {
            throw conflict("This seminar is full.");
        }
        User user = users.findById(userId).orElseThrow(SeminarService::notFound);
        if (existing != null) {
            existing.reactivate(now);
        } else {
            registrations.save(new Registration(s, user, now));
        }
        String when = TimeFormat.format(s.getStartTime());
        String title = s.getTitle();
        String venue = s.getVenue();
        AfterCommit.run(() -> email.notify(user.getEmail(), user.getFullName(), "Registered: " + title,
                "You are registered for \"" + title + "\" on " + when + " at " + venue
                        + ".\nShow your QR code at the entrance to check in and again when leaving to check out."));
        return toResponse(s, "REGISTERED");
    }

    @Transactional
    public void unregister(Long userId, Long seminarId) {
        Registration r = registrations.findBySeminar_IdAndUser_Id(seminarId, userId)
                .filter(Registration::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "You are not registered for this seminar."));
        if (r.getSeminar().hasStarted(Instant.now())) {
            throw conflict("You can no longer cancel after the seminar starts.");
        }
        r.cancel(Instant.now());
    }

    @Transactional(readOnly = true)
    public List<MyRegistrationResponse> myRegistrations(Long userId) {
        List<Registration> list = registrations.findByUserWithSeminar(userId);
        Map<Long, Attendance> att = attendance.findByRegistration_IdIn(
                        list.stream().map(Registration::getId).toList()).stream()
                .collect(Collectors.toMap(a -> a.getRegistration().getId(), Function.identity()));
        Instant now = Instant.now();
        return list.stream().map(r -> {
            Seminar s = r.getSeminar();
            Attendance a = att.get(r.getId());
            return new MyRegistrationResponse(r.getId(), r.getStatus().name(), r.getRegisteredAt(), s.getId(),
                    s.getTitle(), s.getVenue(), s.getStartTime(), s.getEndTime(), s.getStatus().name(),
                    phase(s, now), s.getOrganizer().getDepartment(),
                    a == null ? null : a.getCheckInAt(), a == null ? null : a.getCheckOutAt(),
                    a == null ? null : a.getCompletionStatus().name(),
                    r.isActive() && !s.hasStarted(now) && s.getStatus() == SeminarStatus.APPROVED);
        }).toList();
    }

    // ---------- mapping ----------

    public SeminarResponse toResponse(Seminar s) {
        return toResponse(s, null);
    }

    private SeminarResponse toResponse(Seminar s, String myStatus) {
        return map(s, registrations.countBySeminar_IdAndStatus(s.getId(), RegistrationStatus.REGISTERED),
                templates.existsBySeminar_Id(s.getId()), myStatus);
    }

    private List<SeminarResponse> toResponses(List<Seminar> list, Map<Long, String> mine) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Seminar::getId).toList();
        Map<Long, Long> counts = countMap(registrations.countBySeminarIds(ids, RegistrationStatus.REGISTERED));
        Set<Long> withTemplate = new HashSet<>(templates.findSeminarIdsWithTemplate(ids));
        return list.stream().map(s -> map(s, counts.getOrDefault(s.getId(), 0L), withTemplate.contains(s.getId()),
                mine == null ? null : mine.get(s.getId()))).toList();
    }

    private static SeminarResponse map(Seminar s, long registered, boolean hasTemplate, String myStatus) {
        return new SeminarResponse(s.getId(), s.getTitle(), s.getDescription(), s.getVenue(), s.getStartTime(),
                s.getEndTime(), s.getCapacity(), s.getStatus().name(), phase(s, Instant.now()), registered,
                Math.max(0, s.getCapacity() - registered), s.getOrganizer().getFullName(),
                s.getOrganizer().getDepartment(), s.getRejectionReason(), s.getCertificatesReleasedAt(),
                s.getCreatedAt(), hasTemplate, myStatus);
    }

    static String phase(Seminar s, Instant now) {
        return !s.hasStarted(now) ? "UPCOMING" : s.hasEnded(now) ? "ENDED" : "ONGOING";
    }

    public static Map<Long, Long> countMap(Collection<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(r -> (Long) r[0], r -> ((Number) r[1]).longValue()));
    }

    static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Seminar not found.");
    }

    static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }
}
