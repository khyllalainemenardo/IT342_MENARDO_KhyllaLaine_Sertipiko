package edu.cit.sertipiko.repository;

import edu.cit.sertipiko.entity.Attendance;
import edu.cit.sertipiko.entity.CompletionStatus;
import edu.cit.sertipiko.entity.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByRegistration_Id(Long registrationId);

    List<Attendance> findByRegistration_Seminar_Id(Long seminarId);

    List<Attendance> findByRegistration_IdIn(Collection<Long> registrationIds);

    /** Rows of [seminarId, count] of attendance records (checked in) for active registrations. */
    @Query("select a.registration.seminar.id, count(a) from Attendance a "
            + "where a.registration.seminar.id in :ids and a.registration.status = :active "
            + "group by a.registration.seminar.id")
    List<Object[]> countCheckedInBySeminarIds(@Param("ids") Collection<Long> ids,
                                              @Param("active") RegistrationStatus active);

    /** Rows of [seminarId, count] of attendance records with the given completion status. */
    @Query("select a.registration.seminar.id, count(a) from Attendance a "
            + "where a.registration.seminar.id in :ids and a.registration.status = :active "
            + "and a.completionStatus = :status group by a.registration.seminar.id")
    List<Object[]> countByStatusForSeminarIds(@Param("ids") Collection<Long> ids,
                                              @Param("active") RegistrationStatus active,
                                              @Param("status") CompletionStatus status);
}
