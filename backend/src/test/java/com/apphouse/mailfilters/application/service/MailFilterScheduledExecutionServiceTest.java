package com.apphouse.mailfilters.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MailFilterScheduledExecutionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final MailFilterRepository filterRepository = mock(MailFilterRepository.class);
    private final MailAccountRepository accountRepository = mock(MailAccountRepository.class);
    private final MailFilterRunRepository runRepository = mock(MailFilterRunRepository.class);
    private final MailFilterRunLauncher launcher = mock(MailFilterRunLauncher.class);
    private final MailFilterScheduledExecutionService service =
            new MailFilterScheduledExecutionService(
                    filterRepository, accountRepository, runRepository, launcher, CLOCK);

    @BeforeEach
    void setUp() {
        given(accountRepository.findById(10L)).willReturn(Optional.of(account(10L, CONNECTED)));
        given(accountRepository.findById(20L)).willReturn(Optional.of(account(20L, ERROR)));
        given(runRepository.findLatestStartedAt(any())).willReturn(Optional.empty());
    }

    @Test
    void returnsZeroWhenThereAreNoActiveFilters() {
        given(filterRepository.findAllActive()).willReturn(List.of());
        assertThat(service.runDueFilters()).isZero();

        given(filterRepository.findAllActive()).willReturn(null);
        assertThat(service.runDueFilters()).isZero();
    }

    @Test
    void launchesOnlyActiveDueFiltersWithConnectedAccounts() {
        MailFilter due = filter(1L, 10L, 5, true);
        MailFilter notDue = filter(2L, 10L, 5, true);
        MailFilter notConnected = filter(3L, 20L, 5, true);
        MailFilter missingAccount = filter(4L, 999L, 5, true);
        given(filterRepository.findAllActive())
                .willReturn(Arrays.asList(due, null, notDue, notConnected, missingAccount));
        given(runRepository.findLatestStartedAt(1L)).willReturn(Optional.empty());
        given(runRepository.findLatestStartedAt(2L))
                .willReturn(Optional.of(NOW.minusSeconds(120)));
        MailFilterRun run = new MailFilterRun(
                500L, 1L, NOW, null, MailFilterRunTrigger.SCHEDULED, null, 0, 0, null);
        given(launcher.launchScheduled(eq(1L), any(BooleanSupplier.class)))
                .willReturn(Optional.of(run));

        int launched = service.runDueFilters();

        assertThat(launched).isEqualTo(1);
        verify(launcher).launchScheduled(eq(1L), any(BooleanSupplier.class));
        verify(launcher, never()).launchScheduled(eq(2L), any(BooleanSupplier.class));
        verify(launcher, never()).launchScheduled(eq(3L), any(BooleanSupplier.class));
        verify(launcher, never()).launchScheduled(eq(4L), any(BooleanSupplier.class));
    }

    @Test
    void launchesAtExactPeriodicityBoundary() {
        MailFilter filter = filter(1L, 10L, 5, true);
        given(filterRepository.findAllActive()).willReturn(List.of(filter));
        given(runRepository.findLatestStartedAt(1L))
                .willReturn(Optional.of(NOW.minusSeconds(300)));
        given(launcher.launchScheduled(eq(1L), any(BooleanSupplier.class)))
                .willReturn(Optional.of(new MailFilterRun(
                        1L, 1L, NOW, null, MailFilterRunTrigger.SCHEDULED, null, 0, 0, null)));

        assertThat(service.runDueFilters()).isEqualTo(1);
    }

    @Test
    void isolatedFailureDoesNotStopOtherFilters() {
        MailFilter first = filter(1L, 10L, 5, true);
        MailFilter second = filter(2L, 10L, 5, true);
        given(filterRepository.findAllActive()).willReturn(List.of(first, second));
        given(launcher.launchScheduled(eq(1L), any(BooleanSupplier.class)))
                .willThrow(new IllegalStateException("lock down"));
        given(launcher.launchScheduled(eq(2L), any(BooleanSupplier.class)))
                .willReturn(Optional.of(new MailFilterRun(
                        2L, 2L, NOW, null, MailFilterRunTrigger.SCHEDULED, null, 0, 0, null)));

        assertThat(service.runDueFilters()).isEqualTo(1);
    }

    @Test
    void skipsWhenLauncherReportsLockHeld() {
        MailFilter filter = filter(1L, 10L, 5, true);
        given(filterRepository.findAllActive()).willReturn(List.of(filter));
        given(launcher.launchScheduled(eq(1L), any(BooleanSupplier.class)))
                .willReturn(Optional.empty());

        assertThat(service.runDueFilters()).isZero();
    }

    @Test
    void revalidationUnderLockChecksFilterActiveAccountAndDue() {
        MailFilter filter = filter(1L, 10L, 5, true);
        given(filterRepository.findAllActive()).willReturn(List.of(filter));
        given(launcher.launchScheduled(eq(1L), any(BooleanSupplier.class)))
                .willReturn(Optional.empty());

        service.runDueFilters();

        ArgumentCaptor<BooleanSupplier> captor = ArgumentCaptor.forClass(BooleanSupplier.class);
        verify(launcher).launchScheduled(eq(1L), captor.capture());
        BooleanSupplier guard = captor.getValue();

        given(filterRepository.findActiveById(1L)).willReturn(Optional.empty());
        assertThat(guard.getAsBoolean()).isFalse();

        MailFilter inactive = filter(1L, 10L, 5, false);
        given(filterRepository.findActiveById(1L)).willReturn(Optional.of(inactive));
        assertThat(guard.getAsBoolean()).isFalse();

        given(filterRepository.findActiveById(1L)).willReturn(Optional.of(filter));
        given(accountRepository.findById(10L)).willReturn(Optional.of(account(10L, ERROR)));
        assertThat(guard.getAsBoolean()).isFalse();

        given(accountRepository.findById(10L)).willReturn(Optional.of(account(10L, CONNECTED)));
        given(runRepository.findLatestStartedAt(1L))
                .willReturn(Optional.of(NOW.minusSeconds(60)));
        assertThat(guard.getAsBoolean()).isFalse();

        given(runRepository.findLatestStartedAt(1L)).willReturn(Optional.empty());
        assertThat(guard.getAsBoolean()).isTrue();
    }

    private static final MailAccountStatus CONNECTED = MailAccountStatus.CONNECTED;
    private static final MailAccountStatus ERROR = MailAccountStatus.ERROR;

    private static MailFilter filter(Long id, Long accountId, int periodicity, boolean active) {
        MailFilterCriteria criteria = new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "factura"), null, null, null, null);
        return new MailFilter(
                id, accountId, "Filter " + id, null, criteria,
                "EXAMPLE_A", periodicity, active, false, NOW, 0);
    }

    private static MailAccount account(Long id, MailAccountStatus status) {
        return new MailAccount(
                id, "Cuenta " + id, "account" + id + "@example.com", null, 99L, status, null,
                null, null, null, NOW, 0);
    }
}
