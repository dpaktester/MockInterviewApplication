package com.nextroundprep.catalog.repository;

import com.nextroundprep.catalog.entity.JobFamily;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface JobFamilyRepository extends JpaRepository<JobFamily, UUID> {

    Optional<JobFamily> findByCode(String code);

    boolean existsByCode(String code);

    @Query("select count(f) > 0 from JobFamily f where f.code = :code and f.id <> :excludedId")
    boolean existsByCodeAndIdNot(@Param("code") String code, @Param("excludedId") UUID excludedId);

    /**
     * Picker feed. Ordered by the administrator-controlled display order first
     * so curated ordering survives, with name as a stable tie-break — without
     * it, rows sharing an order come back in whatever order the database
     * happens to produce and the list reshuffles between requests.
     */
    @Query("select f from JobFamily f where (:activeOnly = false or f.active = true) order by f.displayOrder, f.name")
    List<JobFamily> findAllOrdered(@Param("activeOnly") boolean activeOnly);
}
