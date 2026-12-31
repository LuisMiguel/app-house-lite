package com.apphouse.mailfilters.application.service;

import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterExecution;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionSettings;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.MailProcessorCatalog;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import com.apphouse.mailfilters.domain.processor.ProcessorPassword;
import com.apphouse.mailfilters.domain.service.MailMatcher;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Motor de ejecución de un run de filtro. Java puro: selecciona correos con {@link MailMatcher},
 * prepara los adjuntos desde disco (descargándolos antes con HIST-022 si hace falta), invoca el
 * procesador del catálogo y persiste el estado por pareja (filtro, correo) con reintentos
 * exponenciales y aislamiento entre parejas. Los logs solo incluyen ids, estados, intentos y
 * contadores; nunca contenido de correos ni de adjuntos.
 */
public class MailFilterRunProcessor {

    private static final Logger log =
            LoggerFactory.getLogger(MailFilterRunProcessor.class);

    static final String ATTACHMENT_DOWNLOAD_FAILED = "ATTACHMENT_DOWNLOAD_FAILED";
    static final String PROCESSOR_EXCEPTION = "PROCESSOR_EXCEPTION";
    static final String PROCESSOR_INVALID_RESULT = "PROCESSOR_INVALID_RESULT";
    private static final int MATCH_PAGE_SIZE = 100;

    private final MailFilterRepository mailFilterRepository;
    private final MailAccountRepository mailAccountRepository;
    private final MailMessageRepository mailMessageRepository;
    private final MailAttachmentRepository mailAttachmentRepository;
    private final MailAttachmentStoragePort attachmentStorage;
    private final MailAttachmentDownloadUseCase attachmentDownloadUseCase;
    private final MailMatcher mailMatcher;
    private final MailProcessorCatalog processorCatalog;
    private final MailFilterExecutionRepository executionRepository;
    private final MailFilterRunRepository runRepository;
    private final MailFilterExecutionSettings settings;
    private final TokenCipher tokenCipher;
    private final Clock clock;

    public MailFilterRunProcessor(
            MailFilterRepository mailFilterRepository,
            MailAccountRepository mailAccountRepository,
            MailMessageRepository mailMessageRepository,
            MailAttachmentRepository mailAttachmentRepository,
            MailAttachmentStoragePort attachmentStorage,
            MailAttachmentDownloadUseCase attachmentDownloadUseCase,
            MailMatcher mailMatcher,
            MailProcessorCatalog processorCatalog,
            MailFilterExecutionRepository executionRepository,
            MailFilterRunRepository runRepository,
            MailFilterExecutionSettings settings,
            TokenCipher tokenCipher,
            Clock clock) {
        this.mailFilterRepository = mailFilterRepository;
        this.mailAccountRepository = mailAccountRepository;
        this.mailMessageRepository = mailMessageRepository;
        this.mailAttachmentRepository = mailAttachmentRepository;
        this.attachmentStorage = attachmentStorage;
        this.attachmentDownloadUseCase = attachmentDownloadUseCase;
        this.mailMatcher = mailMatcher;
        this.processorCatalog = processorCatalog;
        this.executionRepository = executionRepository;
        this.runRepository = runRepository;
        this.settings = settings;
        this.tokenCipher = tokenCipher;
        this.clock = clock;
    }

    /**
     * Ejecuta el run indicado. Si {@code onlyMessageIdOrNull} no es nulo procesa solo esa pareja
     * sin reevaluar los criterios de coincidencia.
     */
    public void process(Long runId, Long onlyMessageIdOrNull) {
        if (runId == null) {
            throw new IllegalArgumentException("Mail filter run id is required");
        }
        MailFilterRun run = runRepository.findById(runId).orElse(null);
        if (run == null) {
            log.warn("Mail filter run processing skipped runId={} reason=run-not-found", runId);
            return;
        }
        Counters counters = new Counters();
        try {
            MailFilter filter = mailFilterRepository.findActiveById(run.filterId()).orElse(null);
            if (filter == null) {
                abortRun(run, "filter-not-found");
                return;
            }
            if (run.trigger() == MailFilterRunTrigger.SCHEDULED && !filter.active()) {
                abortRun(run, "filter-inactive");
                return;
            }
            MailAccount account = mailAccountRepository.findById(filter.accountId()).orElse(null);
            if (account == null || account.status() != MailAccountStatus.CONNECTED) {
                abortRun(run, "account-not-connected");
                return;
            }
            MailProcessor processor = processorCatalog.findByCode(filter.processorCode()).orElse(null);
            if (processor == null) {
                log.warn(
                        "Mail filter run aborted runId={} filterId={} reason=processor-not-found "
                                + "processorCode={}",
                        run.id(),
                        filter.id(),
                        filter.processorCode());
                abortRun(run, "processor-not-found");
                return;
            }
            ProcessorPassword processorPassword = resolveProcessorPassword(filter);
            if (onlyMessageIdOrNull != null) {
                processSingleMessage(
                        run, filter, account, processor, processorPassword, onlyMessageIdOrNull,
                        counters);
            } else {
                processMatchingMessages(run, filter, account, processor, processorPassword,
                        counters);
            }
            MailFilterRun finished = run.finish(
                    clock.instant(), counters.processed, counters.errors);
            runRepository.finishRun(finished);
            log.info(
                    "Mail filter run finished runId={} filterId={} trigger={} result={} "
                            + "processed={} errors={}",
                    run.id(),
                    filter.id(),
                    run.trigger(),
                    finished.result(),
                    counters.processed,
                    counters.errors);
        } catch (RuntimeException ex) {
            log.error(
                    "Mail filter run failed runId={} filterId={} cause={}",
                    run.id(),
                    run.filterId(),
                    ex.getClass().getSimpleName());
            abortRunWithCounters(run, counters);
        }
    }

    private ProcessorPassword resolveProcessorPassword(MailFilter filter) {
        String encrypted = filter.processorPasswordEncrypted();
        if (encrypted == null) {
            return ProcessorPassword.absent();
        }
        try {
            String plain = tokenCipher.decrypt(encrypted);
            if (plain == null || plain.isEmpty()) {
                log.warn(
                        "Mail filter processor password unavailable filterId={} cause=EmptyPassword",
                        filter.id());
                return ProcessorPassword.unavailable();
            }
            return ProcessorPassword.present(plain);
        } catch (RuntimeException ex) {
            log.warn(
                    "Mail filter processor password unavailable filterId={} cause={}",
                    filter.id(),
                    ex.getClass().getSimpleName());
            return ProcessorPassword.unavailable();
        }
    }

    private void processMatchingMessages(
            MailFilterRun run,
            MailFilter filter,
            MailAccount account,
            MailProcessor processor,
            ProcessorPassword processorPassword,
            Counters counters) {
        int page = 0;
        while (true) {
            MailMatchPage matchPage = mailMatcher.findMatches(filter, page, MATCH_PAGE_SIZE);
            if (matchPage == null
                    || matchPage.content() == null
                    || matchPage.content().isEmpty()) {
                return;
            }
            for (MailMessageRecord message : matchPage.content()) {
                if (message == null || message.id() == null) {
                    continue;
                }
                try {
                    processMatchedMessage(
                            run, filter, account, processor, processorPassword, message,
                            counters);
                } catch (RuntimeException ex) {
                    log.warn(
                            "Mail filter execution pair failed runId={} filterId={} messageId={} "
                                    + "cause={}",
                            run.id(),
                            filter.id(),
                            message.id(),
                            ex.getClass().getSimpleName());
                }
            }
            page++;
            if (page >= matchPage.totalPages()) {
                return;
            }
        }
    }

    private void processMatchedMessage(
            MailFilterRun run,
            MailFilter filter,
            MailAccount account,
            MailProcessor processor,
            ProcessorPassword processorPassword,
            MailMessageRecord message,
            Counters counters) {
        Instant now = clock.instant();
        MailFilterExecution execution =
                executionRepository.find(filter.id(), message.id()).orElse(null);
        if (execution == null) {
            execution = executionRepository.save(
                    MailFilterExecution.pending(filter.id(), message.id(), now));
        } else if (!isEligible(execution, now)) {
            return;
        }
        processExecution(run, filter, account, processor, processorPassword, message, execution,
                counters);
    }

    private static boolean isEligible(MailFilterExecution execution, Instant now) {
        return switch (execution.status()) {
            case PROCESSED, FAILED -> false;
            case PENDING, ERROR -> execution.nextAttemptAt() == null
                    || !execution.nextAttemptAt().isAfter(now);
        };
    }

    private void processSingleMessage(
            MailFilterRun run,
            MailFilter filter,
            MailAccount account,
            MailProcessor processor,
            ProcessorPassword processorPassword,
            Long messageId,
            Counters counters) {
        Optional<MailMessageRecord> message = mailMessageRepository.findById(messageId);
        if (message.isEmpty()
                || !Objects.equals(message.get().accountId(), filter.accountId())) {
            log.info(
                    "Mail filter single reprocess skipped runId={} filterId={} messageId={} "
                            + "reason=message-unavailable",
                    run.id(),
                    filter.id(),
                    messageId);
            return;
        }
        Optional<MailFilterExecution> execution =
                executionRepository.find(filter.id(), message.get().id());
        if (execution.isEmpty()) {
            log.info(
                    "Mail filter single reprocess skipped runId={} filterId={} messageId={} "
                            + "reason=execution-not-found",
                    run.id(),
                    filter.id(),
                    messageId);
            return;
        }
        processExecution(
                run, filter, account, processor, processorPassword, message.get(), execution.get(),
                counters);
    }

    private void processExecution(
            MailFilterRun run,
            MailFilter filter,
            MailAccount account,
            MailProcessor processor,
            ProcessorPassword processorPassword,
            MailMessageRecord message,
            MailFilterExecution execution,
            Counters counters) {
        List<MailAttachment> attachments = new ArrayList<>();
        List<MailAttachmentRecord> records =
                mailMessageRepository.findAttachmentsByMessageId(message.id());
        String attachmentFailure = prepareAttachments(run, filter, message, records, attachments);
        Instant now = clock.instant();
        if (attachmentFailure != null) {
            recordFailure(run, filter, message, execution, now, attachmentFailure, counters);
            return;
        }
        ProcessingResult result;
        try {
            result = processor.process(new MailProcessingContext(
                    message, attachments, account.groupId(), filter, processorPassword));
        } catch (RuntimeException ex) {
            log.warn(
                    "Mail filter processor failed runId={} filterId={} messageId={} cause={}",
                    run.id(),
                    filter.id(),
                    message.id(),
                    ex.getClass().getSimpleName());
            recordFailure(run, filter, message, execution, now, PROCESSOR_EXCEPTION, counters);
            return;
        }
        if (result == null) {
            recordFailure(
                    run, filter, message, execution, now, PROCESSOR_INVALID_RESULT, counters);
            return;
        }
        if (result.isSuccess()) {
            MailFilterExecution processed =
                    execution.processed(now, execution.attempts() + 1);
            executionRepository.save(processed);
            counters.processed++;
            log.info(
                    "Mail filter pair processed runId={} filterId={} messageId={} attempts={}",
                    run.id(),
                    filter.id(),
                    message.id(),
                    processed.attempts());
            return;
        }
        recordFailure(run, filter, message, execution, now, result.reason(), counters);
    }

    private String prepareAttachments(
            MailFilterRun run,
            MailFilter filter,
            MailMessageRecord message,
            List<MailAttachmentRecord> records,
            List<MailAttachment> attachments) {
        if (records == null || records.isEmpty()) {
            return null;
        }
        for (MailAttachmentRecord record : records) {
            if (record == null || record.id() == null) {
                continue;
            }
            Long attachmentId = record.id();
            try {
                MailAttachmentRecord current = record;
                if (!isAttachmentAvailable(current)) {
                    attachmentDownloadUseCase.downloadIfNeeded(attachmentId);
                    current = mailAttachmentRepository.findAttachmentById(attachmentId)
                            .orElse(null);
                }
                if (!isAttachmentAvailable(current)) {
                    return ATTACHMENT_DOWNLOAD_FAILED;
                }
                byte[] content = attachmentStorage.read(current.localPath());
                if (content == null) {
                    return ATTACHMENT_DOWNLOAD_FAILED;
                }
                attachments.add(
                        new MailAttachment(current.filename(), current.mimeType(), content));
            } catch (RuntimeException ex) {
                log.warn(
                        "Mail filter attachment preparation failed runId={} filterId={} "
                                + "messageId={} attachmentId={} cause={}",
                        run.id(),
                        filter.id(),
                        message.id(),
                        attachmentId,
                        ex.getClass().getSimpleName());
                return ATTACHMENT_DOWNLOAD_FAILED;
            }
        }
        return null;
    }

    private boolean isAttachmentAvailable(MailAttachmentRecord record) {
        return record != null
                && record.status() == MailAttachmentStatus.DOWNLOADED
                && record.localPath() != null
                && !record.localPath().isBlank()
                && attachmentStorage.exists(record.localPath());
    }

    private void recordFailure(
            MailFilterRun run,
            MailFilter filter,
            MailMessageRecord message,
            MailFilterExecution execution,
            Instant now,
            String reason,
            Counters counters) {
        int newAttempts = execution.attempts() + 1;
        Instant nextAttemptAt = newAttempts >= settings.maxAttempts()
                ? null
                : now.plus(settings.delayForAttempt(newAttempts));
        MailFilterExecution failed =
                execution.failed(now, newAttempts, reason, nextAttemptAt);
        executionRepository.save(failed);
        counters.processed++;
        counters.errors++;
        log.info(
                "Mail filter execution failed runId={} filterId={} messageId={} status={} "
                        + "attempts={} nextRetry={}",
                run.id(),
                filter.id(),
                message.id(),
                failed.status(),
                newAttempts,
                nextAttemptAt != null);
    }

    private void abortRun(MailFilterRun run, String reason) {
        try {
            runRepository.finishRun(run.finishAborted(clock.instant()));
        } catch (RuntimeException ex) {
            log.error(
                    "Mail filter run abort persistence failed runId={} cause={}",
                    run.id(),
                    ex.getClass().getSimpleName());
        }
        log.warn(
                "Mail filter run aborted runId={} filterId={} reason={}",
                run.id(),
                run.filterId(),
                reason);
    }

    private void abortRunWithCounters(MailFilterRun run, Counters counters) {
        try {
            MailFilterRun aborted = new MailFilterRun(
                    run.id(),
                    run.filterId(),
                    run.startedAt(),
                    clock.instant(),
                    run.trigger(),
                    run.actorId(),
                    counters.processed,
                    counters.errors,
                    MailFilterRunResult.FAILED);
            runRepository.finishRun(aborted);
        } catch (RuntimeException ex) {
            log.error(
                    "Mail filter run abort persistence failed runId={} cause={}",
                    run.id(),
                    ex.getClass().getSimpleName());
        }
    }

    private static final class Counters {
        private int processed;
        private int errors;
    }
}
