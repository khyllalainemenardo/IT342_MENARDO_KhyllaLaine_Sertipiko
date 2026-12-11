package edu.cit.sertipiko.client;

import edu.cit.sertipiko.config.AppProperties;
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
            throw new ExternalServiceException("Brevo rejected the email (HTTP " + ex.getStatusCode().value() + "): "
                    + shorten(ex.getResponseBodyAsString()), ex);
        } catch (Exception ex) {
            throw new ExternalServiceException("Could not reach Brevo: " + ex.getMessage(), ex);
        }
    }

    private static String shorten(String s) {
        if (s == null) {
            return "";
        }
        return s.length() > 200 ? s.substring(0, 200) : s;
    }
}
