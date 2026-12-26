package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterHistoryPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;

/**
 * Adaptador de {@link MailFilterHistoryPort}: un filtro tiene histórico de procesado si existe
 * algún run en {@code mail_filter_run} o alguna ejecución en {@code mail_filter_execution} para
 * el filtro (HIST-023, resuelve RSK-143).
 */
public class MailFilterHistoryAdapter implements MailFilterHistoryPort {

    private final MailFilterRunRepository runRepository;
    private final MailFilterExecutionRepository executionRepository;

    public MailFilterHistoryAdapter(
            MailFilterRunRepository runRepository,
            MailFilterExecutionRepository executionRepository) {
        if (runRepository == null) {
            throw new IllegalArgumentException("Mail filter run repository is required");
        }
        if (executionRepository == null) {
            throw new IllegalArgumentException("Mail filter execution repository is required");
        }
        this.runRepository = runRepository;
        this.executionRepository = executionRepository;
    }

    @Override
    public boolean hasProcessingHistory(Long filterId) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required");
        }
        return runRepository.existsByFilterId(filterId)
                || executionRepository.existsByFilterId(filterId);
    }
}
