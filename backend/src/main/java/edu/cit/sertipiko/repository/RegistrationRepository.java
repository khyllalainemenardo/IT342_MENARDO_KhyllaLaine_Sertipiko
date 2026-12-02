package edu.cit.sertipiko.repository;

import edu.cit.sertipiko.entity.CompletionStatus;
import edu.cit.sertipiko.entity.Registration;
import edu.cit.sertipiko.entity.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {

    Optional<Registration> findBySeminar_IdAndUser_Id(Long seminarId, Long userId);

    long countBySeminar_IdAndStatus(Long seminarId, RegistrationStatus status);

    /** Returns rows of [seminarId, count] for registrations with the given status. */
    @Query("select r.seminar.id, count(r) from Registration r "
            + "where r.seminar.id in :ids and r.status = :status group by r.seminar.id")
    List<Object[]> countBySeminarIds(@Param("ids") Collection<Long> ids,
                                     @Param("status") RegistrationStatus status);

    @Query("select r from Registration r join fetch r.user u "
            + "where r.seminar.id = :seminarId and r.status = :status order by u.fullName")
    List<Registration> findBySeminarWithUser(@Param("seminarId") Long seminarId,
                                             @Param("status") RegistrationStatus status);

    @Query("select r from Registration r join fetch r.seminar s join fetch s.organizer "
            + "where r.user.id = :userId order by s.startTime desc")
    List<Registration> findByUserWithSeminar(@Param("userId") Long userId);

    /** Active registrations with a COMPLETED attendance record and no certificate yet (FR-31, FR-34). */
    @Query("select r from Registration r join fetch r.user "
            + "where r.seminar.id = :seminarId and r.status = :active "
            + "and exists (select a.id from Attendance a where a.registration = r and a.completionStatus = :completed) "
            + "and not exists (select c.id from Certificate c where c.registration = r)")
    List<Registration> findEligibleForCertificate(@Param("seminarId") Long seminarId,
                                                  @Param("active") RegistrationStatus active,
                                                  @Param("completed") CompletionStatus completed);
}
