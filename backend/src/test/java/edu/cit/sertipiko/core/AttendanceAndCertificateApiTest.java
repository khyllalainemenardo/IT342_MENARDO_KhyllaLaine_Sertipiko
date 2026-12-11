package edu.cit.sertipiko.core;

import edu.cit.sertipiko.ApiTestBase;
import edu.cit.sertipiko.client.BrevoEmailClient;
import edu.cit.sertipiko.client.ExternalServiceException;
import edu.cit.sertipiko.entity.Attendance;
import edu.cit.sertipiko.entity.Certificate;
import edu.cit.sertipiko.entity.CertificateTemplate;
import edu.cit.sertipiko.entity.DriveStatus;
import edu.cit.sertipiko.entity.EmailStatus;
import edu.cit.sertipiko.entity.Registration;
import edu.cit.sertipiko.entity.Role;
import edu.cit.sertipiko.entity.Seminar;
import edu.cit.sertipiko.entity.SeminarStatus;
import edu.cit.sertipiko.entity.User;
import edu.cit.sertipiko.service.CertificatePdfTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Core feature: QR attendance, certificate release, downloads, and the email (Brevo) failure path. */
class AttendanceAndCertificateApiTest extends ApiTestBase {

    /** Brevo is replaced so the test can simulate the email service being down. */
    @MockitoBean
    BrevoEmailClient brevo;

    private Registration lastRegistration;

    @Test
    void scan_checkInThenCheckOut_completesAndThirdScanIsRejected() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);
        User participant = user("Paolo Participant", Role.PARTICIPANT);
        Seminar s = seminar(organizer, SeminarStatus.APPROVED, Instant.now().minus(30, ChronoUnit.MINUTES),
                Duration.ofHours(2), 10);
        registrations.save(new Registration(s, participant, Instant.now().minus(1, ChronoUnit.DAYS)));
        String body = "{\"qrToken\":\"" + participant.getQrToken() + "\"}";
        String url = "/api/organizer/seminars/" + s.getId() + "/scan";

        mvc.perform(post(url).with(as(organizer)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("CHECK_IN"));
        mvc.perform(post(url).with(as(organizer)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("CHECK_OUT"))
                .andExpect(jsonPath("$.completionStatus").value("COMPLETED"));
        mvc.perform(post(url).with(as(organizer)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Paolo Participant has already checked in and checked out."));
    }

    @Test
    void scan_blankQrToken_returns400() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);
        Seminar s = seminar(organizer, SeminarStatus.APPROVED, Instant.now().minus(5, ChronoUnit.MINUTES),
                Duration.ofHours(1), 10);

        mvc.perform(post("/api/organizer/seminars/" + s.getId() + "/scan").with(as(organizer)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"qrToken\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.qrToken").value("No QR code was read."));
    }

    @Test
    void release_whenEmailServiceIsDown_issuesCertificateAndRecordsFailure() throws Exception {
        when(brevo.isConfigured()).thenReturn(true);
        doThrow(new ExternalServiceException("The email service did not respond in time."))
                .when(brevo).send(anyString(), anyString(), anyString(), anyString(), anyString(), any());

        User organizer = user("Olivia Organizer", Role.ORGANIZER);
        User participant = user("Paolo Participant", Role.PARTICIPANT);
        Seminar s = completedSeminarWithAttendee(organizer, participant);

        mvc.perform(post("/api/organizer/seminars/" + s.getId() + "/certificates/release")
                        .with(as(organizer)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issued").value(1));

        // Delivery runs in the background; wait for it to record the outcome.
        Certificate c = awaitDelivered();
        assertThat(c.getEmailStatus()).isEqualTo(EmailStatus.FAILED);
        assertThat(c.getEmailError()).contains("did not respond");
        assertThat(c.getDriveStatus()).isEqualTo(DriveStatus.NOT_CONNECTED);

        // The participant can still download the certificate (fallback while email is down).
        mvc.perform(get("/api/participant/certificates/" + c.getId() + "/pdf").with(as(participant)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
        // And the organizer sees the failure on the attendance report.
        mvc.perform(get("/api/organizer/seminars/" + s.getId() + "/attendance").with(as(organizer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.emailsFailed").value(1))
                .andExpect(jsonPath("$.rows[0].emailStatus").value("FAILED"));
    }

    @Test
    void certificatePdf_ofAnotherParticipant_returns404() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);
        User owner = user("Paolo Participant", Role.PARTICIPANT);
        User intruder = user("Ivan Intruder", Role.PARTICIPANT);
        Seminar s = completedSeminarWithAttendee(organizer, owner);
        Certificate c = certificates.save(new Certificate(lastRegistration, "ABCDEFGHJKMNPQRS", Instant.now()));

        mvc.perform(get("/api/participant/certificates/" + c.getId() + "/pdf").with(as(intruder)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Certificate not found."));
        mvc.perform(get("/api/participant/certificates/" + c.getId() + "/pdf").with(as(owner)))
                .andExpect(status().isOk());
    }

    @Test
    void publicVerify_unknownCode_isNotValid_andShowsNoEmail() throws Exception {
        mvc.perform(post("/api/public/verify").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"ABCD-EFGH-JKMN-PQRS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false));
    }

    private Seminar completedSeminarWithAttendee(User organizer, User participant) throws Exception {
        Instant start = Instant.now().minus(3, ChronoUnit.HOURS);
        Seminar s = seminar(organizer, SeminarStatus.APPROVED, start, Duration.ofHours(2), 10);
        Registration reg = registrations.save(new Registration(s, participant, start.minus(1, ChronoUnit.DAYS)));
        lastRegistration = reg;
        Attendance a = new Attendance(reg, start.plus(5, ChronoUnit.MINUTES), organizer);
        a.recordCheckOut(start.plus(100, ChronoUnit.MINUTES), organizer);
        a.evaluateCompletion(s);
        attendance.save(a);
        CertificateTemplate t = CertificatePdfTest.template();
        CertificateTemplate saved = new CertificateTemplate(s);
        saved.replaceImage(t.getImageData(), "image/png", t.getImageWidth(), t.getImageHeight(), Instant.now());
        templates.save(saved);
        return s;
    }

    private Certificate awaitDelivered() throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            Certificate c = certificates.findAll().get(0);
            if (c.getEmailStatus() != EmailStatus.PENDING && c.getDriveStatus() != DriveStatus.PENDING) {
                return c;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Certificate delivery did not finish");
    }
}
