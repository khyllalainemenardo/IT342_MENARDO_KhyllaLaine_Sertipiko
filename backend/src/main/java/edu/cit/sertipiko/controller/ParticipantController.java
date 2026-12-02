package edu.cit.sertipiko.controller;

import edu.cit.sertipiko.dto.CertificateResponse;
import edu.cit.sertipiko.dto.MyRegistrationResponse;
import edu.cit.sertipiko.dto.SeminarResponse;
import edu.cit.sertipiko.security.AppUserDetails;
import edu.cit.sertipiko.service.CertificateService;
import edu.cit.sertipiko.service.SeminarService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/participant")
@PreAuthorize("hasRole('PARTICIPANT')")
public class ParticipantController {

    private final SeminarService seminars;
    private final CertificateService certificates;

    public ParticipantController(SeminarService seminars, CertificateService certificates) {
        this.seminars = seminars;
        this.certificates = certificates;
    }

    @GetMapping("/seminars")
    public List<SeminarResponse> browse(@AuthenticationPrincipal AppUserDetails me) {
        return seminars.browse(me.getId());
    }

    @PostMapping("/seminars/{id}/register")
    @ResponseStatus(HttpStatus.CREATED)
    public SeminarResponse register(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        return seminars.register(me.getId(), id);
    }

    @DeleteMapping("/seminars/{id}/register")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unregister(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        seminars.unregister(me.getId(), id);
    }

    @GetMapping("/registrations")
    public List<MyRegistrationResponse> registrations(@AuthenticationPrincipal AppUserDetails me) {
        return seminars.myRegistrations(me.getId());
    }

    @GetMapping("/certificates")
    public List<CertificateResponse> myCertificates(@AuthenticationPrincipal AppUserDetails me) {
        return certificates.myCertificates(me.getId());
    }

    @GetMapping("/certificates/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        return OrganizerController.file(certificates.myCertificatePdf(me.getId(), id), "application/pdf",
                "Certificate-" + id + ".pdf", true);
    }
}
