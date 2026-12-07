package com.nextroundprep.catalog.repository;

import com.nextroundprep.catalog.entity.JobRole;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface JobRoleRepository extends JpaRepository<JobRole, UUID> {

    Optional<JobRole> findByCode(String code);

    boolean existsByCode(String code);

    @Query("select count(r) > 0 from JobRole r where r.code = :code and r.id <> :excludedId")
    boolean existsByCodeAndIdNot(@Param("code") String code, @Param("excludedId") UUID excludedId);

    boolean existsByJobFamilyId(UUID jobFamilyId);

    /** The family is fetched because every response renders its name. */
    @EntityGraph(attributePaths = "jobFamily")
    @Query(
            """
            select r from JobRole r
            where (:familyId is null or r.jobFamily.id = :familyId)
              and (:activeOnly = false or r.active = true)
            """)
    Page<JobRole> search(
            @Param("familyId") UUID familyId,
            @Param("activeOnly") boolean activeOnly,
            Pageable pageable);

    /**
     * Keep the text parameter out of the no-search query. PostgreSQL cannot
     * infer a type for a null parameter passed to {@code lower()}, and JDBC
     * otherwise binds it as bytea.
     */
    @EntityGraph(attributePaths = "jobFamily")
    @Query(
            """
            select r from JobRole r
            where (:familyId is null or r.jobFamily.id = :familyId)
              and (:activeOnly = false or r.active = true)
              and (lower(r.title) like lower(concat('%', :search, '%'))
                   or lower(r.code) like lower(concat('%', :search, '%')))
            """)
    Page<JobRole> searchByText(
            @Param("familyId") UUID familyId,
            @Param("activeOnly") boolean activeOnly,
            @Param("search") String search,
            Pageable pageable);

    @EntityGraph(attributePaths = "jobFamily")
    @Query("select r from JobRole r where r.id = :id")
    Optional<JobRole> findByIdWithFamily(@Param("id") UUID id);

    @EntityGraph(attributePaths = "jobFamily")
    @Query("select r from JobRole r where r.active = true order by r.displayOrder, r.title")
    List<JobRole> findActiveOrdered();
}
