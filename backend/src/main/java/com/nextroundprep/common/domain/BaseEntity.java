package com.nextroundprep.common.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Identity and timestamp behaviour shared by every persistent entity.
 *
 * <p><b>Id generation.</b> Ids are produced by Hibernate rather than by the
 * database default, even though the schema also declares {@code DEFAULT
 * gen_random_uuid()}. Having the id before the insert lets a service build an
 * object graph in memory without a flush per level, and it keeps the mapping
 * identical on H2, where {@code gen_random_uuid()} does not exist. The database
 * default remains as a safety net for rows inserted by hand or by a migration.
 *
 * <p><b>Equality.</b> Based on the id, with a type check that tolerates
 * Hibernate proxies. Entities are routinely held in {@code Set}s and compared
 * across persistence contexts, and the default identity semantics break as soon
 * as the same row is loaded twice. {@code hashCode} is a constant derived from
 * the class, not from the id: a transient entity's id would otherwise change on
 * persist, and an object whose hash mutates while it sits in a {@code HashSet}
 * becomes unfindable.
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    /** True once the entity has been assigned an id, i.e. it is no longer brand new. */
    public boolean isPersisted() {
        return id != null;
    }

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof BaseEntity that)) {
            return false;
        }
        // Two transient entities are only equal if they are the same object,
        // which the identity check above already covered.
        return id != null && id.equals(that.getId()) && effectiveClass(this) == effectiveClass(that);
    }

    @Override
    public final int hashCode() {
        return effectiveClass(this).hashCode();
    }

    /** Unwraps the Hibernate proxy subclass so a proxy and its target compare equal. */
    private static Class<?> effectiveClass(Object entity) {
        return entity instanceof org.hibernate.proxy.HibernateProxy proxy
                ? proxy.getHibernateLazyInitializer().getPersistentClass()
                : entity.getClass();
    }

    @Override
    public String toString() {
        return effectiveClass(this).getSimpleName() + "{id=" + id + "}";
    }
}
