package edu.cit.sertipiko.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

import java.time.ZoneId;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String schoolDomain,
        String frontendUrl,
        String timezone,
        String corsAllowedOrigins,
        Admin admin,
        PasswordReset passwordReset,
        Mail mail,
        Attendance attendance,
        Google google,
        Recaptcha recaptcha
) {

    public record Admin(String email, String password, String fullName) {
    }

    public record PasswordReset(int expiryMinutes) {
    }

    public record Mail(String brevoApiKey, String fromEmail, String fromName) {
    }

    public record Attendance(Integer minCheckoutMinutes) {
    }

    public record Google(String clientId, String clientSecret, String redirectUri, String tokenEncryptionKey) {
    }

    public record Recaptcha(String siteKey, String secret) {
    }

    public String normalizedDomain() {
        return schoolDomain == null ? "" : schoolDomain.trim().toLowerCase();
    }

    public String normalizedFrontendUrl() {
        String url = frontendUrl == null || frontendUrl.isBlank() ? "http://localhost:5173" : frontendUrl.trim();
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    /** FRONTEND_URL plus the comma-separated CORS_ALLOWED_ORIGINS, without trailing slashes. */
    public java.util.List<String> allowedOrigins() {
        java.util.LinkedHashSet<String> origins = new java.util.LinkedHashSet<>();
        origins.add(normalizedFrontendUrl());
        if (StringUtils.hasText(corsAllowedOrigins)) {
            for (String o : corsAllowedOrigins.split(",")) {
                String t = o.trim();
                if (!t.isEmpty()) {
                    origins.add(t.endsWith("/") ? t.substring(0, t.length() - 1) : t);
                }
            }
        }
        return java.util.List.copyOf(origins);
    }

    public int resetExpiryMinutes() {
        return passwordReset == null || passwordReset.expiryMinutes() <= 0 ? 30 : passwordReset.expiryMinutes();
    }

    public ZoneId zone() {
        return StringUtils.hasText(timezone) ? ZoneId.of(timezone.trim()) : ZoneId.of("Asia/Manila");
    }

    public int minCheckoutMinutes() {
        Integer m = attendance == null ? null : attendance.minCheckoutMinutes();
        return m == null || m < 0 ? 1 : m;
    }

    public boolean mailConfigured() {
        return mail != null && StringUtils.hasText(mail.brevoApiKey()) && StringUtils.hasText(mail.fromEmail());
    }

    public boolean googleConfigured() {
        return google != null && StringUtils.hasText(google.clientId()) && StringUtils.hasText(google.clientSecret());
    }

    public String googleRedirectUri() {
        if (google != null && StringUtils.hasText(google.redirectUri())) {
            return google.redirectUri().trim();
        }
        return normalizedFrontendUrl() + "/api/organizer/drive/callback";
    }

    public boolean recaptchaEnabled() {
        return recaptcha != null && StringUtils.hasText(recaptcha.secret()) && StringUtils.hasText(recaptcha.siteKey());
    }

    public String verifyUrl(String displayCode) {
        return normalizedFrontendUrl() + "/verify/" + displayCode;
    }
}
