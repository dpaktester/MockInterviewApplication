package com.nextroundprep.catalog.repository;

import com.nextroundprep.catalog.entity.SkillCategory;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface SkillCategoryRepository extends JpaRepository<SkillCategory, UUID> {

    Optional<SkillCategory> findByCode(String code);

    boolean existsByCode(String code);

    @Query("select count(c) > 0 from SkillCategory c where c.code = :code and c.id <> :excludedId")
    boolean existsByCodeAndIdNot(@Param("code") String code, @Param("excludedId") UUID excludedId);

    @Query(
            "select c from SkillCategory c where (:activeOnly = false or c.active = true)"
                    + " order by c.displayOrder, c.name")
    List<SkillCategory> findAllOrdered(@Param("activeOnly") boolean activeOnly);
}
