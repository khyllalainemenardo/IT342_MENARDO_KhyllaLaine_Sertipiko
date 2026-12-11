package edu.cit.sertipiko.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;

/** One fixed-window counter for a login lockout or rate limit (ISS-02). */
@Entity
@Table(name = "rate_limit_counters")
public class RateLimitCounter {

    @Id
    @Column(name = "counter_key", length = 300, nullable = false)
    private String key;

    @Column(name = "window_start", nullable = false)
    private Instant windowStart;

    @Column(name = "hits", nullable = false)
    private int hits;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RateLimitCounter() {
    }

    public RateLimitCounter(String key, Instant now) {
        this.key = key;
        restart(now);
    }

    /** Starts a new window when the old one has ended or an old lock has expired. */
    public void rollIfExpired(Instant now, Duration window) {
        boolean lockExpired = lockedUntil != null && !now.isBefore(lockedUntil);
        if (lockExpired || (lockedUntil == null && !now.isBefore(windowStart.plus(window)))) {
            restart(now);
        }
    }

    public void hit(Instant now) {
        hits++;
        updatedAt = now;
    }

    public void lockUntil(Instant until) {
        lockedUntil = until;
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    private void restart(Instant now) {
        windowStart = now;
        hits = 0;
        lockedUntil = null;
        updatedAt = now;
    }

    public String getKey() {
        return key;
    }

    public int getHits() {
        return hits;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }
}
