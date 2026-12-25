package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.port.out.MailAccountUsagePort;

/**
 * Adaptador inicial de {@link MailAccountUsagePort}. Hasta HIST-020/021 no existen tablas de
 * correos ni filtros, por lo que siempre devuelve {@code false} (RSK-131).
 */
public class MailAccountUsageAdapter implements MailAccountUsagePort {

    @Override
    public boolean hasData(Long accountId) {
        return false;
    }
}
