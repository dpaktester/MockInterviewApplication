package com.nextroundprep.user.repository;

import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.entity.UserStatus;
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
public interface UserRepository extends JpaRepository<User, UUID> {

    /**
     * Case-insensitive lookup, matching the {@code uq_users_email_lower}
     * functional index. Comparing with {@code lower()} on both sides is what
     * lets the index be used rather than forcing a sequential scan.
     */
    @Query("select u from User u where lower(u.email) = lower(:email)")
    Optional<User> findByEmailIgnoreCase(@Param("email") String email);

    @Query("select count(u) > 0 from User u where lower(u.email) = lower(:email)")
    boolean existsByEmailIgnoreCase(@Param("email") String email);

    /** Same as above, but excluding one id — used when validating an email change. */
    @Query("select count(u) > 0 from User u where lower(u.email) = lower(:email) and u.id <> :excludedId")
    boolean existsByEmailIgnoreCaseAndIdNot(
            @Param("email") String email, @Param("excludedId") UUID excludedId);

    /**
     * Loads a user with roles already joined.
     *
     * <p>Used by the authentication filter on every request: the entity graph
     * turns what would be a select plus a roles select into a single query.
     */
    @EntityGraph(attributePaths = "roles")
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdWithRoles(@Param("id") UUID id);

    @EntityGraph(attributePaths = "roles")
    @Query("select u from User u where lower(u.email) = lower(:email)")
    Optional<User> findByEmailIgnoreCaseWithRoles(@Param("email") String email);

    /**
     * Admin user search.
     *
     * <p>All three filters are optional and null-tolerant in SQL rather than
     * assembled as string fragments, which keeps the query parameterised and
     * immune to injection through the search term.
     */
    @Query(
            """
            select distinct u from User u
            left join u.roles r
            where (coalesce(:search, '') = ''
                   or lower(u.email) like lower(concat('%', coalesce(:search, ''), '%'))
                   or lower(u.fullName) like lower(concat('%', coalesce(:search, ''), '%')))
              and (:status is null or u.status = :status)
              and (:roleCode is null or r.code = :roleCode)
            """)
    Page<User> search(
            @Param("search") String search,
            @Param("status") UserStatus status,
            @Param("roleCode") RoleCode roleCode,
            Pageable pageable);

    @Query("select count(u) from User u join u.roles r where r.code = :roleCode")
    long countByRole(@Param("roleCode") RoleCode roleCode);
}
