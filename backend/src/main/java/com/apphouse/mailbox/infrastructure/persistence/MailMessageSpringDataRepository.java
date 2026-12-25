package com.apphouse.mailbox.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Repositorio Spring Data de correos sincronizados.
 */
public interface MailMessageSpringDataRepository
        extends JpaRepository<MailMessageJpaEntity, Long>,
                JpaSpecificationExecutor<MailMessageJpaEntity> {

    boolean existsByAccountIdAndGmailMessageId(Long accountId, String gmailMessageId);

    boolean existsByAccountId(Long accountId);
}
