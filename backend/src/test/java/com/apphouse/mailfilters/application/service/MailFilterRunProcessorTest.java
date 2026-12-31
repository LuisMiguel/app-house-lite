package com.apphouse.mailfilters.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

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
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterExecution;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionSettings;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.mailfilters.domain.processor.MailProcessorCatalog;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import com.apphouse.mailfilters.domain.processor.ProcessorPassword;
import com.apphouse.mailfilters.domain.service.MailMatcher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

class MailFilterRunProcessorTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant HOUR_AGO = NOW.minusSeconds(3600);
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final MailFilterExecutionSettings SETTINGS =
            new MailFilterExecutionSettings(3, Duration.ofMinutes(5), Duration.ofHours(1));
    private static final Long FILTER_ID = 1L;
    private static final Long ACCOUNT_ID = 10L;
    private static final Long RUN_ID = 500L;

    private final MailFilterRepository filterRepository = mock(MailFilterRepository.class);
    private final MailAccountRepository accountRepository = mock(MailAccountRepository.class);
    private final MailMessageRepository messageRepository = mock(MailMessageRepository.class);
    private final MailAttachmentRepository attachmentRepository =
            mock(MailAttachmentRepository.class);
    private final MailAttachmentStoragePort storage = mock(MailAttachmentStoragePort.class);
    private final MailAttachmentDownloadUseCase downloadUseCase =
            mock(MailAttachmentDownloadUseCase.class);
    private final MailMatcher matcher = mock(MailMatcher.class);
    private final MailProcessorCatalog catalog = mock(MailProcessorCatalog.class);
    private final MailProcessor processor = mock(MailProcessor.class);
    private final MailFilterExecutionRepository executionRepository =
            mock(MailFilterExecutionRepository.class);
    private final MailFilterRunRepository runRepository = mock(MailFilterRunRepository.class);
    private final TokenCipher tokenCipher = mock(TokenCipher.class);
    private final MailFilterRunProcessor service = new MailFilterRunProcessor(
            filterRepository,
            accountRepository,
            messageRepository,
            attachmentRepository,
            storage,
            downloadUseCase,
            matcher,
            catalog,
            executionRepository,
            runRepository,
            SETTINGS,
            tokenCipher,
            CLOCK);

    private MailFilter filter;
    private MailAccount account;
    private MailFilterRun scheduledRun;

    @BeforeEach
    void setUp() {
        filter = filter(true);
        account = account(MailAccountStatus.CONNECTED);
        scheduledRun = new MailFilterRun(
                RUN_ID, FILTER_ID, NOW.minusSeconds(60), null, MailFilterRunTrigger.SCHEDULED,
                null, 0, 0, null);
        given(runRepository.findById(RUN_ID)).willReturn(Optional.of(scheduledRun));
        given(filterRepository.findActiveById(FILTER_ID)).willReturn(Optional.of(filter));
        given(accountRepository.findById(ACCOUNT_ID)).willReturn(Optional.of(account));
        given(catalog.findByCode("EXAMPLE_A")).willReturn(Optional.of(processor));
        given(messageRepository.findAttachmentsByMessageId(any())).willReturn(List.of());
        given(executionRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));
        given(runRepository.finishRun(any())).willAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void processesNewMatchToProcessedAndFinishesRunSuccess() {
        MailMessageRecord message = message(50L);
        given(matcher.findMatches(filter, 0, 100))
                .willReturn(new MailMatchPage(List.of(message), 0, 100, 1, 1));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        ArgumentCaptor<MailFilterExecution> executions =
                ArgumentCaptor.forClass(MailFilterExecution.class);
        verify(executionRepository, times(2)).save(executions.capture());
        assertThat(executions.getAllValues().get(0).status())
                .isEqualTo(MailFilterExecutionStatus.PENDING);
        assertThat(executions.getAllValues().get(0).attempts()).isZero();
        assertThat(executions.getAllValues().get(0).nextAttemptAt()).isEqualTo(NOW);
        MailFilterExecution processed = executions.getAllValues().get(1);
        assertThat(processed.status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(processed.attempts()).isEqualTo(1);
        assertThat(processed.processedAt()).isEqualTo(NOW);
        assertThat(processed.lastError()).isNull();
        assertThat(processed.nextAttemptAt()).isNull();

        ArgumentCaptor<MailProcessingContext> context =
                ArgumentCaptor.forClass(MailProcessingContext.class);
        verify(processor).process(context.capture());
        assertThat(context.getValue().message()).isEqualTo(message);
        assertThat(context.getValue().ownerGroupId()).isEqualTo(99L);
        assertThat(context.getValue().filter()).isSameAs(filter);
        assertThat(context.getValue().attachments()).isEmpty();

        MailFilterRun finished = capturedFinishedRun();
        assertThat(finished.id()).isEqualTo(RUN_ID);
        assertThat(finished.filterId()).isEqualTo(FILTER_ID);
        assertThat(finished.trigger()).isEqualTo(MailFilterRunTrigger.SCHEDULED);
        assertThat(finished.finishedAt()).isEqualTo(NOW);
        assertThat(finished.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(finished.processedCount()).isEqualTo(1);
        assertThat(finished.errorCount()).isZero();
    }

    @Test
    void skipsProcessedFailedAndNotDuePairsButProcessesBoundaryAndNullNextAttempt() {
        given(matcher.findMatches(filter, 0, 100)).willReturn(new MailMatchPage(
                List.of(message(50L), message(51L), message(52L), message(53L), message(54L)),
                0, 100, 5, 1));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.of(new MailFilterExecution(
                FILTER_ID, 50L, MailFilterExecutionStatus.PROCESSED, 1, null, HOUR_AGO, null, HOUR_AGO)));
        given(executionRepository.find(FILTER_ID, 51L)).willReturn(Optional.of(new MailFilterExecution(
                FILTER_ID, 51L, MailFilterExecutionStatus.FAILED, 3, "failure", HOUR_AGO, null, null)));
        given(executionRepository.find(FILTER_ID, 52L)).willReturn(Optional.of(new MailFilterExecution(
                FILTER_ID, 52L, MailFilterExecutionStatus.ERROR, 1, "failure", HOUR_AGO,
                NOW.plusSeconds(1), null)));
        given(executionRepository.find(FILTER_ID, 53L)).willReturn(Optional.of(new MailFilterExecution(
                FILTER_ID, 53L, MailFilterExecutionStatus.PENDING, 0, null, null, NOW, null)));
        given(executionRepository.find(FILTER_ID, 54L)).willReturn(Optional.of(new MailFilterExecution(
                FILTER_ID, 54L, MailFilterExecutionStatus.ERROR, 1, "failure", HOUR_AGO, null, null)));
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        ArgumentCaptor<MailProcessingContext> contexts =
                ArgumentCaptor.forClass(MailProcessingContext.class);
        verify(processor, times(2)).process(contexts.capture());
        assertThat(contexts.getAllValues())
                .extracting(context -> context.message().id())
                .containsExactly(53L, 54L);
        MailFilterRun finished = capturedFinishedRun();
        assertThat(finished.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(finished.processedCount()).isEqualTo(2);
        assertThat(finished.errorCount()).isZero();
    }

    @Test
    void retriesWithGrowingDelayAndMovesToFailedAtMaxAttempts() {
        given(matcher.findMatches(filter, 0, 100)).willReturn(
                new MailMatchPage(List.of(message(50L), message(51L)), 0, 100, 2, 1));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.of(new MailFilterExecution(
                FILTER_ID, 50L, MailFilterExecutionStatus.ERROR, 1, "first", HOUR_AGO, NOW, null)));
        given(executionRepository.find(FILTER_ID, 51L)).willReturn(Optional.of(new MailFilterExecution(
                FILTER_ID, 51L, MailFilterExecutionStatus.ERROR, 2, "second", HOUR_AGO, NOW, null)));
        given(processor.process(any())).willReturn(ProcessingResult.failure("FAILED_REASON"));

        service.process(RUN_ID, null);

        ArgumentCaptor<MailFilterExecution> saved =
                ArgumentCaptor.forClass(MailFilterExecution.class);
        verify(executionRepository, times(2)).save(saved.capture());
        MailFilterExecution retry = saved.getAllValues().get(0);
        assertThat(retry.messageId()).isEqualTo(50L);
        assertThat(retry.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(retry.attempts()).isEqualTo(2);
        assertThat(retry.lastError()).isEqualTo("FAILED_REASON");
        assertThat(retry.nextAttemptAt()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
        MailFilterExecution exhausted = saved.getAllValues().get(1);
        assertThat(exhausted.messageId()).isEqualTo(51L);
        assertThat(exhausted.status()).isEqualTo(MailFilterExecutionStatus.FAILED);
        assertThat(exhausted.attempts()).isEqualTo(3);
        assertThat(exhausted.lastError()).isEqualTo("FAILED_REASON");
        assertThat(exhausted.nextAttemptAt()).isNull();
        MailFilterRun finished = capturedFinishedRun();
        assertThat(finished.result()).isEqualTo(MailFilterRunResult.FAILED);
        assertThat(finished.processedCount()).isEqualTo(2);
        assertThat(finished.errorCount()).isEqualTo(2);
    }

    @Test
    void firstFailureWaitsRetryBaseDelay() {
        given(matcher.findMatches(filter, 0, 100))
                .willReturn(new MailMatchPage(List.of(message(50L)), 0, 100, 1, 1));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(processor.process(any())).willReturn(ProcessingResult.failure("FAILED_REASON"));

        service.process(RUN_ID, null);

        ArgumentCaptor<MailFilterExecution> saved =
                ArgumentCaptor.forClass(MailFilterExecution.class);
        verify(executionRepository, times(2)).save(saved.capture());
        MailFilterExecution failed = saved.getAllValues().get(1);
        assertThat(failed.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(failed.attempts()).isEqualTo(1);
        assertThat(failed.nextAttemptAt()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
        assertThat(capturedFinishedRun().result()).isEqualTo(MailFilterRunResult.FAILED);
    }

    @Test
    void convertsProcessorExceptionAndNullResultToStableReasonsWithoutContent() {
        given(matcher.findMatches(filter, 0, 100)).willReturn(
                new MailMatchPage(List.of(message(50L), message(51L)), 0, 100, 2, 1));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(executionRepository.find(FILTER_ID, 51L)).willReturn(Optional.empty());
        given(processor.process(any())).willAnswer(invocation -> {
            MailProcessingContext context = invocation.getArgument(0);
            if (Long.valueOf(50L).equals(context.message().id())) {
                throw new IllegalStateException("secret subject content");
            }
            return null;
        });

        service.process(RUN_ID, null);

        ArgumentCaptor<MailFilterExecution> saved =
                ArgumentCaptor.forClass(MailFilterExecution.class);
        verify(executionRepository, times(4)).save(saved.capture());
        List<MailFilterExecution> errors = saved.getAllValues().stream()
                .filter(execution -> execution.status() == MailFilterExecutionStatus.ERROR)
                .toList();
        assertThat(errors).hasSize(2);
        assertThat(errors.get(0).lastError()).isEqualTo("PROCESSOR_EXCEPTION");
        assertThat(errors.get(1).lastError()).isEqualTo("PROCESSOR_INVALID_RESULT");
        assertThat(errors).allSatisfy(execution -> {
            assertThat(execution.attempts()).isEqualTo(1);
            assertThat(execution.lastError()).doesNotContain("secret");
            assertThat(execution.nextAttemptAt()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
        });
        MailFilterRun finished = capturedFinishedRun();
        assertThat(finished.result()).isEqualTo(MailFilterRunResult.FAILED);
        assertThat(finished.processedCount()).isEqualTo(2);
        assertThat(finished.errorCount()).isEqualTo(2);
    }

    @Test
    void includesDownloadedAttachmentFromDiskWithoutDownloading() {
        given(matcher.findMatches(filter, 0, 100))
                .willReturn(new MailMatchPage(List.of(message(50L)), 0, 100, 1, 1));
        MailAttachmentRecord downloaded = attachment(
                900L, 50L, MailAttachmentStatus.DOWNLOADED, "10/50/900.pdf");
        given(messageRepository.findAttachmentsByMessageId(50L))
                .willReturn(List.of(downloaded));
        given(storage.exists("10/50/900.pdf")).willReturn(true);
        given(storage.read("10/50/900.pdf")).willReturn(new byte[] {1, 2, 3});
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        verifyNoInteractions(downloadUseCase);
        ArgumentCaptor<MailProcessingContext> context =
                ArgumentCaptor.forClass(MailProcessingContext.class);
        verify(processor).process(context.capture());
        assertThat(context.getValue().attachments()).hasSize(1);
        MailAttachment attachment = context.getValue().attachments().get(0);
        assertThat(attachment.filename()).isEqualTo("factura.pdf");
        assertThat(attachment.mimeType()).isEqualTo("application/pdf");
        assertThat(attachment.content()).containsExactly(1, 2, 3);
        assertThat(capturedFinishedRun().result()).isEqualTo(MailFilterRunResult.SUCCESS);
    }

    @Test
    void downloadsMissingOrPurgedAttachmentsBeforeProcessing() {
        given(matcher.findMatches(filter, 0, 100)).willReturn(
                new MailMatchPage(List.of(message(50L), message(51L)), 0, 100, 2, 1));
        MailAttachmentRecord pending = attachment(
                900L, 50L, MailAttachmentStatus.NOT_DOWNLOADED, null);
        MailAttachmentRecord purged = attachment(
                901L, 51L, MailAttachmentStatus.PURGED, null);
        given(messageRepository.findAttachmentsByMessageId(50L)).willReturn(List.of(pending));
        given(messageRepository.findAttachmentsByMessageId(51L)).willReturn(List.of(purged));
        given(attachmentRepository.findAttachmentById(900L)).willReturn(Optional.of(
                attachment(900L, 50L, MailAttachmentStatus.DOWNLOADED, "10/50/900.pdf")));
        given(attachmentRepository.findAttachmentById(901L)).willReturn(Optional.of(
                attachment(901L, 51L, MailAttachmentStatus.DOWNLOADED, "10/51/901.pdf")));
        given(storage.exists(any())).willReturn(true);
        given(storage.read("10/50/900.pdf")).willReturn(new byte[] {4});
        given(storage.read("10/51/901.pdf")).willReturn(new byte[] {5});
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(executionRepository.find(FILTER_ID, 51L)).willReturn(Optional.empty());
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        verify(downloadUseCase).downloadIfNeeded(900L);
        verify(downloadUseCase).downloadIfNeeded(901L);
        verify(processor, times(2)).process(any());
        assertThat(capturedFinishedRun().result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(capturedFinishedRun().processedCount()).isEqualTo(2);
    }

    @Test
    void isolatesAttachmentFailureAndContinuesWithOtherMessages() {
        given(matcher.findMatches(filter, 0, 100)).willReturn(
                new MailMatchPage(List.of(message(50L), message(51L)), 0, 100, 2, 1));
        MailAttachmentRecord pending = attachment(
                900L, 50L, MailAttachmentStatus.NOT_DOWNLOADED, null);
        given(messageRepository.findAttachmentsByMessageId(50L)).willReturn(List.of(pending));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(executionRepository.find(FILTER_ID, 51L)).willReturn(Optional.empty());
        given(downloadUseCase.downloadIfNeeded(900L))
                .willThrow(new IllegalStateException("secret attachment bytes"));
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        ArgumentCaptor<MailProcessingContext> contexts =
                ArgumentCaptor.forClass(MailProcessingContext.class);
        verify(processor).process(contexts.capture());
        assertThat(contexts.getValue().message().id()).isEqualTo(51L);
        ArgumentCaptor<MailFilterExecution> saved =
                ArgumentCaptor.forClass(MailFilterExecution.class);
        verify(executionRepository, times(4)).save(saved.capture());
        MailFilterExecution failure = saved.getAllValues().stream()
                .filter(execution -> execution.status() == MailFilterExecutionStatus.ERROR)
                .findFirst()
                .orElseThrow();
        assertThat(failure.messageId()).isEqualTo(50L);
        assertThat(failure.lastError()).isEqualTo("ATTACHMENT_DOWNLOAD_FAILED");
        assertThat(failure.lastError()).doesNotContain("secret");
        assertThat(failure.nextAttemptAt()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
        MailFilterRun finished = capturedFinishedRun();
        assertThat(finished.result()).isEqualTo(MailFilterRunResult.PARTIAL);
        assertThat(finished.processedCount()).isEqualTo(2);
        assertThat(finished.errorCount()).isEqualTo(1);
    }

    @Test
    void failsAttachmentWhenDownloadedRecordRemainsUnavailable() {
        given(matcher.findMatches(filter, 0, 100))
                .willReturn(new MailMatchPage(List.of(message(50L)), 0, 100, 1, 1));
        MailAttachmentRecord pending = attachment(
                900L, 50L, MailAttachmentStatus.NOT_DOWNLOADED, null);
        given(messageRepository.findAttachmentsByMessageId(50L)).willReturn(List.of(pending));
        given(attachmentRepository.findAttachmentById(900L)).willReturn(Optional.of(
                attachment(900L, 50L, MailAttachmentStatus.ERROR, null)));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());

        service.process(RUN_ID, null);

        verify(processor, never()).process(any());
        ArgumentCaptor<MailFilterExecution> saved =
                ArgumentCaptor.forClass(MailFilterExecution.class);
        verify(executionRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues().get(1).lastError())
                .isEqualTo("ATTACHMENT_DOWNLOAD_FAILED");
        assertThat(capturedFinishedRun().result()).isEqualTo(MailFilterRunResult.FAILED);
    }

    @Test
    void failsAttachmentWhenDiskReadReturnsNull() {
        given(matcher.findMatches(filter, 0, 100))
                .willReturn(new MailMatchPage(List.of(message(50L)), 0, 100, 1, 1));
        MailAttachmentRecord downloaded = attachment(
                900L, 50L, MailAttachmentStatus.DOWNLOADED, "10/50/900.pdf");
        given(messageRepository.findAttachmentsByMessageId(50L))
                .willReturn(List.of(downloaded));
        given(storage.exists("10/50/900.pdf")).willReturn(true);
        given(storage.read("10/50/900.pdf")).willReturn(null);
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());

        service.process(RUN_ID, null);

        verify(processor, never()).process(any());
        ArgumentCaptor<MailFilterExecution> saved =
                ArgumentCaptor.forClass(MailFilterExecution.class);
        verify(executionRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues().get(1).lastError())
                .isEqualTo("ATTACHMENT_DOWNLOAD_FAILED");
    }

    @Test
    void processesSingleReprocessWithoutMatcher() {
        MailFilterRun manualRun = new MailFilterRun(
                RUN_ID, FILTER_ID, NOW.minusSeconds(60), null, MailFilterRunTrigger.MANUAL, 7L,
                0, 0, null);
        given(runRepository.findById(RUN_ID)).willReturn(Optional.of(manualRun));
        given(messageRepository.findById(50L)).willReturn(Optional.of(message(50L)));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.of(
                new MailFilterExecution(
                        FILTER_ID, 50L, MailFilterExecutionStatus.PENDING, 0, null, null, NOW,
                        null)));
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, 50L);

        verifyNoInteractions(matcher);
        ArgumentCaptor<MailFilterExecution> saved =
                ArgumentCaptor.forClass(MailFilterExecution.class);
        verify(executionRepository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(saved.getValue().attempts()).isEqualTo(1);
        MailFilterRun finished = capturedFinishedRun();
        assertThat(finished.trigger()).isEqualTo(MailFilterRunTrigger.MANUAL);
        assertThat(finished.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(finished.processedCount()).isEqualTo(1);
    }

    @Test
    void skipsSingleReprocessWhenMessageUnavailableOrExecutionMissing() {
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());

        given(messageRepository.findById(50L)).willReturn(Optional.empty());
        service.process(RUN_ID, 50L);

        given(messageRepository.findById(50L)).willReturn(Optional.of(
                new MailMessageRecord(
                        50L, 11L, "gmail-50", "thread-50", "sender@example.com",
                        List.of("dest@example.com"), "Factura luz", HOUR_AGO, NOW, false,
                        "snippet")));
        service.process(RUN_ID, 50L);

        given(messageRepository.findById(50L)).willReturn(Optional.of(message(50L)));
        service.process(RUN_ID, 50L);

        verifyNoInteractions(matcher);
        verify(processor, never()).process(any());
        verify(executionRepository, never()).save(any());
        ArgumentCaptor<MailFilterRun> finished =
                ArgumentCaptor.forClass(MailFilterRun.class);
        verify(runRepository, times(3)).finishRun(finished.capture());
        assertThat(finished.getAllValues()).allSatisfy(run -> {
            assertThat(run.result()).isEqualTo(MailFilterRunResult.SUCCESS);
            assertThat(run.processedCount()).isZero();
            assertThat(run.errorCount()).isZero();
        });
    }

    @Test
    void abortsRunWhenFilterMissingInactiveAccountDisconnectedOrProcessorMissing() {
        given(filterRepository.findActiveById(FILTER_ID)).willReturn(Optional.empty());
        service.process(RUN_ID, null);

        given(filterRepository.findActiveById(FILTER_ID))
                .willReturn(Optional.of(filter(false)));
        service.process(RUN_ID, null);

        given(filterRepository.findActiveById(FILTER_ID)).willReturn(Optional.of(filter));
        given(accountRepository.findById(ACCOUNT_ID))
                .willReturn(Optional.of(account(MailAccountStatus.ERROR)));
        service.process(RUN_ID, null);

        given(accountRepository.findById(ACCOUNT_ID)).willReturn(Optional.of(account));
        given(catalog.findByCode("EXAMPLE_A")).willReturn(Optional.empty());
        service.process(RUN_ID, null);

        ArgumentCaptor<MailFilterRun> finished =
                ArgumentCaptor.forClass(MailFilterRun.class);
        verify(runRepository, times(4)).finishRun(finished.capture());
        assertThat(finished.getAllValues()).allSatisfy(run -> {
            assertThat(run.finishedAt()).isEqualTo(NOW);
            assertThat(run.result()).isEqualTo(MailFilterRunResult.FAILED);
            assertThat(run.processedCount()).isZero();
            assertThat(run.errorCount()).isZero();
        });
        verifyNoInteractions(matcher, executionRepository);
    }

    @Test
    void skipsWhenRunNotFoundAndRejectsNullRunId() {
        given(runRepository.findById(999L)).willReturn(Optional.empty());
        service.process(999L, null);
        verify(runRepository, never()).finishRun(any());

        assertThatThrownBy(() -> service.process(null, null))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(matcher, executionRepository);
    }

    @Test
    void fatalFailureAbortsRunPreservingProcessedCounters() {
        given(matcher.findMatches(filter, 0, 100)).willReturn(
                new MailMatchPage(List.of(message(50L)), 0, 100, 1, 2));
        given(matcher.findMatches(filter, 1, 100))
                .willThrow(new IllegalStateException("boom"));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        verify(processor).process(any());
        MailFilterRun finished = capturedFinishedRun();
        assertThat(finished.finishedAt()).isEqualTo(NOW);
        assertThat(finished.result()).isEqualTo(MailFilterRunResult.FAILED);
        assertThat(finished.processedCount()).isEqualTo(1);
        assertThat(finished.errorCount()).isZero();
    }

    @Test
    void isolatesPairPersistenceFailureAndProcessesRemainingMessages() {
        given(matcher.findMatches(filter, 0, 100)).willReturn(
                new MailMatchPage(List.of(message(50L), message(51L)), 0, 100, 2, 1));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(executionRepository.find(FILTER_ID, 51L)).willReturn(Optional.empty());
        given(executionRepository.save(any())).willAnswer(invocation -> {
            MailFilterExecution execution = invocation.getArgument(0);
            if (Long.valueOf(50L).equals(execution.messageId())) {
                throw new IllegalStateException("db error");
            }
            return execution;
        });
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        ArgumentCaptor<MailProcessingContext> contexts =
                ArgumentCaptor.forClass(MailProcessingContext.class);
        verify(processor).process(contexts.capture());
        assertThat(contexts.getValue().message().id()).isEqualTo(51L);
        MailFilterRun finished = capturedFinishedRun();
        assertThat(finished.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(finished.processedCount()).isEqualTo(1);
        assertThat(finished.errorCount()).isZero();
    }

    @Test
    void abortPersistenceFailureIsLoggedButNotPropagated() {
        given(filterRepository.findActiveById(FILTER_ID)).willReturn(Optional.empty());
        given(runRepository.finishRun(any())).willThrow(new IllegalStateException("db down"));

        assertThatCode(() -> service.process(RUN_ID, null)).doesNotThrowAnyException();
        verify(runRepository).finishRun(any());
    }

    @Test
    void handlesNullAttachmentListAsNoAttachments() {
        given(matcher.findMatches(filter, 0, 100))
                .willReturn(new MailMatchPage(List.of(message(50L)), 0, 100, 1, 1));
        given(messageRepository.findAttachmentsByMessageId(50L)).willReturn(null);
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        ArgumentCaptor<MailProcessingContext> context =
                ArgumentCaptor.forClass(MailProcessingContext.class);
        verify(processor).process(context.capture());
        assertThat(context.getValue().attachments()).isEmpty();
    }

    @Test
    void exposesAbsentPasswordWithoutDecryptingWhenFilterHasNoPassword() {
        given(matcher.findMatches(filter, 0, 100))
                .willReturn(new MailMatchPage(List.of(message(50L)), 0, 100, 1, 1));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        ArgumentCaptor<MailProcessingContext> context =
                ArgumentCaptor.forClass(MailProcessingContext.class);
        verify(processor).process(context.capture());
        assertThat(context.getValue().processorPassword().state())
                .isEqualTo(ProcessorPassword.State.ABSENT);
        assertThatThrownBy(() -> context.getValue().processorPassword().reveal())
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(tokenCipher);
    }

    @Test
    void decryptsPasswordOncePerRunAndExposesPresentRedactedToEveryContext() {
        String encrypted = "cifrado-centinela";
        String secret = "secreto-centinela";
        MailFilter securedFilter = securedFilter(encrypted);
        given(filterRepository.findActiveById(FILTER_ID)).willReturn(Optional.of(securedFilter));
        given(tokenCipher.decrypt(encrypted)).willReturn(secret);
        given(matcher.findMatches(securedFilter, 0, 100))
                .willReturn(new MailMatchPage(List.of(message(50L), message(51L)), 0, 100, 2, 1));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(executionRepository.find(FILTER_ID, 51L)).willReturn(Optional.empty());
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        ArgumentCaptor<MailProcessingContext> contexts =
                ArgumentCaptor.forClass(MailProcessingContext.class);
        verify(processor, times(2)).process(contexts.capture());
        for (MailProcessingContext context : contexts.getAllValues()) {
            assertThat(context.processorPassword().state())
                    .isEqualTo(ProcessorPassword.State.PRESENT);
            assertThat(context.processorPassword().isPresent()).isTrue();
            assertThat(context.processorPassword().reveal()).isEqualTo(secret);
            assertThat(context.processorPassword().toString())
                    .contains("REDACTED")
                    .doesNotContain(secret);
            assertThat(context.toString()).doesNotContain(secret);
        }
        verify(tokenCipher, times(1)).decrypt(encrypted);
    }

    @Test
    void marksPasswordUnavailableWhenDecryptionFailsWithoutLeakingContent() {
        String encrypted = "cifrado-centinela";
        String secret = "secreto-centinela";
        MailFilter securedFilter = securedFilter(encrypted);
        given(filterRepository.findActiveById(FILTER_ID)).willReturn(Optional.of(securedFilter));
        given(tokenCipher.decrypt(encrypted))
                .willThrow(new IllegalStateException("error con " + secret));
        given(matcher.findMatches(securedFilter, 0, 100))
                .willReturn(new MailMatchPage(List.of(message(50L), message(51L)), 0, 100, 2, 1));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(executionRepository.find(FILTER_ID, 51L)).willReturn(Optional.empty());
        given(processor.process(any())).willReturn(ProcessingResult.success());
        ListAppender<ILoggingEvent> appender = attachAppender();

        service.process(RUN_ID, null);

        ArgumentCaptor<MailProcessingContext> contexts =
                ArgumentCaptor.forClass(MailProcessingContext.class);
        verify(processor, times(2)).process(contexts.capture());
        for (MailProcessingContext context : contexts.getAllValues()) {
            assertThat(context.processorPassword().state())
                    .isEqualTo(ProcessorPassword.State.UNAVAILABLE);
            assertThat(context.processorPassword().isPresent()).isFalse();
            assertThat(context.processorPassword().toString()).doesNotContain(secret);
            assertThatThrownBy(() -> context.processorPassword().reveal())
                    .isInstanceOf(IllegalStateException.class);
        }
        verify(tokenCipher, times(1)).decrypt(encrypted);
        assertThat(appender.list)
                .extracting(ILoggingEvent::getFormattedMessage)
                .anySatisfy(message -> assertThat(message)
                        .contains("filterId=" + FILTER_ID)
                        .contains("IllegalStateException")
                        .doesNotContain(secret));
        assertThat(appender.list)
                .extracting(ILoggingEvent::getFormattedMessage)
                .allSatisfy(message -> assertThat(message).doesNotContain(secret));
    }

    @Test
    void marksPasswordUnavailableWhenDecryptionReturnsBlank() {
        String encrypted = "cifrado-centinela";
        MailFilter securedFilter = securedFilter(encrypted);
        given(filterRepository.findActiveById(FILTER_ID)).willReturn(Optional.of(securedFilter));
        given(tokenCipher.decrypt(encrypted)).willReturn("");
        given(matcher.findMatches(securedFilter, 0, 100))
                .willReturn(new MailMatchPage(List.of(message(50L)), 0, 100, 1, 1));
        given(executionRepository.find(FILTER_ID, 50L)).willReturn(Optional.empty());
        given(processor.process(any())).willReturn(ProcessingResult.success());

        service.process(RUN_ID, null);

        ArgumentCaptor<MailProcessingContext> context =
                ArgumentCaptor.forClass(MailProcessingContext.class);
        verify(processor).process(context.capture());
        assertThat(context.getValue().processorPassword().state())
                .isEqualTo(ProcessorPassword.State.UNAVAILABLE);
    }

    private static ListAppender<ILoggingEvent> attachAppender() {
        Logger logger = (Logger) LoggerFactory.getLogger(MailFilterRunProcessor.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private static MailFilter securedFilter(String encryptedPassword) {
        MailFilterCriteria criteria = new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "factura"), null, null, null, null);
        return new MailFilter(
                FILTER_ID, ACCOUNT_ID, "Factura luz", null, criteria, "EXAMPLE_A",
                encryptedPassword, 5, true, false, NOW, 0);
    }

    private MailFilterRun capturedFinishedRun() {
        ArgumentCaptor<MailFilterRun> captor = ArgumentCaptor.forClass(MailFilterRun.class);
        verify(runRepository).finishRun(captor.capture());
        return captor.getValue();
    }

    private static MailFilter filter(boolean active) {
        MailFilterCriteria criteria = new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "factura"), null, null, null, null);
        return new MailFilter(
                FILTER_ID, ACCOUNT_ID, "Factura luz", null, criteria, "EXAMPLE_A", 5, active,
                false, NOW, 0);
    }

    private static MailAccount account(MailAccountStatus status) {
        return new MailAccount(
                ACCOUNT_ID, "Cuenta", "account@example.com", null, 99L, status, null, null, null,
                null, NOW, 0);
    }

    private static MailMessageRecord message(Long id) {
        return new MailMessageRecord(
                id, ACCOUNT_ID, "gmail-" + id, "thread-" + id, "sender@example.com",
                List.of("dest@example.com"), "Factura luz", HOUR_AGO, NOW, true, "snippet");
    }

    private static MailAttachmentRecord attachment(
            Long id, Long messageId, MailAttachmentStatus status, String localPath) {
        return new MailAttachmentRecord(
                id, messageId, "part-" + id, null, "factura.pdf", "application/pdf", 3L,
                "abc", localPath, status, status == MailAttachmentStatus.DOWNLOADED ? NOW : null,
                status == MailAttachmentStatus.ERROR ? "GMAIL_DOWNLOAD_FAILED" : null);
    }
}
