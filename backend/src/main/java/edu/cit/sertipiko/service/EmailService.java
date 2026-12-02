package edu.cit.sertipiko.service;

import edu.cit.sertipiko.client.BrevoEmailClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.util.List;

/** All outgoing email goes through Brevo (SRS external integration). */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final BrevoEmailClient brevo;

    public EmailService(BrevoEmailClient brevo) {
        this.brevo = brevo;
    }

    @Async
    public void sendPasswordReset(String toEmail, String toName, String resetLink, int expiryMinutes) {
        if (!brevo.isConfigured()) {
            log.warn("Brevo is not configured. Password reset link for {}: {}", toEmail, resetLink);
            return;
        }
        notify(toEmail, toName, "Reset your Sertipiko password",
                "We received a request to reset your Sertipiko password. Open this link to choose a new one: "
                        + resetLink + "\nThe link expires in " + expiryMinutes
                        + " minutes and works once. If you did not ask for this, ignore this email.");
    }

    /** Best-effort notice (registration confirmation, cancellation). Failures are only logged. */
    @Async
    public void notify(String toEmail, String toName, String subject, String message) {
        if (!brevo.isConfigured()) {
            log.info("Brevo not configured; skipped \"{}\" email to {}", subject, toEmail);
            return;
        }
        try {
            brevo.send(toEmail, toName, subject, html(toName, message), "Hi " + toName + ",\n\n" + message, null);
        } catch (Exception ex) {
            log.error("Failed to send \"{}\" to {}: {}", subject, toEmail, ex.getMessage());
        }
    }

    /** Sends the certificate PDF; throws so the caller can record the failure (FR-36). */
    public void sendCertificate(String toEmail, String toName, String seminarTitle, String verifyUrl, byte[] pdf) {
        String message = "Congratulations on completing \"" + seminarTitle + "\". Your e-certificate is attached.\n"
                + "Anyone can confirm it is genuine at " + verifyUrl;
        brevo.send(toEmail, toName, "Your certificate: " + seminarTitle, html(toName, message),
                "Hi " + toName + ",\n\n" + message,
                List.of(new BrevoEmailClient.Attachment("Certificate.pdf", pdf)));
    }

    private static String html(String name, String message) {
        String body = HtmlUtils.htmlEscape(message).replace("\n", "<br>")
                .replaceAll("(https?://[^\\s<]+)", "<a href=\"$1\">$1</a>");
        return "<p>Hi " + HtmlUtils.htmlEscape(name) + ",</p><p>" + body + "</p><p>- Sertipiko</p>";
    }
}
