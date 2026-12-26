package com.apphouse.mailfilters.application.service;

import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunInProgressException;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunAsyncExecutor;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunLock;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunLockPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lanzador compartido de runs de filtros. Java puro: adquiere el bloqueo por filtro (no bloqueante),
 * revalida si procede, ejecuta una acción opcional bajo el bloqueo (reproceso), cierra runs
 * huérfanos, persiste el run y lo envía al ejecutor acotado. La tarea libera el bloqueo al terminar;
 * si el ejecutor rechaza el envío el run se cierra como FAILED y se propaga la excepción.
 */
public class MailFilterRunLauncher {

    private static final Logger log = LoggerFactory.getLogger(MailFilterRunLauncher.class);

    private final MailFilterRunRepository runRepository;
    private final MailFilterRunLockPort lockPort;
    private final MailFilterRunAsyncExecutor asyncExecutor;
    private final MailFilterRunProcessor processor;
    private final Clock clock;

    public MailFilterRunLauncher(
            MailFilterRunRepository runRepository,
            MailFilterRunLockPort lockPort,
            MailFilterRunAsyncExecutor asyncExecutor,
            MailFilterRunProcessor processor,
            Clock clock) {
        this.runRepository = runRepository;
        this.lockPort = lockPort;
        this.asyncExecutor = asyncExecutor;
        this.processor = processor;
        this.clock = clock;
    }

    /**
     * Acción ejecutada bajo el bloqueo del filtro antes de crear el run.
     */
    @FunctionalInterface
    public interface LockedAction<T> {
        T execute(Instant now);
    }

    /**
     * Resultado del lanzamiento: el run persistido y el valor devuelto por la acción opcional.
     */
    public record LaunchResult<T>(MailFilterRun run, T actionResult) {
    }

    /**
     * Lanza un run programado si el bloqueo está libre y la guarda confirma que sigue vencido. Si el
     * bloqueo está ocupado o la guarda devuelve {@code false} no lanza nada y devuelve vacío.
     */
    public Optional<MailFilterRun> launchScheduled(Long filterId, BooleanSupplier stillDue) {
        return launchInternal(
                        filterId,
                        MailFilterRunTrigger.SCHEDULED,
                        null,
                        null,
                        true,
                        stillDue,
                        null)
                .map(LaunchResult::run);
    }

    /**
     * Lanza un run manual sin acción previa.
     */
    public LaunchResult<Void> launchManual(Long filterId, Long actorId) {
        return launchManual(filterId, actorId, null, now -> null);
    }

    /**
     * Lanza un run manual opcionalmente restringido a un correo, ejecutando la acción indicada bajo
     * el bloqueo antes de crear el run. Si el bloqueo está ocupado lanza
     * {@link MailFilterRunInProgressException}.
     */
    public <T> LaunchResult<T> launchManual(
            Long filterId, Long actorId, Long onlyMessageId, LockedAction<T> action) {
        return launchInternal(
                        filterId,
                        MailFilterRunTrigger.MANUAL,
                        actorId,
                        onlyMessageId,
                        false,
                        null,
                        action)
                .orElseThrow();
    }

    private <T> Optional<LaunchResult<T>> launchInternal(
            Long filterId,
            MailFilterRunTrigger trigger,
            Long actorId,
            Long onlyMessageId,
            boolean skipWhenLocked,
            BooleanSupplier guard,
            LockedAction<T> action) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required to launch a run");
        }
        Optional<MailFilterRunLock> acquired = lockPort.tryLock(filterId);
        if (acquired.isEmpty()) {
            if (skipWhenLocked) {
                log.info("Mail filter run skipped filterId={} reason=lock-held", filterId);
                return Optional.empty();
            }
            throw new MailFilterRunInProgressException(
                    "A mail filter run is already in progress for filter: " + filterId);
        }
        MailFilterRunLock lock = acquired.get();
        boolean submitted = false;
        try {
            Instant now = clock.instant();
            if (guard != null && !guard.getAsBoolean()) {
                log.info("Mail filter run skipped filterId={} reason=not-due", filterId);
                return Optional.empty();
            }
            T actionResult = action == null ? null : action.execute(now);
            closeOrphanRuns(filterId, now);
            MailFilterRun started = runRepository.startRun(
                    MailFilterRun.start(filterId, trigger, actorId, now));
            try {
                asyncExecutor.execute(() -> runTask(started.id(), onlyMessageId, lock));
            } catch (RuntimeException ex) {
                log.error(
                        "Mail filter run submission rejected filterId={} runId={} cause={}",
                        filterId,
                        started.id(),
                        ex.getClass().getSimpleName());
                finishRejectedRun(started);
                throw ex;
            }
            submitted = true;
            return Optional.of(new LaunchResult<>(started, actionResult));
        } finally {
            if (!submitted) {
                lock.close();
            }
        }
    }

    private void closeOrphanRuns(Long filterId, Instant now) {
        List<MailFilterRun> unfinished = runRepository.findUnfinishedByFilterId(filterId);
        if (unfinished == null) {
            return;
        }
        for (MailFilterRun orphan : unfinished) {
            if (orphan == null || orphan.id() == null) {
                continue;
            }
            runRepository.finishRun(orphan.finishAborted(now));
            log.warn(
                    "Mail filter orphan run closed filterId={} runId={}",
                    filterId,
                    orphan.id());
        }
    }

    private void runTask(Long runId, Long onlyMessageId, MailFilterRunLock lock) {
        try {
            processor.process(runId, onlyMessageId);
        } catch (RuntimeException ex) {
            log.error(
                    "Mail filter run task failed runId={} cause={}",
                    runId,
                    ex.getClass().getSimpleName());
        } finally {
            lock.close();
        }
    }

    private void finishRejectedRun(MailFilterRun started) {
        try {
            runRepository.finishRun(started.finishAborted(clock.instant()));
        } catch (RuntimeException ex) {
            log.error(
                    "Mail filter run rejection cleanup failed runId={} cause={}",
                    started.id(),
                    ex.getClass().getSimpleName());
        }
    }
}
