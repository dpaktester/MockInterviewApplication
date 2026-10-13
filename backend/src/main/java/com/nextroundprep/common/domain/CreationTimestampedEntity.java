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
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Base class for append-only tables that carry {@code created_at} but no
 * {@code updated_at} — roles, audit entries, join rows and similar.
 *
 * <p>Kept separate from {@link BaseEntity} rather than making {@code updatedAt}
 * nullable, so that mapping a mutable entity onto an immutable table fails at
 * startup instead of silently never recording modifications.
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class CreationTimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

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

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof CreationTimestampedEntity that)) {
            return false;
        }
        return id != null && id.equals(that.getId()) && effectiveClass(this) == effectiveClass(that);
    }

    @Override
    public final int hashCode() {
        return effectiveClass(this).hashCode();
    }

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
