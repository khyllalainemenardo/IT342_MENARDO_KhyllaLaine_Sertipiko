package edu.cit.sertipiko.security;

import edu.cit.sertipiko.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/**
 * Locks an email (or a password-change attempt key) for 15 minutes after 5 failures within
 * 15 minutes. Stored in the database, so a restart does not clear a lock (ISS-02).
 */
@Service
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final Duration LOCK = Duration.ofMinutes(15);
    private static final String PREFIX = "login:";

    private final PersistentRateLimiter limiter;

    public LoginAttemptService(PersistentRateLimiter limiter) {
        this.limiter = limiter;
    }

    public void checkAllowed(String key) {
        limiter.lockedUntil(PREFIX + key).ifPresent(until -> {
            long minutes = Math.max(1, Duration.between(Instant.now(), until).toMinutes() + 1);
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many sign-in attempts. Please try again in " + minutes + " minute(s).");
        });
    }

    public void recordFailure(String key) {
        limiter.recordFailure(PREFIX + key, MAX_FAILURES, WINDOW, LOCK);
    }

    public void reset(String key) {
        limiter.reset(PREFIX + key);
    }
}
