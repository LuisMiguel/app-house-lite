package com.apphouse.audit.application.service;

import com.apphouse.audit.domain.model.PurgeResult;
import com.apphouse.audit.domain.port.in.LogRetentionUseCase;
import com.apphouse.audit.domain.port.out.LogRetentionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Objects;

/**
 * Calcula el instante de corte en UTC restando los meses de retención configurados y delega la
 * purga en el repositorio. Valida que el periodo sea positivo. Java puro.
 */
public class LogRetentionService implements LogRetentionUseCase {

    private final LogRetentionRepository logRetentionRepository;
    private final Clock clock;
    private final int retentionMonths;

    public LogRetentionService(
            LogRetentionRepository logRetentionRepository, Clock clock, int retentionMonths) {
        this.logRetentionRepository = Objects.requireNonNull(
                logRetentionRepository, "logRetentionRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (retentionMonths <= 0) {
            throw new IllegalArgumentException(
                    "app.logs.retention-months must be greater than 0");
        }
        this.retentionMonths = retentionMonths;
    }

    @Override
    public PurgeResult purge() {
        Instant cutoff = ZonedDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
                .minusMonths(retentionMonths)
                .toInstant();
        return logRetentionRepository.purgeBefore(cutoff);
    }
}
