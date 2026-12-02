package edu.cit.sertipiko.repository;

import edu.cit.sertipiko.dto.TemplateResponse;
import edu.cit.sertipiko.entity.CertificateTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CertificateTemplateRepository extends JpaRepository<CertificateTemplate, Long> {

    Optional<CertificateTemplate> findBySeminar_Id(Long seminarId);

    boolean existsBySeminar_Id(Long seminarId);

    /** Layout only, without loading the image bytes. */
    @Query("select new edu.cit.sertipiko.dto.TemplateResponse(t.imageWidth, t.imageHeight, t.nameX, t.nameY, "
            + "t.fontSize, t.textColor, t.showDetails, t.uploadedAt) "
            + "from CertificateTemplate t where t.seminar.id = :seminarId")
    Optional<TemplateResponse> findLayout(@Param("seminarId") Long seminarId);

    @Query("select t.seminar.id from CertificateTemplate t where t.seminar.id in :ids")
    List<Long> findSeminarIdsWithTemplate(@Param("ids") Collection<Long> ids);
}
