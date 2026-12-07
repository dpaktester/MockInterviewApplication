package com.nextroundprep.audit.repository;

import com.nextroundprep.audit.entity.AuditEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {

    /**
     * The audit-log viewer query.
     *
     * <p>Every filter is optional and applied with a null guard rather than a
     * dynamic specification: the viewer only ever filters on these five
     * dimensions, and a readable JPQL string is easier to audit than a
     * criteria builder.
     */
    @Query(
            """
            select e from AuditEvent e
            where (:eventType is null or e.eventType = :eventType)
              and (:resourceType is null or e.resourceType = :resourceType)
              and (:actorUserId is null or e.actorUserId = :actorUserId)
              and (:from is null or e.createdAt >= :from)
              and (:to is null or e.createdAt <= :to)
            """)
    Page<AuditEvent> search(
            @Param("eventType") String eventType,
            @Param("resourceType") String resourceType,
            @Param("actorUserId") UUID actorUserId,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable);

    @Query("select count(e) from AuditEvent e where e.createdAt >= :since")
    long countSince(@Param("since") Instant since);

    @Query("select distinct e.eventType from AuditEvent e order by e.eventType")
    java.util.List<String> distinctEventTypes();
}
