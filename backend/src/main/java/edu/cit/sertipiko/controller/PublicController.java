package edu.cit.sertipiko.controller;

import edu.cit.sertipiko.client.RecaptchaClient;
import edu.cit.sertipiko.config.AppProperties;
import edu.cit.sertipiko.dto.PublicConfigResponse;
import edu.cit.sertipiko.dto.VerificationResponse;
import edu.cit.sertipiko.dto.VerifyRequest;
import edu.cit.sertipiko.exception.ApiException;
import edu.cit.sertipiko.security.PersistentRateLimiter;
import edu.cit.sertipiko.service.CertificateService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

/** Endpoints that work without signing in. */
@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final CertificateService certificates;
    private final RecaptchaClient recaptcha;
    private final AppProperties props;
    private static final int VERIFY_LIMIT = 20;
    private static final Duration VERIFY_WINDOW = Duration.ofMinutes(10);

    private final PersistentRateLimiter limiter;

    public PublicController(CertificateService certificates, RecaptchaClient recaptcha, AppProperties props,
                            PersistentRateLimiter limiter) {
        this.certificates = certificates;
        this.recaptcha = recaptcha;
        this.props = props;
        this.limiter = limiter;
    }

    @GetMapping("/config")
    public PublicConfigResponse config() {
        return new PublicConfigResponse(recaptcha.siteKey(), props.normalizedDomain());
    }

    /** FR-41 to FR-45: anyone can check a code; rate-limited and protected by reCAPTCHA. */
    @PostMapping("/verify")
    public VerificationResponse verify(@Valid @RequestBody VerifyRequest req, HttpServletRequest http) {
        if (!limiter.tryAcquire("verify:" + http.getRemoteAddr(), VERIFY_LIMIT, VERIFY_WINDOW)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many verification attempts. Try again in a few minutes.");
        }
        recaptcha.verify(req.recaptchaToken(), http.getRemoteAddr());
        return certificates.verify(req.code());
    }
}
