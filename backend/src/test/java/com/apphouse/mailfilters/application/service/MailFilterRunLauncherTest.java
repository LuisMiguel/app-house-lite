package com.apphouse.mailfilters.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunInProgressException;
import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunAsyncExecutor;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunLock;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunLockPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MailFilterRunLauncherTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final MailFilterRunRepository runRepository = mock(MailFilterRunRepository.class);
    private final MailFilterRunLockPort lockPort = mock(MailFilterRunLockPort.class);
    private final MailFilterRunAsyncExecutor asyncExecutor = mock(MailFilterRunAsyncExecutor.class);
    private final MailFilterRunProcessor processor = mock(MailFilterRunProcessor.class);
    private final MailFilterRunLock lock = mock(MailFilterRunLock.class);
    private final AtomicReference<Runnable> submittedTask = new AtomicReference<>();
    private final MailFilterRunLauncher launcher = new MailFilterRunLauncher(
            runRepository, lockPort, asyncExecutor, processor, CLOCK);

    @BeforeEach
    void setUp() {
        given(lockPort.tryLock(1L)).willReturn(Optional.of(lock));
        given(runRepository.findUnfinishedByFilterId(any())).willReturn(List.of());
        given(runRepository.startRun(any())).willAnswer(invocation -> {
            MailFilterRun run = invocation.getArgument(0);
            return new MailFilterRun(
                    500L, run.filterId(), run.startedAt(), null, run.trigger(), run.actorId(),
                    0, 0, null);
        });
        given(runRepository.finishRun(any())).willAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void launchesManualRunSubmitsTaskAndReleasesLockAfterTask() {
        MailFilterRunLauncher.LaunchResult<Void> result =
                launcher.launchManual(1L, 7L);

        assertThat(result.run().id()).isEqualTo(500L);
        assertThat(result.run().trigger()).isEqualTo(MailFilterRunTrigger.MANUAL);
        assertThat(result.run().actorId()).isEqualTo(7L);
        assertThat(result.run().startedAt()).isEqualTo(NOW);
        assertThat(result.run().result()).isNull();

        ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(asyncExecutor).execute(taskCaptor.capture());
        verify(lock, never()).close();
        taskCaptor.getValue().run();
        verify(processor).process(500L, null);
        verify(lock).close();
    }

    @Test
    void launchesScheduledWhenGuardAllows() {
        Optional<MailFilterRun> run = launcher.launchScheduled(1L, () -> true);

        assertThat(run).isPresent();
        assertThat(run.get().trigger()).isEqualTo(MailFilterRunTrigger.SCHEDULED);
        assertThat(run.get().actorId()).isNull();
    }

    @Test
    void skipsScheduledWhenLockHeldOrGuardRejects() {
        given(lockPort.tryLock(1L)).willReturn(Optional.empty());
        assertThat(launcher.launchScheduled(1L, () -> true)).isEmpty();
        verify(runRepository, never()).startRun(any());

        given(lockPort.tryLock(1L)).willReturn(Optional.of(lock));
        assertThat(launcher.launchScheduled(1L, () -> false)).isEmpty();
        verify(lock).close();
        verify(runRepository, never()).startRun(any());
    }

    @Test
    void manualLaunchFailsWhenLockIsHeld() {
        given(lockPort.tryLock(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> launcher.launchManual(1L, 7L))
                .isInstanceOf(MailFilterRunInProgressException.class);
        verify(runRepository, never()).startRun(any());
        verify(lock, never()).close();
    }

    @Test
    void closesOrphanRunsBeforeStartingRun() {
        MailFilterRun orphan = new MailFilterRun(
                77L, 1L, NOW.minusSeconds(600), null, MailFilterRunTrigger.SCHEDULED, null,
                0, 0, null);
        given(runRepository.findUnfinishedByFilterId(1L)).willReturn(List.of(orphan));

        launcher.launchManual(1L, 7L);

        ArgumentCaptor<MailFilterRun> finished = ArgumentCaptor.forClass(MailFilterRun.class);
        verify(runRepository).finishRun(finished.capture());
        assertThat(finished.getValue().id()).isEqualTo(77L);
        assertThat(finished.getValue().finishedAt()).isEqualTo(NOW);
        assertThat(finished.getValue().result()).isEqualTo(MailFilterRunResult.FAILED);
        verify(runRepository).startRun(any());
    }

    @Test
    void executesActionUnderLockAndReturnsItsValue() {
        MailFilterRunLauncher.LaunchResult<Integer> result = launcher.launchManual(
                1L, 7L, 50L, now -> {
                    assertThat(now).isEqualTo(NOW);
                    return 4;
                });

        assertThat(result.actionResult()).isEqualTo(4);
        assertThat(result.run().id()).isEqualTo(500L);
    }

    @Test
    void closesRunAsFailedAndPropagatesWhenExecutorRejectsTask() {
        doThrow(new IllegalStateException("rejected")).when(asyncExecutor).execute(any());

        assertThatThrownBy(() -> launcher.launchManual(1L, 7L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("rejected");

        ArgumentCaptor<MailFilterRun> finished = ArgumentCaptor.forClass(MailFilterRun.class);
        verify(runRepository).finishRun(finished.capture());
        assertThat(finished.getValue().result()).isEqualTo(MailFilterRunResult.FAILED);
        assertThat(finished.getValue().finishedAt()).isEqualTo(NOW);
        verify(lock).close();
    }

    @Test
    void rejectionCleanupFailureDoesNotHideOriginalException() {
        doThrow(new IllegalStateException("rejected")).when(asyncExecutor).execute(any());
        doThrow(new IllegalStateException("db down")).when(runRepository).finishRun(any());

        assertThatThrownBy(() -> launcher.launchManual(1L, 7L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("rejected");
        verify(lock).close();
    }

    @Test
    void taskSwallowsProcessorFailureAndReleasesLock() {
        ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
        doThrow(new IllegalStateException("boom"))
                .when(processor).process(eq(500L), any());
        launcher.launchManual(1L, 7L);

        verify(asyncExecutor).execute(taskCaptor.capture());
        taskCaptor.getValue().run();
        verify(processor).process(500L, null);
        verify(lock).close();
    }

    @Test
    void rejectsNullFilterId() {
        assertThatThrownBy(() -> launcher.launchManual(null, 7L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
