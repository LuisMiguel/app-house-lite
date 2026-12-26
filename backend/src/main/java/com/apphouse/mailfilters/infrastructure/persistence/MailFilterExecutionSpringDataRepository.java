package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * Repositorio Spring Data de ejecuciones de filtros (parejas filtro-correo). La página de
 * ejecuciones cruza {@code mail_message} en una sola consulta y el reproceso reinicia filas de
 * forma atómica.
 */
public interface MailFilterExecutionSpringDataRepository
        extends JpaRepository<MailFilterExecutionJpaEntity, MailFilterExecutionId> {

    boolean existsByFilterId(Long filterId);

    @Query("""
            SELECT e.status, COUNT(e)
            FROM MailFilterExecutionJpaEntity e
            WHERE e.filterId = :filterId
            GROUP BY e.status
            """)
    List<Object[]> countByStatus(@Param("filterId") Long filterId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("""
            UPDATE MailFilterExecutionJpaEntity e
            SET e.status = :pending,
                e.attempts = 0,
                e.lastError = null,
                e.lastAttemptAt = null,
                e.nextAttemptAt = :now,
                e.processedAt = null
            WHERE e.filterId = :filterId
            """)
    int resetAllForReprocess(
            @Param("filterId") Long filterId,
            @Param("now") Instant now,
            @Param("pending") MailFilterExecutionStatus pending);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("""
            UPDATE MailFilterExecutionJpaEntity e
            SET e.status = :pending,
                e.attempts = 0,
                e.lastError = null,
                e.lastAttemptAt = null,
                e.nextAttemptAt = :now,
                e.processedAt = null
            WHERE e.filterId = :filterId
              AND e.status IN :statuses
            """)
    int resetRetryableForReprocess(
            @Param("filterId") Long filterId,
            @Param("now") Instant now,
            @Param("pending") MailFilterExecutionStatus pending,
            @Param("statuses") List<MailFilterExecutionStatus> statuses);

    @Query(value = """
            SELECT new com.apphouse.mailfilters.infrastructure.persistence.MailFilterExecutionViewRow(
                e.messageId, e.status, e.attempts, e.lastError, e.lastAttemptAt, e.nextAttemptAt,
                e.processedAt, m.subject, m.sender, m.receivedAt)
            FROM MailFilterExecutionJpaEntity e
            JOIN MailMessageJpaEntity m ON m.id = e.messageId
            WHERE e.filterId = :filterId
            ORDER BY m.receivedAt DESC, e.messageId DESC
            """,
            countQuery = """
            SELECT COUNT(e)
            FROM MailFilterExecutionJpaEntity e
            WHERE e.filterId = :filterId
            """)
    Page<MailFilterExecutionViewRow> findViewsByFilterId(
            @Param("filterId") Long filterId, Pageable pageable);

    @Query(value = """
            SELECT new com.apphouse.mailfilters.infrastructure.persistence.MailFilterExecutionViewRow(
                e.messageId, e.status, e.attempts, e.lastError, e.lastAttemptAt, e.nextAttemptAt,
                e.processedAt, m.subject, m.sender, m.receivedAt)
            FROM MailFilterExecutionJpaEntity e
            JOIN MailMessageJpaEntity m ON m.id = e.messageId
            WHERE e.filterId = :filterId
              AND e.status = :status
            ORDER BY m.receivedAt DESC, e.messageId DESC
            """,
            countQuery = """
            SELECT COUNT(e)
            FROM MailFilterExecutionJpaEntity e
            WHERE e.filterId = :filterId
              AND e.status = :status
            """)
    Page<MailFilterExecutionViewRow> findViewsByFilterIdAndStatus(
            @Param("filterId") Long filterId,
            @Param("status") MailFilterExecutionStatus status,
            Pageable pageable);
}
