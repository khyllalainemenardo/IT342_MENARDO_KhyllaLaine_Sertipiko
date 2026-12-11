package edu.cit.sertipiko.repository;

import edu.cit.sertipiko.entity.Certificate;
import edu.cit.sertipiko.entity.DriveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {

    Optional<Certificate> findByVerificationCode(String verificationCode);

    boolean existsByVerificationCode(String verificationCode);

    @Query("select c from Certificate c join fetch c.registration r join fetch r.user where r.seminar.id = :seminarId")
    List<Certificate> findBySeminarWithUser(@Param("seminarId") Long seminarId);

    @Query("select c from Certificate c join fetch c.registration r where r.user.id = :userId order by c.issuedAt desc")
    List<Certificate> findByUser(@Param("userId") Long userId);

    @Query("select c from Certificate c join fetch c.registration r join fetch r.seminar where c.id = :id")
    Optional<Certificate> findWithSeminar(@Param("id") Long id);

    /** Certificates of this organizer's seminars that are in the given Drive status. */
    @Query("select c from Certificate c join c.registration r join r.seminar s "
            + "where s.organizer.id = :organizerId and c.driveStatus = :status")
    List<Certificate> findByOrganizerAndDriveStatus(@Param("organizerId") Long organizerId,
                                                    @Param("status") DriveStatus status);

    /** Certificates issued before {@code before} whose email or Drive step is still pending. */
    @Query("select c.id from Certificate c where c.issuedAt < :before and "
            + "(c.emailStatus = edu.cit.sertipiko.entity.EmailStatus.PENDING "
            + "or c.driveStatus = edu.cit.sertipiko.entity.DriveStatus.PENDING)")
    List<Long> findIdsPendingSince(@Param("before") java.time.Instant before);

    /** Rows of [seminarId, count] of issued certificates. */
    @Query("select c.registration.seminar.id, count(c) from Certificate c "
            + "where c.registration.seminar.id in :ids group by c.registration.seminar.id")
    List<Object[]> countBySeminarIds(@Param("ids") Collection<Long> ids);
}
