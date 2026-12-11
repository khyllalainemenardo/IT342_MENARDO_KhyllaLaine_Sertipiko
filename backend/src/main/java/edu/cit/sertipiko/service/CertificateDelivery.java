package edu.cit.sertipiko.service;

import edu.cit.sertipiko.client.ExternalServiceException;
import edu.cit.sertipiko.config.AppProperties;
import edu.cit.sertipiko.entity.Certificate;
import edu.cit.sertipiko.entity.DriveStatus;
import edu.cit.sertipiko.entity.EmailStatus;
import edu.cit.sertipiko.entity.Seminar;
import edu.cit.sertipiko.entity.User;
import edu.cit.sertipiko.repository.CertificateRepository;
import edu.cit.sertipiko.repository.CertificateTemplateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Background delivery of issued certificates: upload to Drive (FR-37) and email via Brevo (FR-35, FR-36). */
@Service
public class CertificateDelivery {

    private static final Logger log = LoggerFactory.getLogger(CertificateDelivery.class);

    private record Job(String email, String name, String title, Long seminarId, Long organizerId,
                       DriveStatus drive, EmailStatus mail, byte[] pdf, String verifyUrl) {
    }

    private final CertificateRepository certificates;
    private final CertificateTemplateRepository templates;
    private final DriveService driveService;
    private final EmailService email;
    private final AppProperties props;
    private final TransactionTemplate tx;
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();

    public CertificateDelivery(CertificateRepository certificates, CertificateTemplateRepository templates,
                               DriveService driveService, EmailService email, AppProperties props,
                               TransactionTemplate tx) {
        this.certificates = certificates;
        this.templates = templates;
        this.driveService = driveService;
        this.email = email;
        this.props = props;
        this.tx = tx;
    }

    @Async
    public void deliverAll(List<Long> ids) {
        for (Long id : ids) {
            if (!inFlight.add(id)) {
                continue; // already being delivered by another run
            }
            try {
                deliver(id);
            } catch (Exception e) {
                log.error("Certificate {} delivery failed: {}", id, e.getMessage());
            } finally {
                inFlight.remove(id);
            }
        }
    }

    /**
     * Picks up certificates still PENDING long after they were issued, for example when the
     * backend restarted in the middle of a delivery run.
     */
    @Scheduled(fixedDelay = 600_000, initialDelay = 120_000)
    public void resumeStuckDeliveries() {
        List<Long> ids = certificates.findIdsPendingSince(Instant.now().minusSeconds(600));
        if (!ids.isEmpty()) {
            log.info("Resuming delivery of {} pending certificate(s)", ids.size());
            deliverAll(ids);
        }
    }

    private void deliver(Long id) {
        Job job = tx.execute(s -> {
            Certificate c = certificates.findWithSeminar(id).orElse(null);
            if (c == null) return null;
            Seminar sem = c.getRegistration().getSeminar();
            User u = c.getRegistration().getUser();
            String url = props.verifyUrl(VerificationCodes.format(c.getVerificationCode()));
            byte[] pdf = templates.findBySeminar_Id(sem.getId())
                    .map(t -> CertificatePdf.render(t, c.getHolderName(), c.getSeminarTitle(), c.getSeminarDate(),
                            c.getVerificationCode(), url))
                    .orElseThrow(() -> new IllegalStateException("Template missing"));
            return new Job(u.getEmail(), u.getFullName(), sem.getTitle(), sem.getId(), sem.getOrganizer().getId(),
                    c.getDriveStatus(), c.getEmailStatus(), pdf, url);
        });
        if (job == null) return;

        String fileId = null;
        DriveStatus drive = null;
        String driveError = null;
        if (job.drive() == DriveStatus.PENDING) {
            try {
                fileId = driveService.upload(job.organizerId(), job.seminarId(), job.title(),
                        job.name() + " - Certificate.pdf", job.pdf());
                drive = fileId == null ? DriveStatus.NOT_CONNECTED : DriveStatus.UPLOADED;
            } catch (ExternalServiceException e) {
                drive = DriveStatus.FAILED;
                driveError = e.getMessage();
                log.warn("Certificate {} Drive upload failed: {}", id, e.getMessage());
            } catch (RuntimeException e) {
                drive = DriveStatus.FAILED;
                driveError = "Upload to Google Drive failed. Click Retry failed deliveries.";
                log.error("Certificate {} Drive upload failed unexpectedly", id, e);
            }
        }
        String mailError = null;
        boolean sent = false;
        if (job.mail() == EmailStatus.PENDING) {
            try {
                email.sendCertificate(job.email(), job.name(), job.title(), job.verifyUrl(), job.pdf());
                sent = true;
            } catch (ExternalServiceException e) {
                mailError = e.getMessage();
                log.warn("Certificate {} email failed: {}", id, e.getMessage());
            } catch (RuntimeException e) {
                mailError = "Sending the email failed. Click Retry failed deliveries.";
                log.error("Certificate {} email failed unexpectedly", id, e);
            }
        }

        final String fFileId = fileId, fDriveError = driveError, fMailError = mailError;
        final DriveStatus fDrive = drive;
        final boolean fSent = sent;
        tx.executeWithoutResult(s -> certificates.findById(id).ifPresent(c -> {
            if (fDrive == DriveStatus.UPLOADED) c.markUploaded(fFileId);
            else if (fDrive != null) c.markDrive(fDrive, fDriveError);
            if (job.mail() == EmailStatus.PENDING) {
                if (fSent) c.markEmailSent(Instant.now());
                else c.markEmailFailed(fMailError);
            }
        }));
    }
}
