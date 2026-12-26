package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailbox.domain.port.out.MailFilterUsagePort;

/**
 * Adaptador de {@link MailFilterUsagePort}: una cuenta tiene filtros si existe cualquier fila en
 * {@code mail_filter}, incluidas las eliminadas lógicamente porque la FK las conserva (RSK-144).
 */
public class MailFilterUsageAdapter implements MailFilterUsagePort {

    private final MailFilterSpringDataRepository repository;

    public MailFilterUsageAdapter(MailFilterSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean hasFilters(Long accountId) {
        return repository.existsByAccountId(accountId);
    }
}
