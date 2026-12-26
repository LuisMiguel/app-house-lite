package com.apphouse.mailfilters.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositorio Spring Data de runs de ejecución de filtros de correo.
 */
public interface MailFilterRunSpringDataRepository
        extends JpaRepository<MailFilterRunJpaEntity, Long> {

    List<MailFilterRunJpaEntity> findByFilterIdAndFinishedAtIsNullOrderByIdAsc(Long filterId);

    @Query("SELECT MAX(r.startedAt) FROM MailFilterRunJpaEntity r WHERE r.filterId = :filterId")
    Instant findMaxStartedAt(@Param("filterId") Long filterId);

    Page<MailFilterRunJpaEntity> findByFilterIdOrderByStartedAtDescIdDesc(
            Long filterId, Pageable pageable);

    boolean existsByFilterIdAndFinishedAtIsNull(Long filterId);

    boolean existsByFilterId(Long filterId);
}
