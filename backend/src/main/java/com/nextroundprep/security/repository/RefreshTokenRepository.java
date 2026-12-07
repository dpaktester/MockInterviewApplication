package com.nextroundprep.security.repository;

import com.nextroundprep.security.entity.RefreshToken;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    /**
     * Looks a token up by hash, fetching the owner eagerly.
     *
     * <p>The join matters: the refresh endpoint always needs the user, and
     * {@code user} is a lazy association on a short-lived entity.
     */
    @Query("select t from RefreshToken t join fetch t.user where t.tokenHash = :tokenHash")
    Optional<RefreshToken> findByTokenHashWithUser(@Param("tokenHash") String tokenHash);

    List<RefreshToken> findByUserIdAndRevokedAtIsNull(UUID userId);

    /**
     * Revokes every live token for a user in one statement.
     *
     * <p>Used on password change and on administrator-forced logout, where
     * loading each row only to flip two fields would be wasteful and racy.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            """
            update RefreshToken t
               set t.revokedAt = :now, t.revokedReason = :reason
             where t.user.id = :userId
               and t.revokedAt is null
            """)
    int revokeAllForUser(
            @Param("userId") UUID userId, @Param("reason") String reason, @Param("now") Instant now);

    /**
     * Deletes tokens that expired long enough ago to be useless for forensics.
     *
     * <p>Revoked-but-unexpired rows are kept on purpose: they are what makes
     * reuse detection possible.
     */
    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);

    long countByUserIdAndRevokedAtIsNull(UUID userId);
}
