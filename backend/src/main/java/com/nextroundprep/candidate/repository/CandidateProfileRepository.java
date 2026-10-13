package com.nextroundprep.candidate.repository;

import com.nextroundprep.candidate.entity.CandidateProfile;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CandidateProfileRepository extends JpaRepository<CandidateProfile, UUID> {

    Optional<CandidateProfile> findByUserId(UUID userId);

    /**
     * Loads the profile with its skills in one query.
     *
     * <p>The profile endpoint always renders the skill list, so the lazy
     * collection would otherwise fire a second select on every request.
     */
    @Query(
            """
            select distinct p from CandidateProfile p
            left join fetch p.skills s
            left join fetch s.skill
            where p.user.id = :userId
            """)
    Optional<CandidateProfile> findByUserIdWithSkills(UUID userId);

    boolean existsByUserId(UUID userId);
}
