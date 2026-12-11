package edu.cit.sertipiko.client;

import edu.cit.sertipiko.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Brevo transactional email API (POST /v3/smtp/email). */
@Component
public class BrevoEmailClient {

    private static final Logger log = LoggerFactory.getLogger(BrevoEmailClient.class);

    public record Attachment(String name, byte[] content) {
    }

    private final AppProperties appProperties;
    private final RestClient restClient;

    public BrevoEmailClient(AppProperties appProperties, RestClient.Builder builder) {
        this.appProperties = appProperties;
        this.restClient = builder.clone().baseUrl("https://api.brevo.com/v3").build();
    }

    public boolean isConfigured() {
        return appProperties.mailConfigured();
    }

    /** Sends one email; throws {@link ExternalServiceException} if Brevo is not configured or rejects it. */
    public void send(String toEmail, String toName, String subject, String html, String text,
                     List<Attachment> attachments) {
        if (!isConfigured()) {
            throw new ExternalServiceException("Email sending is not set up on the server yet. Ask the administrator to configure it, then click Retry failed deliveries.");
        }
        AppProperties.Mail mail = appProperties.mail();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sender", Map.of(
                "name", StringUtils.hasText(mail.fromName()) ? mail.fromName() : "Sertipiko",
                "email", mail.fromEmail()));
        body.put("to", List.of(Map.of("email", toEmail, "name", toName)));
        body.put("subject", subject);
        body.put("htmlContent", html);
        body.put("textContent", text);
        if (attachments != null && !attachments.isEmpty()) {
            List<Map<String, String>> list = new ArrayList<>();
            for (Attachment a : attachments) {
                list.add(Map.of("name", a.name(), "content", Base64.getEncoder().encodeToString(a.content())));
            }
            body.put("attachment", list);
        }

        try {
            restClient.post()
                    .uri("/smtp/email")
                    .header("api-key", mail.brevoApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            log.warn("Brevo rejected email to {} (HTTP {}): {}", toEmail, ex.getStatusCode().value(),
                    shorten(ex.getResponseBodyAsString()));
            throw new ExternalServiceException("The email service rejected the message (HTTP "
                    + ex.getStatusCode().value() + "). Try again later.", ex);
        } catch (Exception ex) {
            log.warn("Brevo unreachable for email to {}: {}", toEmail, ex.toString());
            throw new ExternalServiceException(
                    "The email service did not respond in time. Click Retry failed deliveries later.", ex);
        }
    }

    private static String shorten(String s) {
        if (s == null) {
            return "";
        }
        return s.length() > 200 ? s.substring(0, 200) : s;
    }
}
