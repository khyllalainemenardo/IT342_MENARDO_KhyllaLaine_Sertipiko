package edu.cit.sertipiko.service;

import edu.cit.sertipiko.config.AppProperties;
import edu.cit.sertipiko.dto.CertificateResponse;
import edu.cit.sertipiko.dto.ReleaseResponse;
import edu.cit.sertipiko.dto.TemplateLayoutRequest;
import edu.cit.sertipiko.dto.TemplateResponse;
import edu.cit.sertipiko.dto.VerificationResponse;
import edu.cit.sertipiko.entity.Certificate;
import edu.cit.sertipiko.entity.CertificateTemplate;
import edu.cit.sertipiko.entity.CompletionStatus;
import edu.cit.sertipiko.entity.DriveStatus;
import edu.cit.sertipiko.entity.RegistrationStatus;
import edu.cit.sertipiko.entity.Registration;
import edu.cit.sertipiko.entity.Seminar;
import edu.cit.sertipiko.entity.SeminarStatus;
import edu.cit.sertipiko.exception.ApiException;
import edu.cit.sertipiko.repository.CertificateRepository;
import edu.cit.sertipiko.repository.CertificateTemplateRepository;
import edu.cit.sertipiko.repository.RegistrationRepository;
import edu.cit.sertipiko.repository.SeminarRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Certificate templates, generation and release (FR-28 to FR-34), downloads (FR-38 to FR-40), verification (FR-41 to FR-45). */
@Service
public class CertificateService {

    private final SeminarService seminarService;
    private final SeminarRepository seminars;
    private final RegistrationRepository registrations;
    private final CertificateRepository certificates;
    private final CertificateTemplateRepository templates;
    private final VerificationCodes codes;
    private final CertificateDelivery delivery;
    private final AppProperties props;

    public CertificateService(SeminarService seminarService, SeminarRepository seminars,
                              RegistrationRepository registrations, CertificateRepository certificates,
                              CertificateTemplateRepository templates, VerificationCodes codes,
                              CertificateDelivery delivery, AppProperties props) {
        this.seminarService = seminarService;
        this.seminars = seminars;
        this.registrations = registrations;
        this.certificates = certificates;
        this.templates = templates;
        this.codes = codes;
        this.delivery = delivery;
        this.props = props;
    }

    // ---------- template (FR-28, FR-29) ----------

    @Transactional(readOnly = true)
    public TemplateResponse template(Long organizerId, Long seminarId) {
        seminarService.requireOwned(organizerId, seminarId);
        return templates.findLayout(seminarId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No template uploaded yet."));
    }

    @Transactional
    public TemplateResponse uploadTemplate(Long organizerId, Long seminarId, MultipartFile file) {
        Seminar s = editableTemplateSeminar(organizerId, seminarId);
        byte[] data;
        try {
            data = file == null ? new byte[0] : file.getBytes();
        } catch (IOException e) {
            throw ApiException.field("file", "Could not read the uploaded file.");
        }
        if (data.length == 0) throw ApiException.field("file", "Choose a PNG or JPG image.");
        if (data.length > 5 * 1024 * 1024) throw ApiException.field("file", "The image must be 5 MB or smaller.");
        String type = isPng(data) ? "image/png" : isJpeg(data) ? "image/jpeg" : null;
        if (type == null) throw ApiException.field("file", "Only PNG and JPG images are accepted.");
        int[] size = dimensions(data);
        if (size[0] < 600 || size[1] < 400 || size[0] > 8000 || size[1] > 8000) {
            throw ApiException.field("file", "The image must be between 600x400 and 8000x8000 pixels.");
        }
        CertificateTemplate t = templates.findBySeminar_Id(seminarId).orElseGet(() -> new CertificateTemplate(s));
        t.replaceImage(data, type, size[0], size[1], Instant.now());
        templates.save(t);
        return toTemplate(t);
    }

    @Transactional
    public TemplateResponse updateLayout(Long organizerId, Long seminarId, TemplateLayoutRequest req) {
        editableTemplateSeminar(organizerId, seminarId);
        CertificateTemplate t = templates.findBySeminar_Id(seminarId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Upload a template first."));
        if (req.nameX() > t.getImageWidth() || req.nameY() > t.getImageHeight()) {
            throw ApiException.field("nameX", "The name position must be inside the image.");
        }
        t.updateLayout(req.nameX(), req.nameY(), req.fontSize(), req.textColor().toUpperCase(), req.showDetails());
        return toTemplate(t);
    }

    @Transactional(readOnly = true)
    public CertificateTemplate templateImage(Long organizerId, Long seminarId) {
        seminarService.requireOwned(organizerId, seminarId);
        CertificateTemplate t = templates.findBySeminar_Id(seminarId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No template uploaded yet."));
        t.getImageData(); // load while the transaction is open
        return t;
    }

    @Transactional(readOnly = true)
    public byte[] preview(Long organizerId, Long seminarId) {
        CertificateTemplate t = templateImage(organizerId, seminarId);
        Seminar s = t.getSeminar();
        return CertificatePdf.render(t, "Juan Dela Cruz", s.getTitle(), s.getStartTime(), "SAMPLE0000000000",
                props.verifyUrl("SAMPLE"));
    }

    private Seminar editableTemplateSeminar(Long organizerId, Long seminarId) {
        Seminar s = seminarService.requireOwned(organizerId, seminarId);
        if (s.getCertificatesReleasedAt() != null) {
            throw SeminarService.conflict("The template is locked because certificates were already released.");
        }
        if (s.getStatus() == SeminarStatus.CANCELLED || s.getStatus() == SeminarStatus.REJECTED) {
            throw SeminarService.conflict("This seminar is " + s.getStatus().name().toLowerCase() + ".");
        }
        return s;
    }

    private static TemplateResponse toTemplate(CertificateTemplate t) {
        return new TemplateResponse(t.getImageWidth(), t.getImageHeight(), t.getNameX(), t.getNameY(),
                t.getFontSize(), t.getTextColor(), t.isShowDetails(), t.getUploadedAt());
    }

    private static boolean isPng(byte[] d) {
        return d.length > 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G';
    }

    private static boolean isJpeg(byte[] d) {
        return d.length > 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF;
    }

    /** Reads width and height from the header without decoding the whole image. */
    private static int[] dimensions(byte[] data) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (in != null && readers.hasNext()) {
                ImageReader r = readers.next();
                try {
                    r.setInput(in);
                    return new int[]{r.getWidth(0), r.getHeight(0)};
                } finally {
                    r.dispose();
                }
            }
        } catch (IOException ignored) {
            // fall through
        }
        throw ApiException.field("file", "The image could not be read.");
    }

    // ---------- release (FR-30 to FR-34) ----------

    @Transactional
    public ReleaseResponse release(Long organizerId, Long seminarId) {
        seminarService.requireOwned(organizerId, seminarId);
        Seminar s = seminars.findByIdForUpdate(seminarId).orElseThrow(SeminarService::notFound);
        if (s.getStatus() != SeminarStatus.APPROVED && s.getStatus() != SeminarStatus.COMPLETED) {
            throw SeminarService.conflict("Certificates can only be released for approved seminars.");
        }
        if (!s.hasEnded(Instant.now())) {
            throw SeminarService.conflict("Certificates can be released only after the seminar ends."); // FR-30
        }
        if (!templates.existsBySeminar_Id(seminarId)) {
            throw SeminarService.conflict("Upload a certificate template before releasing certificates.");
        }
        int already = certificates.findBySeminarWithUser(seminarId).size();
        List<Registration> eligible = registrations.findEligibleForCertificate(seminarId,
                RegistrationStatus.REGISTERED, CompletionStatus.COMPLETED);
        Instant now = Instant.now();
        List<Long> ids = new ArrayList<>();
        for (Registration r : eligible) {
            String code;
            do {
                code = codes.newCode();
            } while (certificates.existsByVerificationCode(code));
            ids.add(certificates.save(new Certificate(r, code, now)).getId());
        }
        if (s.getCertificatesReleasedAt() == null) s.setCertificatesReleasedAt(now);
        s.setStatus(SeminarStatus.COMPLETED);
        AfterCommit.run(() -> delivery.deliverAll(ids));
        String msg = ids.isEmpty()
                ? (already > 0 ? "All eligible participants already have certificates." : "No participants completed the seminar.")
                : ids.size() + " certificate(s) issued. They are being uploaded and emailed now." + deliveryWarning();
        return new ReleaseResponse(ids.size(), already, ids.size(), msg);
    }

    /**
     * ISS-01: tells the organizer up front which delivery step will be skipped. Participants can
     * always download the PDF from My Certificates, so nothing is lost.
     */
    private String deliveryWarning() {
        if (props.mailConfigured()) {
            return "";
        }
        return " Email sending is not set up on the server, so emails will be marked Failed until it is configured;"
                + " participants can still download their certificates from My Certificates.";
    }

    /**
     * ISS-01: after the organizer connects Google Drive, certificates that were skipped because
     * Drive was not connected are uploaded automatically.
     */
    @Transactional
    public int requeueDriveUploads(Long organizerId) {
        List<Long> ids = certificates.findByOrganizerAndDriveStatus(organizerId, DriveStatus.NOT_CONNECTED).stream()
                .filter(Certificate::requeueDriveUpload).map(Certificate::getId).toList();
        if (!ids.isEmpty()) {
            AfterCommit.run(() -> delivery.deliverAll(ids));
        }
        return ids.size();
    }

    @Transactional
    public ReleaseResponse retry(Long organizerId, Long seminarId) {
        seminarService.requireOwned(organizerId, seminarId);
        List<Long> ids = certificates.findBySeminarWithUser(seminarId).stream()
                .filter(Certificate::resetFailedForRetry).map(Certificate::getId).toList();
        AfterCommit.run(() -> delivery.deliverAll(ids));
        return new ReleaseResponse(0, 0, ids.size(),
                ids.isEmpty() ? "Nothing to retry." : "Retrying delivery of " + ids.size() + " certificate(s).");
    }

    // ---------- participant (FR-38 to FR-40) ----------

    @Transactional(readOnly = true)
    public List<CertificateResponse> myCertificates(Long userId) {
        return certificates.findByUser(userId).stream().map(c -> {
            String code = VerificationCodes.format(c.getVerificationCode());
            return new CertificateResponse(c.getId(), code, c.getHolderName(), c.getSeminarTitle(), c.getSeminarDate(),
                    c.getIssuingDepartment(), c.getIssuedAt(), c.getEmailStatus().name(), props.verifyUrl(code));
        }).toList();
    }

    @Transactional(readOnly = true)
    public byte[] myCertificatePdf(Long userId, Long certificateId) {
        Certificate c = certificates.findWithSeminar(certificateId)
                .filter(x -> x.getRegistration().getUser().getId().equals(userId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Certificate not found."));
        CertificateTemplate t = templates.findBySeminar_Id(c.getRegistration().getSeminar().getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "The certificate template is missing."));
        return CertificatePdf.render(t, c.getHolderName(), c.getSeminarTitle(), c.getSeminarDate(),
                c.getVerificationCode(), props.verifyUrl(VerificationCodes.format(c.getVerificationCode())));
    }

    // ---------- public verification (FR-41 to FR-45) ----------

    @Transactional(readOnly = true)
    public VerificationResponse verify(String input) {
        String code = VerificationCodes.normalize(input);
        return (code == null ? java.util.Optional.<Certificate>empty() : certificates.findByVerificationCode(code))
                .map(c -> new VerificationResponse(true, VerificationCodes.format(c.getVerificationCode()),
                        c.getHolderName(), c.getSeminarTitle(), c.getSeminarDate(), c.getIssuingDepartment(),
                        c.getIssuedAt()))
                .orElse(new VerificationResponse(false, null, null, null, null, null, null));
    }
}
