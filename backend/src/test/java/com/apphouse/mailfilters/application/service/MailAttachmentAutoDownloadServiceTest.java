package com.apphouse.mailfilters.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachmentDownloadOutcome;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLock;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.service.MailMatcher;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MailAttachmentAutoDownloadServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final long ACCOUNT_ID = 7L;
    private static final long MESSAGE_ID = 11L;
    private static final long SECOND_MESSAGE_ID = 12L;

    private final MailAccountRepository accountRepository = mock(MailAccountRepository.class);
    private final MailFilterRepository filterRepository = mock(MailFilterRepository.class);
    private final MailMatcher mailMatcher = mock(MailMatcher.class);
    private final MailMessageRepository messageRepository = mock(MailMessageRepository.class);
    private final MailAttachmentLockPort lockPort = mock(MailAttachmentLockPort.class);
    private final MailAttachmentDownloadUseCase downloadUseCase =
            mock(MailAttachmentDownloadUseCase.class);
    private final MailAttachmentLock lock = mock(MailAttachmentLock.class);
    private final MailAttachmentAutoDownloadService service =
            new MailAttachmentAutoDownloadService(
                    accountRepository,
                    filterRepository,
                    mailMatcher,
                    messageRepository,
                    lockPort,
                    downloadUseCase);

    @BeforeEach
    void setUp() {
        given(accountRepository.findByStatus(MailAccountStatus.CONNECTED))
                .willReturn(List.of(account(ACCOUNT_ID)));
        given(lockPort.tryLockAccount(ACCOUNT_ID)).willReturn(Optional.of(lock));
    }

    @Test
    void downloadsOnlyPendingAttachmentsMatchingActiveFiltersAndDeduplicates() {
        MailFilter filter = filter(1L, ACCOUNT_ID);
        MailFilter secondFilter = filter(2L, ACCOUNT_ID);
        given(filterRepository.findActiveByAccountId(ACCOUNT_ID))
                .willReturn(List.of(filter, secondFilter));
        given(mailMatcher.findMatches(eq(filter), eq(0), eq(100)))
                .willReturn(page(0, 1, message(MESSAGE_ID)));
        given(mailMatcher.findMatches(eq(secondFilter), eq(0), eq(100)))
                .willReturn(page(0, 1, message(MESSAGE_ID)));
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID))
                .willReturn(List.of(
                        attachment(1L, MailAttachmentStatus.DOWNLOADED),
                        attachment(2L, MailAttachmentStatus.NOT_DOWNLOADED),
                        attachment(3L, MailAttachmentStatus.ERROR),
                        attachment(4L, MailAttachmentStatus.PURGED)));
        given(downloadUseCase.downloadIfNeeded(2L))
                .willReturn(MailAttachmentDownloadOutcome.DOWNLOADED);
        given(downloadUseCase.downloadIfNeeded(3L))
                .willReturn(MailAttachmentDownloadOutcome.SKIPPED);
        given(downloadUseCase.downloadIfNeeded(4L))
                .willReturn(MailAttachmentDownloadOutcome.ERROR);

        int downloaded = service.downloadPendingMatches();

        assertThat(downloaded).isEqualTo(1);
        verify(downloadUseCase, times(1)).downloadIfNeeded(2L);
        verify(downloadUseCase, times(1)).downloadIfNeeded(3L);
        verify(downloadUseCase, times(1)).downloadIfNeeded(4L);
        verify(downloadUseCase, never()).downloadIfNeeded(1L);
        verify(lock).close();
    }

    @Test
    void paginatesAllPagesOfMatches() {
        MailFilter filter = filter(1L, ACCOUNT_ID);
        given(filterRepository.findActiveByAccountId(ACCOUNT_ID)).willReturn(List.of(filter));
        given(mailMatcher.findMatches(filter, 0, 100))
                .willReturn(new MailMatchPage(
                        List.of(message(MESSAGE_ID)), 0, 100, 2, 2));
        given(mailMatcher.findMatches(filter, 1, 100))
                .willReturn(new MailMatchPage(
                        List.of(message(SECOND_MESSAGE_ID)), 1, 100, 2, 2));
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID))
                .willReturn(List.of(attachment(21L, MailAttachmentStatus.NOT_DOWNLOADED)));
        given(messageRepository.findAttachmentsByMessageId(SECOND_MESSAGE_ID))
                .willReturn(List.of(attachment(22L, MailAttachmentStatus.PURGED)));
        given(downloadUseCase.downloadIfNeeded(any()))
                .willReturn(MailAttachmentDownloadOutcome.DOWNLOADED);

        int downloaded = service.downloadPendingMatches();

        assertThat(downloaded).isEqualTo(2);
        verify(downloadUseCase).downloadIfNeeded(21L);
        verify(downloadUseCase).downloadIfNeeded(22L);
        verify(mailMatcher).findMatches(filter, 1, 100);
    }

    @Test
    void skipsAccountWhenAccountLockIsHeldAndProcessesNextAccount() {
        MailFilter filter = filter(1L, ACCOUNT_ID);
        given(accountRepository.findByStatus(MailAccountStatus.CONNECTED))
                .willReturn(List.of(account(ACCOUNT_ID), account(8L)));
        given(lockPort.tryLockAccount(ACCOUNT_ID)).willReturn(Optional.empty());
        given(lockPort.tryLockAccount(8L)).willReturn(Optional.of(lock));
        given(filterRepository.findActiveByAccountId(8L)).willReturn(List.of(filter));
        given(mailMatcher.findMatches(filter, 0, 100))
                .willReturn(page(0, 1, message(MESSAGE_ID)));
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID))
                .willReturn(List.of(attachment(21L, MailAttachmentStatus.NOT_DOWNLOADED)));
        given(downloadUseCase.downloadIfNeeded(21L))
                .willReturn(MailAttachmentDownloadOutcome.DOWNLOADED);

        assertThat(service.downloadPendingMatches()).isEqualTo(1);

        verify(filterRepository, never()).findActiveByAccountId(ACCOUNT_ID);
        verify(lockPort, never()).tryLockAccount(null);
        verify(lock).close();
    }

    @Test
    void isolatesFilterAndAttachmentFailures() {
        MailFilter failingFilter = filter(1L, ACCOUNT_ID);
        MailFilter okFilter = filter(2L, ACCOUNT_ID);
        given(filterRepository.findActiveByAccountId(ACCOUNT_ID))
                .willReturn(List.of(failingFilter, okFilter));
        given(mailMatcher.findMatches(eq(failingFilter), anyInt(), anyInt()))
                .willThrow(new IllegalStateException("filter failure"));
        given(mailMatcher.findMatches(okFilter, 0, 100))
                .willReturn(page(0, 1, message(MESSAGE_ID)));
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID))
                .willReturn(List.of(
                        attachment(21L, MailAttachmentStatus.NOT_DOWNLOADED),
                        attachment(22L, MailAttachmentStatus.NOT_DOWNLOADED)));
        given(downloadUseCase.downloadIfNeeded(21L))
                .willThrow(new RuntimeException("download failure"));
        given(downloadUseCase.downloadIfNeeded(22L))
                .willReturn(MailAttachmentDownloadOutcome.DOWNLOADED);

        assertThat(service.downloadPendingMatches()).isEqualTo(1);
        verify(downloadUseCase).downloadIfNeeded(21L);
        verify(downloadUseCase).downloadIfNeeded(22L);
        verify(lock).close();
    }

    @Test
    void accountFailureIsCaughtAndLockReleased() {
        given(filterRepository.findActiveByAccountId(ACCOUNT_ID))
                .willThrow(new IllegalStateException("db down"));

        assertThat(service.downloadPendingMatches()).isZero();
        verify(lock).close();
    }

    @Test
    void noActiveFiltersDoesNothingAndNullAccountsReturnsZero() {
        given(filterRepository.findActiveByAccountId(ACCOUNT_ID)).willReturn(List.of());

        assertThat(service.downloadPendingMatches()).isZero();
        verifyNoInteractions(mailMatcher, messageRepository, downloadUseCase);
        verify(lock).close();

        given(accountRepository.findByStatus(MailAccountStatus.CONNECTED)).willReturn(null);
        assertThat(service.downloadPendingMatches()).isZero();
    }

    @Test
    void skipsEmptyPagesAndInvalidAccounts() {
        given(accountRepository.findByStatus(MailAccountStatus.CONNECTED))
                .willReturn(java.util.Arrays.asList(account(ACCOUNT_ID), null));
        MailFilter filter = filter(1L, ACCOUNT_ID);
        given(filterRepository.findActiveByAccountId(ACCOUNT_ID)).willReturn(List.of(filter));
        given(mailMatcher.findMatches(filter, 0, 100)).willReturn(page(0, 0));

        assertThat(service.downloadPendingMatches()).isZero();
        verifyNoInteractions(downloadUseCase);
        verify(lock).close();
    }

    @Test
    void validatesConstructorArguments() {
        assertThatThrownBy(() -> new MailAttachmentAutoDownloadService(
                null, filterRepository, mailMatcher, messageRepository, lockPort, downloadUseCase))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentAutoDownloadService(
                accountRepository, null, mailMatcher, messageRepository, lockPort, downloadUseCase))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentAutoDownloadService(
                accountRepository, filterRepository, null, messageRepository, lockPort,
                downloadUseCase))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentAutoDownloadService(
                accountRepository, filterRepository, mailMatcher, null, lockPort, downloadUseCase))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentAutoDownloadService(
                accountRepository, filterRepository, mailMatcher, messageRepository, null,
                downloadUseCase))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentAutoDownloadService(
                accountRepository, filterRepository, mailMatcher, messageRepository, lockPort,
                null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static MailAccount account(long id) {
        return new MailAccount(
                id, "Mail", "user@example.com", null, 3L, MailAccountStatus.CONNECTED,
                "encrypted", NOW.minusSeconds(100), null, null, NOW.minusSeconds(200), 1);
    }

    private static MailFilter filter(long id, long accountId) {
        return new MailFilter(
                id, accountId, "Facturas " + id, null,
                new MailFilterCriteria(
                        null, new TextCriterion(MatchMode.CONTAINS, "factura"),
                        null, null, null),
                "EXAMPLE_PROCESSOR", 5, true, false, NOW, 0);
    }

    private static MailMessageRecord message(long id) {
        return new MailMessageRecord(
                id, ACCOUNT_ID, "gmail-msg-" + id, "thread-1", "sender@example.com",
                List.of("recipient@example.com"), "Subject", NOW, NOW, true, "snippet");
    }

    private static MailAttachmentRecord attachment(long id, MailAttachmentStatus status) {
        return new MailAttachmentRecord(
                id, MESSAGE_ID, "part-" + id, "gmail-att-" + id, "invoice.pdf",
                "application/pdf", 3L, null, null, status, null, null);
    }

    private static MailMatchPage page(int page, int totalPages, MailMessageRecord... messages) {
        return new MailMatchPage(List.of(messages), page, 100, messages.length, totalPages);
    }
}
