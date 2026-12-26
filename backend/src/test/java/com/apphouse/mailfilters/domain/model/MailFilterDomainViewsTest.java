package com.apphouse.mailfilters.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MailFilterDomainViewsTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    @Test
    void executionViewValidatesRequiredFields() {
        MailFilterExecutionView view = new MailFilterExecutionView(
                2L, MailFilterExecutionStatus.PROCESSED, 1, null, NOW, null, NOW,
                "Subject", "sender@example.com", NOW);
        assertThat(view.messageId()).isEqualTo(2L);
        assertThat(view.status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(view.subject()).isEqualTo("Subject");

        assertThatThrownBy(() -> new MailFilterExecutionView(
                null, MailFilterExecutionStatus.PENDING, 0, null, null, NOW, null,
                null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterExecutionView(
                2L, null, 0, null, null, NOW, null, null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterExecutionView(
                2L, MailFilterExecutionStatus.PENDING, -1, null, null, NOW, null,
                null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pagesCopyContentAndAllowNullAsEmpty() {
        MailFilterExecutionPage executionPage = new MailFilterExecutionPage(null, 0, 20, 0, 0);
        assertThat(executionPage.content()).isEmpty();
        assertThat(executionPage.page()).isZero();
        assertThat(executionPage.size()).isEqualTo(20);
        assertThat(executionPage.totalElements()).isZero();
        assertThat(executionPage.totalPages()).isZero();

        List<MailFilterRun> mutable = new ArrayList<>();
        mutable.add(MailFilterRun.start(3L, MailFilterRunTrigger.SCHEDULED, null, NOW));
        MailFilterRunPage runPage = new MailFilterRunPage(mutable, 1, 10, 11, 2);
        mutable.clear();
        assertThat(runPage.content()).hasSize(1);
        assertThat(runPage.page()).isEqualTo(1);
        assertThat(runPage.size()).isEqualTo(10);
        assertThat(runPage.totalElements()).isEqualTo(11);
        assertThat(runPage.totalPages()).isEqualTo(2);
        assertThat(new MailFilterRunPage(null, 0, 20, 0, 0).content()).isEmpty();
    }

    @Test
    void summaryValidatesNonNegativeCounters() {
        MailFilterSummary summary = new MailFilterSummary(NOW, true, 1, 2, 3, 4);
        assertThat(summary.lastRunAt()).isEqualTo(NOW);
        assertThat(summary.running()).isTrue();
        assertThat(summary.pending()).isEqualTo(1);
        assertThat(summary.processed()).isEqualTo(2);
        assertThat(summary.error()).isEqualTo(3);
        assertThat(summary.failed()).isEqualTo(4);

        assertThatThrownBy(() -> new MailFilterSummary(NOW, false, -1, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterSummary(NOW, false, 0, -1, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterSummary(NOW, false, 0, 0, -1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterSummary(NOW, false, 0, 0, 0, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exceptionsCarryMessage() {
        assertThat(new MailFilterRunInProgressException("run busy").getMessage())
                .isEqualTo("run busy");
        assertThat(new MailFilterExecutionNotFoundException("missing").getMessage())
                .isEqualTo("missing");
    }
}
