package com.apphouse.audit.infrastructure.persistence;

import java.time.Instant;
import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositorio Spring Data de {@code access_log}. La consulta visible une con {@code app_user}
 * para aplicar el alcance por el grupo actual del usuario y solo admite filas sin usuario o sin
 * grupo cuando el alcance incluye la raíz.
 */
public interface AccessLogSpringDataRepository
        extends JpaRepository<AccessLogJpaEntity, Long>,
                JpaSpecificationExecutor<AccessLogJpaEntity> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM AccessLogJpaEntity e WHERE e.occurredAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);

    @Query(value = """
            SELECT a.* FROM access_log a
            LEFT JOIN app_user u ON u.id = a.user_id
            WHERE (CAST(:userId AS bigint) IS NULL OR a.user_id = :userId)
              AND (CAST(:type AS varchar) IS NULL OR a.event_type = :type)
              AND (CAST(:fromTime AS timestamptz) IS NULL OR a.occurred_at >= :fromTime)
              AND (CAST(:toTime AS timestamptz) IS NULL OR a.occurred_at <= :toTime)
              AND (
                (u.group_id IS NOT NULL AND u.group_id IN (:visibleGroupIds))
                OR (CAST(:includesRoot AS boolean) = TRUE
                    AND (a.user_id IS NULL OR u.group_id IS NULL))
              )
            ORDER BY a.occurred_at DESC, a.id DESC
            """,
            countQuery = """
            SELECT count(*) FROM access_log a
            LEFT JOIN app_user u ON u.id = a.user_id
            WHERE (CAST(:userId AS bigint) IS NULL OR a.user_id = :userId)
              AND (CAST(:type AS varchar) IS NULL OR a.event_type = :type)
              AND (CAST(:fromTime AS timestamptz) IS NULL OR a.occurred_at >= :fromTime)
              AND (CAST(:toTime AS timestamptz) IS NULL OR a.occurred_at <= :toTime)
              AND (
                (u.group_id IS NOT NULL AND u.group_id IN (:visibleGroupIds))
                OR (CAST(:includesRoot AS boolean) = TRUE
                    AND (a.user_id IS NULL OR u.group_id IS NULL))
              )
            """,
            nativeQuery = true)
    Page<AccessLogJpaEntity> findVisible(
            @Param("userId") Long userId,
            @Param("type") String type,
            @Param("fromTime") Instant from,
            @Param("toTime") Instant to,
            @Param("visibleGroupIds") Collection<Long> visibleGroupIds,
            @Param("includesRoot") boolean includesRoot,
            Pageable pageable);
}
