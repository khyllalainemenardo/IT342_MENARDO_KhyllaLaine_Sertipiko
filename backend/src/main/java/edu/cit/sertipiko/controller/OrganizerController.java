package edu.cit.sertipiko.controller;

import edu.cit.sertipiko.config.AppProperties;
import edu.cit.sertipiko.dto.AttendanceReport;
import edu.cit.sertipiko.dto.DriveStatusResponse;
import edu.cit.sertipiko.dto.ReleaseResponse;
import edu.cit.sertipiko.dto.ScanRequest;
import edu.cit.sertipiko.dto.ScanResponse;
import edu.cit.sertipiko.dto.SeminarRequest;
import edu.cit.sertipiko.dto.SeminarResponse;
import edu.cit.sertipiko.dto.TemplateLayoutRequest;
import edu.cit.sertipiko.dto.TemplateResponse;
import edu.cit.sertipiko.entity.CertificateTemplate;
import edu.cit.sertipiko.security.AppUserDetails;
import edu.cit.sertipiko.service.AttendanceService;
import edu.cit.sertipiko.service.CertificateService;
import edu.cit.sertipiko.service.DriveService;
import edu.cit.sertipiko.service.SeminarService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import edu.cit.sertipiko.dto.PageResponse;
import edu.cit.sertipiko.entity.SeminarStatus;
import org.springframework.validation.annotation.Validated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@Validated
@RequestMapping("/api/organizer")
@PreAuthorize("hasRole('ORGANIZER')")
public class OrganizerController {

    private static final Logger log = LoggerFactory.getLogger(OrganizerController.class);
    private static final String DRIVE_STATE = "driveOAuthState";

    private final SeminarService seminars;
    private final AttendanceService attendance;
    private final CertificateService certificates;
    private final DriveService drive;
    private final AppProperties props;

    public OrganizerController(SeminarService seminars, AttendanceService attendance,
                               CertificateService certificates, DriveService drive, AppProperties props) {
        this.seminars = seminars;
        this.attendance = attendance;
        this.certificates = certificates;
        this.drive = drive;
        this.props = props;
    }

    // ----- seminars -----

    @GetMapping("/seminars")
    public PageResponse<SeminarResponse> list(
            @AuthenticationPrincipal AppUserDetails me,
            @RequestParam(required = false) SeminarStatus status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page must be 0 or more.") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "Size must be 1 to 100.")
            @Max(value = 100, message = "Size must be 1 to 100.") int size) {
        return seminars.listForOrganizer(me.getId(), status, page, size);
    }

    @PostMapping("/seminars")
    @ResponseStatus(HttpStatus.CREATED)
    public SeminarResponse create(@AuthenticationPrincipal AppUserDetails me, @Valid @RequestBody SeminarRequest req) {
        return seminars.create(me.getId(), req);
    }

    @GetMapping("/seminars/{id}")
    public SeminarResponse get(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        return seminars.getForOrganizer(me.getId(), id);
    }

    @PutMapping("/seminars/{id}")
    public SeminarResponse update(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                                  @Valid @RequestBody SeminarRequest req) {
        return seminars.update(me.getId(), id, req);
    }

    @PostMapping("/seminars/{id}/cancel")
    public SeminarResponse cancel(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        return seminars.cancel(me.getId(), id);
    }

    // ----- attendance -----

    @PostMapping("/seminars/{id}/scan")
    public ScanResponse scan(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                             @Valid @RequestBody ScanRequest req) {
        return attendance.scan(me.getId(), id, req.qrToken());
    }

    @GetMapping("/seminars/{id}/attendance")
    public AttendanceReport report(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        return attendance.report(me.getId(), id);
    }

    @GetMapping("/seminars/{id}/attendance/export")
    public ResponseEntity<byte[]> export(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        byte[] csv = attendance.exportCsv(me.getId(), id).getBytes(StandardCharsets.UTF_8);
        return file(csv, "text/csv", "attendance-" + id + ".csv", true);
    }

    // ----- certificate template -----

    @GetMapping("/seminars/{id}/template")
    public TemplateResponse template(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        return certificates.template(me.getId(), id);
    }

    @PostMapping(value = "/seminars/{id}/template", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TemplateResponse upload(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                                   @RequestPart("file") MultipartFile file) {
        return certificates.uploadTemplate(me.getId(), id, file);
    }

    @PutMapping("/seminars/{id}/template/layout")
    public TemplateResponse layout(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                                   @Valid @RequestBody TemplateLayoutRequest req) {
        return certificates.updateLayout(me.getId(), id, req);
    }

    @GetMapping("/seminars/{id}/template/image")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        CertificateTemplate t = certificates.templateImage(me.getId(), id);
        return file(t.getImageData(), t.getContentType(), null, false);
    }

    @GetMapping("/seminars/{id}/template/preview")
    public ResponseEntity<byte[]> preview(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        return file(certificates.preview(me.getId(), id), "application/pdf", "preview.pdf", false);
    }

    // ----- certificates -----

    @PostMapping("/seminars/{id}/certificates/release")
    public ReleaseResponse release(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        return certificates.release(me.getId(), id);
    }

    @PostMapping("/seminars/{id}/certificates/retry")
    public ReleaseResponse retry(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        return certificates.retry(me.getId(), id);
    }

    // ----- Google Drive -----

    @GetMapping("/drive/status")
    public DriveStatusResponse driveStatus(@AuthenticationPrincipal AppUserDetails me) {
        return drive.status(me.getId());
    }

    @GetMapping("/drive/connect")
    public Map<String, String> driveConnect(HttpSession session) {
        String[] stateAndUrl = drive.startConnect();
        session.setAttribute(DRIVE_STATE, stateAndUrl[0]);
        return Map.of("url", stateAndUrl[1]);
    }

    @GetMapping("/drive/callback")
    public ResponseEntity<Void> driveCallback(@AuthenticationPrincipal AppUserDetails me, HttpSession session,
                                              @RequestParam(required = false) String code,
                                              @RequestParam(required = false) String state) {
        Object expected = session.getAttribute(DRIVE_STATE);
        session.removeAttribute(DRIVE_STATE);
        String result = "error";
        if (code != null && expected != null && expected.equals(state)) {
            try {
                drive.finishConnect(me.getId(), code);
                result = "connected";
                int queued = certificates.requeueDriveUploads(me.getId());
                if (queued > 0) {
                    log.info("Queued {} skipped certificate upload(s) after organizer {} connected Drive", queued, me.getId());
                }
            } catch (Exception e) {
                log.warn("Drive connection failed: {}", e.getMessage());
            }
        }
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(props.normalizedFrontendUrl() + "/organizer/seminars?drive=" + result)).build();
    }

    @DeleteMapping("/drive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void driveDisconnect(@AuthenticationPrincipal AppUserDetails me) {
        drive.disconnect(me.getId());
    }

    static ResponseEntity<byte[]> file(byte[] body, String type, String name, boolean download) {
        ResponseEntity.BodyBuilder b = ResponseEntity.ok().contentType(MediaType.parseMediaType(type))
                .header(HttpHeaders.CACHE_CONTROL, "no-store");
        if (name != null) {
            b.header(HttpHeaders.CONTENT_DISPOSITION, (download ? "attachment" : "inline") + "; filename=\"" + name + "\"");
        }
        return b.body(body);
    }
}
