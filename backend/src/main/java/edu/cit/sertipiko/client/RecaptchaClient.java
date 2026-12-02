package edu.cit.sertipiko.client;

import edu.cit.sertipiko.config.AppProperties;
import edu.cit.sertipiko.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Google reCAPTCHA v2 server-side check, used on registration, login, and public certificate
 * verification. Disabled when RECAPTCHA_SITE_KEY / RECAPTCHA_SECRET are not set.
 */
@Component
public class RecaptchaClient {

    private static final Logger log = LoggerFactory.getLogger(RecaptchaClient.class);
    private static final String VERIFY_URL = "https://www.google.com/recaptcha/api/siteverify";

    private final AppProperties appProperties;
    private final RestClient restClient;

    public RecaptchaClient(AppProperties appProperties, RestClient.Builder builder) {
        this.appProperties = appProperties;
        this.restClient = builder.clone().build();
    }

    public boolean isEnabled() {
        return appProperties.recaptchaEnabled();
    }

    public String siteKey() {
        return isEnabled() ? appProperties.recaptcha().siteKey().trim() : null;
    }

    public void verify(String token, String remoteIp) {
        if (!isEnabled()) {
            return;
        }
        if (!StringUtils.hasText(token) || token.length() > 4096) {
            throw ApiException.field("recaptcha", "Please confirm that you are not a robot.");
        }
        Map<?, ?> res;
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("secret", appProperties.recaptcha().secret().trim());
            form.add("response", token);
            if (StringUtils.hasText(remoteIp)) {
                form.add("remoteip", remoteIp);
            }
            res = restClient.post().uri(VERIFY_URL)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
        } catch (Exception ex) {
            log.error("reCAPTCHA verification unavailable: {}", ex.getMessage());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "We could not check the reCAPTCHA right now. Please try again in a moment.");
        }
        if (res == null || !Boolean.TRUE.equals(res.get("success"))) {
            throw ApiException.field("recaptcha", "The reCAPTCHA check failed or expired. Please try again.");
        }
    }
}
