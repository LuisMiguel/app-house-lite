package com.apphouse.mailbox.infrastructure.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Repositorio Spring Data de cuentas de correo.
 */
public interface MailAccountSpringDataRepository
        extends JpaRepository<MailAccountJpaEntity, Long>,
                JpaSpecificationExecutor<MailAccountJpaEntity> {

    Optional<MailAccountJpaEntity> findByEmailIgnoreCase(String email);
}
