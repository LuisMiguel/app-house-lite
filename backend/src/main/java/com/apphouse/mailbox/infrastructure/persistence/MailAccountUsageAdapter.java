package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.port.out.MailAccountUsagePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;

/**
 * Adaptador de {@link MailAccountUsagePort}: una cuenta tiene datos si existen correos
 * sincronizados (HIST-020). Los filtros se incorporarán en HIST-021.
 */
public class MailAccountUsageAdapter implements MailAccountUsagePort {

    private final MailMessageRepository mailMessageRepository;

    public MailAccountUsageAdapter(MailMessageRepository mailMessageRepository) {
        this.mailMessageRepository = mailMessageRepository;
    }

    @Override
    public boolean hasData(Long accountId) {
        return mailMessageRepository.existsByAccountId(accountId);
    }
}
