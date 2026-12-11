package edu.cit.sertipiko.security;

import edu.cit.sertipiko.entity.RateLimitCounter;
import edu.cit.sertipiko.repository.RateLimitCounterRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Function;

/**
 * Database-backed fixed-window counters for login lockouts and rate limits (ISS-02), so a
 * restart no longer clears them. Each call runs in its own transaction: a failed login must be
 * counted even though the login request itself fails and rolls back.
 */
@Service
public class PersistentRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(PersistentRateLimiter.class);

    private final RateLimitCounterRepository counters;
    private final TransactionTemplate tx;

    public PersistentRateLimiter(RateLimitCounterRepository counters, PlatformTransactionManager txManager) {
        this.counters = counters;
        this.tx = new TransactionTemplate(txManager);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Counts one request; returns false (and does not count it) when the limit is reached. */
    public boolean tryAcquire(String key, int max, Duration window) {
        return withCounter(key, c -> {
            Instant now = Instant.now();
            c.rollIfExpired(now, window);
            if (c.getHits() >= max) {
                return false;
            }
            c.hit(now);
            return true;
        });
    }

    /** Counts one failure; after {@code max} failures in the window the key is locked for {@code lock}. */
    public void recordFailure(String key, int max, Duration window, Duration lock) {
        withCounter(key, c -> {
            Instant now = Instant.now();
            c.rollIfExpired(now, window);
            c.hit(now);
            if (c.getHits() >= max) {
                c.lockUntil(now.plus(lock));
            }
            return null;
        });
    }

    /** When the key is locked, the time the lock ends. */
    public Optional<Instant> lockedUntil(String key) {
        Instant now = Instant.now();
        return Optional.ofNullable(tx.execute(s -> counters.findById(key)
                .filter(c -> c.isLocked(now))
                .map(RateLimitCounter::getLockedUntil)
                .orElse(null)));
    }

    public void reset(String key) {
        tx.executeWithoutResult(s -> counters.findById(key).ifPresent(counters::delete));
    }

    /** Removes counters nobody has touched for a day. */
    @Scheduled(fixedDelay = 3_600_000, initialDelay = 600_000)
    public void purgeStale() {
        Instant now = Instant.now();
        Integer removed = tx.execute(s -> counters.deleteStale(now.minus(Duration.ofDays(1)), now));
        if (removed != null && removed > 0) {
            log.debug("Removed {} stale rate limit counter(s)", removed);
        }
    }

    private <T> T withCounter(String key, Function<RateLimitCounter, T> action) {
        try {
            return tx.execute(s -> action.apply(load(key)));
        } catch (DataIntegrityViolationException race) {
            // Another request created the row first; the second attempt finds and locks it.
            return tx.execute(s -> action.apply(load(key)));
        }
    }

    private RateLimitCounter load(String key) {
        return counters.findForUpdate(key)
                .orElseGet(() -> counters.saveAndFlush(new RateLimitCounter(key, Instant.now())));
    }
}
