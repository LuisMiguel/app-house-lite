package com.apphouse.mailfilters.application.service;

import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.port.in.MailFilterScheduledExecutionUseCase;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Caso de uso del planificador de filtros activos. Java puro: recorre los filtros activos no
 * eliminados, omite los de cuentas no {@code CONNECTED}, calcula el vencimiento con
 * {@code última ejecución + periodicidad} y pide al lanzador un run programado por filtro. El
 * lanzador revalida bajo bloqueo; los errores de un filtro se registran sin detener a los demás.
 */
public class MailFilterScheduledExecutionService implements MailFilterScheduledExecutionUseCase {

    private static final Logger log =
            LoggerFactory.getLogger(MailFilterScheduledExecutionService.class);

    private final MailFilterRepository mailFilterRepository;
    private final MailAccountRepository mailAccountRepository;
    private final MailFilterRunRepository runRepository;
    private final MailFilterRunLauncher runLauncher;
    private final Clock clock;

    public MailFilterScheduledExecutionService(
            MailFilterRepository mailFilterRepository,
            MailAccountRepository mailAccountRepository,
            MailFilterRunRepository runRepository,
            MailFilterRunLauncher runLauncher,
            Clock clock) {
        this.mailFilterRepository = mailFilterRepository;
        this.mailAccountRepository = mailAccountRepository;
        this.runRepository = runRepository;
        this.runLauncher = runLauncher;
        this.clock = clock;
    }

    @Override
    public int runDueFilters() {
        List<MailFilter> filters = mailFilterRepository.findAllActive();
        if (filters == null || filters.isEmpty()) {
            return 0;
        }
        int launched = 0;
        for (MailFilter filter : filters) {
            if (filter == null || filter.id() == null) {
                continue;
            }
            try {
                if (!isAccountConnected(filter) || !isDue(filter)) {
                    continue;
                }
                Optional<MailFilterRun> run = runLauncher.launchScheduled(
                        filter.id(), () -> stillDueAfterLock(filter.id()));
                if (run.isPresent()) {
                    launched++;
                }
            } catch (RuntimeException ex) {
                log.warn(
                        "Mail filter scheduled execution failed filterId={} cause={}",
                        filter.id(),
                        ex.getClass().getSimpleName());
            }
        }
        log.info(
                "Mail filter scheduled execution completed launched={} activeFilters={}",
                launched,
                filters.size());
        return launched;
    }

    private boolean stillDueAfterLock(Long filterId) {
        MailFilter current = mailFilterRepository.findActiveById(filterId).orElse(null);
        if (current == null || !current.active()) {
            return false;
        }
        return isAccountConnected(current) && isDue(current);
    }

    private boolean isAccountConnected(MailFilter filter) {
        MailAccount account = mailAccountRepository.findById(filter.accountId()).orElse(null);
        if (account == null || account.status() != MailAccountStatus.CONNECTED) {
            log.info(
                    "Mail filter scheduled execution omitted filterId={} reason=not-connected",
                    filter.id());
            return false;
        }
        return true;
    }

    private boolean isDue(MailFilter filter) {
        Optional<Instant> latestStartedAt = runRepository.findLatestStartedAt(filter.id());
        if (latestStartedAt.isEmpty()) {
            return true;
        }
        Instant nextDueAt = latestStartedAt.get().plus(
                Duration.ofMinutes(filter.periodicityMinutes()));
        return !clock.instant().isBefore(nextDueAt);
    }
}
