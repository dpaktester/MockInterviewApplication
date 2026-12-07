package com.nextroundprep.document.repository;

import com.nextroundprep.document.entity.JobDescription;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobDescriptionRepository extends JpaRepository<JobDescription, UUID> {

    @EntityGraph(attributePaths = {"skills", "skills.skill", "owner"})
    Optional<JobDescription> findDetailById(UUID id);

    /**
     * Everything the caller is entitled to list: their own descriptions, plus
     * any their organisation has chosen to share.
     *
     * <p>The organisation clause is written so that a null organisation can
     * never match another null — an account with no organisation would
     * otherwise see every shared description that also had none.
     */
    @Query(
            """
            SELECT jd FROM JobDescription jd
            WHERE jd.owner.id = :userId
               OR (jd.shared = TRUE
                   AND :organizationId IS NOT NULL
                   AND jd.organization.id = :organizationId)
            """)
    Page<JobDescription> findVisible(
            @Param("userId") UUID userId,
            @Param("organizationId") UUID organizationId,
            Pageable pageable);
}
