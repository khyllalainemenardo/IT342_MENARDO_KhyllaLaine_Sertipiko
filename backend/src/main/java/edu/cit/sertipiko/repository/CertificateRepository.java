package edu.cit.sertipiko.repository;

import edu.cit.sertipiko.entity.Certificate;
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

    /** Rows of [seminarId, count] of issued certificates. */
    @Query("select c.registration.seminar.id, count(c) from Certificate c "
            + "where c.registration.seminar.id in :ids group by c.registration.seminar.id")
    List<Object[]> countBySeminarIds(@Param("ids") Collection<Long> ids);
}
