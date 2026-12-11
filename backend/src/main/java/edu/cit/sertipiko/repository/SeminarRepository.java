package edu.cit.sertipiko.repository;

import edu.cit.sertipiko.entity.Seminar;
import edu.cit.sertipiko.entity.SeminarStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SeminarRepository extends JpaRepository<Seminar, Long> {

    /** Row lock used while registering, so two people cannot take the last seat at once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Seminar s where s.id = :id")
    Optional<Seminar> findByIdForUpdate(@Param("id") Long id);

    @Query("select s from Seminar s join fetch s.organizer where s.id = :id")
    Optional<Seminar> findWithOrganizer(@Param("id") Long id);


    @Query("select s from Seminar s join fetch s.organizer where s.status = :status and s.startTime > :now order by s.startTime")
    List<Seminar> findUpcoming(@Param("status") SeminarStatus status, @Param("now") Instant now);



    @Query("select s from Seminar s join fetch s.organizer where s.status in :statuses "
            + "and s.startTime >= :from and s.startTime < :to order by s.startTime")
    List<Seminar> findInRange(@Param("statuses") Collection<SeminarStatus> statuses,
                              @Param("from") Instant from,
                              @Param("to") Instant to);

    @Query(value = "select s from Seminar s join fetch s.organizer "
            + "where s.organizer.id = :organizerId and (:status is null or s.status = :status)",
            countQuery = "select count(s) from Seminar s "
                    + "where s.organizer.id = :organizerId and (:status is null or s.status = :status)")
    Page<Seminar> pageByOrganizer(@Param("organizerId") Long organizerId, @Param("status") SeminarStatus status,
                                  Pageable pageable);

    @Query(value = "select s from Seminar s join fetch s.organizer where (:status is null or s.status = :status)",
            countQuery = "select count(s) from Seminar s where (:status is null or s.status = :status)")
    Page<Seminar> pageForAdmin(@Param("status") SeminarStatus status, Pageable pageable);

    long countByStatus(SeminarStatus status);

    long countByOrganizer_Id(Long organizerId);
}
