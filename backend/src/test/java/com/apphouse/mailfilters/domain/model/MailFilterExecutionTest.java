package com.apphouse.mailfilters.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class MailFilterExecutionTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant NEXT = Instant.parse("2026-12-26T10:05:00Z");

    @Test
    void pendingFactoryStartsWithoutAttemptsOrError() {
        MailFilterExecution execution = MailFilterExecution.pending(1L, 2L, NOW);

        assertThat(execution.filterId()).isEqualTo(1L);
        assertThat(execution.messageId()).isEqualTo(2L);
        assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.PENDING);
        assertThat(execution.attempts()).isZero();
        assertThat(execution.lastError()).isNull();
        assertThat(execution.lastAttemptAt()).isNull();
        assertThat(execution.nextAttemptAt()).isEqualTo(NOW);
        assertThat(execution.processedAt()).isNull();
    }

    @Test
    void pendingForRetryClearsAttemptsErrorAndProcessedAt() {
        MailFilterExecution processed = MailFilterExecution.pending(1L, 2L, NOW)
                .processed(NOW, 2);

        MailFilterExecution retry = processed.pendingForRetry(NEXT);

        assertThat(retry.status()).isEqualTo(MailFilterExecutionStatus.PENDING);
        assertThat(retry.attempts()).isZero();
        assertThat(retry.lastError()).isNull();
        assertThat(retry.lastAttemptAt()).isNull();
        assertThat(retry.nextAttemptAt()).isEqualTo(NEXT);
        assertThat(retry.processedAt()).isNull();
        assertThat(retry.filterId()).isEqualTo(1L);
        assertThat(retry.messageId()).isEqualTo(2L);
    }

    @Test
    void processedTransitionSetsAttemptsAndProcessedAt() {
        MailFilterExecution processed = MailFilterExecution.pending(1L, 2L, NOW)
                .failed(NOW, 1, "PROCESSOR_EXCEPTION", NEXT)
                .processed(NEXT, 2);

        assertThat(processed.status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(processed.attempts()).isEqualTo(2);
        assertThat(processed.lastError()).isNull();
        assertThat(processed.lastAttemptAt()).isEqualTo(NEXT);
        assertThat(processed.nextAttemptAt()).isNull();
        assertThat(processed.processedAt()).isEqualTo(NEXT);
    }

    @Test
    void failedTransitionBecomesErrorWhenNextAttemptProvidedAndFailedOtherwise() {
        MailFilterExecution retriable = MailFilterExecution.pending(1L, 2L, NOW)
                .failed(NOW, 1, "ATTACHMENT_DOWNLOAD_FAILED", NEXT);

        assertThat(retriable.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(retriable.attempts()).isEqualTo(1);
        assertThat(retriable.lastError()).isEqualTo("ATTACHMENT_DOWNLOAD_FAILED");
        assertThat(retriable.lastAttemptAt()).isEqualTo(NOW);
        assertThat(retriable.nextAttemptAt()).isEqualTo(NEXT);
        assertThat(retriable.processedAt()).isNull();

        MailFilterExecution exhausted = retriable.failed(NEXT, 5, "PROCESSOR_EXCEPTION", null);

        assertThat(exhausted.status()).isEqualTo(MailFilterExecutionStatus.FAILED);
        assertThat(exhausted.attempts()).isEqualTo(5);
        assertThat(exhausted.lastError()).isEqualTo("PROCESSOR_EXCEPTION");
        assertThat(exhausted.nextAttemptAt()).isNull();
        assertThat(exhausted.processedAt()).isNull();
    }

    @Test
    void validatesInvariantsAndLimits() {
        String maxReason = "r".repeat(MailFilterExecution.MAX_ERROR_LENGTH);
        MailFilterExecution valid = new MailFilterExecution(
                1L, 2L, MailFilterExecutionStatus.ERROR, 1, maxReason, NOW, NEXT, null);
        assertThat(valid.lastError()).hasSize(500);

        assertThatThrownBy(() -> MailFilterExecution.pending(null, 2L, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilterExecution.pending(1L, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilterExecution.pending(1L, 2L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterExecution(
                1L, 2L, null, 0, null, null, NOW, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterExecution(
                1L, 2L, MailFilterExecutionStatus.PENDING, -1, null, null, NOW, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterExecution(
                1L, 2L, MailFilterExecutionStatus.ERROR, 1, "   ", NOW, NEXT, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterExecution(
                1L, 2L, MailFilterExecutionStatus.ERROR, 1, "r".repeat(501), NOW, NEXT, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterExecution(
                1L, 2L, MailFilterExecutionStatus.PROCESSED, 1, null, NOW, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterExecution(
                1L, 2L, MailFilterExecutionStatus.ERROR, 1, "x", NOW, NEXT, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilterExecution.pending(1L, 2L, NOW)
                .processed(null, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilterExecution.pending(1L, 2L, NOW)
                .failed(NOW, -1, "x", NEXT))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
