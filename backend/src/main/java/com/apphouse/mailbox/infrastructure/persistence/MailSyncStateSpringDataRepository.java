package com.apphouse.mailbox.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositorio Spring Data del estado de sincronización por cuenta.
 */
public interface MailSyncStateSpringDataRepository
        extends JpaRepository<MailSyncStateJpaEntity, Long> {
}
