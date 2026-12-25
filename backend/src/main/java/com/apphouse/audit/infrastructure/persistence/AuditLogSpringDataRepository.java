package com.apphouse.audit.infrastructure.persistence;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositorio Spring Data de {@code audit_log}.
 */
public interface AuditLogSpringDataRepository
        extends JpaRepository<AuditLogJpaEntity, Long>,
                JpaSpecificationExecutor<AuditLogJpaEntity> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM AuditLogJpaEntity e WHERE e.occurredAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
