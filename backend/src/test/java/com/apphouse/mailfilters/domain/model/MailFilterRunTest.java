package com.apphouse.mailfilters.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class MailFilterRunTest {

    private static final Instant START = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant END = Instant.parse("2026-12-26T10:05:00Z");

    @Test
    void startScheduledAndManualRuns() {
        MailFilterRun scheduled = MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, null, START);

        assertThat(scheduled.id()).isNull();
        assertThat(scheduled.filterId()).isEqualTo(3L);
        assertThat(scheduled.startedAt()).isEqualTo(START);
        assertThat(scheduled.finishedAt()).isNull();
        assertThat(scheduled.trigger()).isEqualTo(MailFilterRunTrigger.SCHEDULED);
        assertThat(scheduled.actorId()).isNull();
        assertThat(scheduled.processedCount()).isZero();
        assertThat(scheduled.errorCount()).isZero();
        assertThat(scheduled.result()).isNull();

        MailFilterRun manual = MailFilterRun.start(
                3L, MailFilterRunTrigger.MANUAL, 9L, START);
        assertThat(manual.actorId()).isEqualTo(9L);
    }

    @Test
    void finishComputesSuccessPartialAndFailedResults() {
        MailFilterRun started = MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, null, START);

        MailFilterRun success = started.finish(END, 4, 0);
        assertThat(success.finishedAt()).isEqualTo(END);
        assertThat(success.processedCount()).isEqualTo(4);
        assertThat(success.errorCount()).isZero();
        assertThat(success.result()).isEqualTo(MailFilterRunResult.SUCCESS);

        MailFilterRun empty = started.finish(END, 0, 0);
        assertThat(empty.result()).isEqualTo(MailFilterRunResult.SUCCESS);

        MailFilterRun partial = started.finish(END, 4, 1);
        assertThat(partial.result()).isEqualTo(MailFilterRunResult.PARTIAL);

        MailFilterRun failed = started.finish(END, 4, 4);
        assertThat(failed.result()).isEqualTo(MailFilterRunResult.FAILED);
    }

    @Test
    void finishAbortedSetsFailedAndKeepsCounts() {
        MailFilterRun run = new MailFilterRun(
                5L, 3L, START, null, MailFilterRunTrigger.MANUAL, 9L, 4, 1, null);

        MailFilterRun aborted = run.finishAborted(END);

        assertThat(aborted.id()).isEqualTo(5L);
        assertThat(aborted.finishedAt()).isEqualTo(END);
        assertThat(aborted.processedCount()).isEqualTo(4);
        assertThat(aborted.errorCount()).isEqualTo(1);
        assertThat(aborted.result()).isEqualTo(MailFilterRunResult.FAILED);
    }

    @Test
    void validatesTriggerActorCountsAndFinishedResultCoherence() {
        assertThatThrownBy(() -> MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, 9L, START))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilterRun.start(
                3L, MailFilterRunTrigger.MANUAL, null, START))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilterRun.start(null, MailFilterRunTrigger.SCHEDULED, null, START))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterRun(
                1L, 3L, START, null, null, null, 0, 0, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterRun(
                1L, 3L, START, null, MailFilterRunTrigger.SCHEDULED, null, -1, 0, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterRun(
                1L, 3L, START, null, MailFilterRunTrigger.SCHEDULED, null, 1, -1, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterRun(
                1L, 3L, START, null, MailFilterRunTrigger.SCHEDULED, null, 1, 2, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterRun(
                1L, 3L, START, END, MailFilterRunTrigger.SCHEDULED, null, 0, 0, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterRun(
                1L, 3L, START, null, MailFilterRunTrigger.SCHEDULED, null, 0, 0,
                MailFilterRunResult.SUCCESS))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, null, START).finish(null, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, null, START).finish(END, 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, null, START).finishAborted(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
