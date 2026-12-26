package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.port.out.MailAccountUsagePort;
import com.apphouse.mailbox.domain.port.out.MailFilterUsagePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;

/**
 * Adaptador de {@link MailAccountUsagePort}: una cuenta tiene datos si existen correos
 * sincronizados (HIST-020) o filtros de correo (HIST-021, incluidas las filas eliminadas
 * lógicamente porque la FK las conserva, RSK-144). Evita un error por FK al borrar la cuenta y
 * mantiene el 409 {@code MAIL_ACCOUNT_HAS_DATA}.
 */
public class MailAccountUsageAdapter implements MailAccountUsagePort {

    private final MailMessageRepository mailMessageRepository;
    private final MailFilterUsagePort mailFilterUsagePort;

    public MailAccountUsageAdapter(
            MailMessageRepository mailMessageRepository,
            MailFilterUsagePort mailFilterUsagePort) {
        this.mailMessageRepository = mailMessageRepository;
        this.mailFilterUsagePort = mailFilterUsagePort;
    }

    @Override
    public boolean hasData(Long accountId) {
        return mailMessageRepository.existsByAccountId(accountId)
                || mailFilterUsagePort.hasFilters(accountId);
    }
}
