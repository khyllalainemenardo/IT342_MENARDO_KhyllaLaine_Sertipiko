package edu.cit.sertipiko.repository;

import edu.cit.sertipiko.entity.RateLimitCounter;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface RateLimitCounterRepository extends JpaRepository<RateLimitCounter, String> {

    /** Row lock so two requests for the same key cannot both pass the limit. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from RateLimitCounter c where c.key = :key")
    Optional<RateLimitCounter> findForUpdate(@Param("key") String key);

    @Modifying
    @Query("delete from RateLimitCounter c where c.updatedAt < :before "
            + "and (c.lockedUntil is null or c.lockedUntil < :now)")
    int deleteStale(@Param("before") Instant before, @Param("now") Instant now);
}
