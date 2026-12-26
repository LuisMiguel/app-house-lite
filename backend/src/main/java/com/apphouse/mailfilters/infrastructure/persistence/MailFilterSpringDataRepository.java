package com.apphouse.mailfilters.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Repositorio Spring Data de filtros de correo.
 */
public interface MailFilterSpringDataRepository
        extends JpaRepository<MailFilterJpaEntity, Long>,
                JpaSpecificationExecutor<MailFilterJpaEntity> {

    boolean existsByAccountId(Long accountId);

    Optional<MailFilterJpaEntity> findByIdAndDeletedFalse(Long id);

    List<MailFilterJpaEntity> findByAccountIdAndActiveTrueAndDeletedFalseOrderByIdAsc(
            Long accountId);

    List<MailFilterJpaEntity> findByActiveTrueAndDeletedFalseOrderByIdAsc();

    boolean existsByAccountIdAndDeletedFalseAndNameIgnoreCase(Long accountId, String name);

    boolean existsByAccountIdAndDeletedFalseAndNameIgnoreCaseAndIdNot(
            Long accountId, String name, Long id);
}
