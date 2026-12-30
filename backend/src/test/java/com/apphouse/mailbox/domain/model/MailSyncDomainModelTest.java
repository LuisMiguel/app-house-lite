package com.apphouse.mailbox.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MailSyncDomainModelTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    @Test
    void messageRecordValidatesFieldsNormalizesRecipientsAndRedactsToString() {
        List<String> recipients = new ArrayList<>(List.of("a@example.com"));
        MailMessageRecord record = new MailMessageRecord(
                1L, 2L, "gmail-1", "thread-1", "secret-sender@example.com", recipients,
                "Secret subject", NOW, NOW.plusSeconds(1), true, "secret snippet");

        assertThat(record.recipients()).containsExactly("a@example.com");
        recipients.add("b@example.com");
        assertThat(record.recipients()).containsExactly("a@example.com");
        assertThat(new MailMessageRecord(
                1L, 2L, "gmail-1", null, null, null, null, NOW, NOW, false, null).recipients())
                .isEmpty();
        assertThat(record.toString())
                .contains("id=1")
                .contains("accountId=2")
                .doesNotContain("Secret subject")
                .doesNotContain("secret-sender@example.com")
                .doesNotContain("secret snippet")
                .doesNotContain("a@example.com");

        assertThatThrownBy(() -> new MailMessageRecord(
                null, null, "g", null, null, null, null, NOW, NOW, false, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("accountId");
        assertThatThrownBy(() -> new MailMessageRecord(
                null, 2L, " ", null, null, null, null, NOW, NOW, false, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gmailMessageId");
        assertThatThrownBy(() -> new MailMessageRecord(
                null, 2L, "x".repeat(256), null, null, null, null, NOW, NOW, false, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("255")
                .hasMessageNotContaining("x".repeat(256));
        assertThatThrownBy(() -> new MailMessageRecord(
                null, 2L, "g", null, null, null, null, null, NOW, false, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("receivedAt");
        assertThatThrownBy(() -> new MailMessageRecord(
                null, 2L, "g", null, null, null, null, NOW, null, false, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("readAt");
    }

    @Test
    void attachmentRecordValidatesFieldsAndRedactsToString() {
        MailAttachmentRecord attachment = new MailAttachmentRecord(
                5L, 6L, "1.2", "att-1", "secret-file.pdf", "application/pdf", 42L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);

        assertThat(attachment.partId()).isEqualTo("1.2");
        assertThat(attachment.sizeBytes()).isEqualTo(42L);
        assertThat(attachment.status()).isEqualTo(MailAttachmentStatus.NOT_DOWNLOADED);
        assertThat(attachment.toString())
                .contains("id=5")
                .doesNotContain("secret-file.pdf")
                .doesNotContain("att-1");
        assertThat(new MailAttachmentRecord(
                null, null, "p", null, null, null, 0L, null, null,
                MailAttachmentStatus.ERROR, NOW, "SIZE_LIMIT_EXCEEDED"))
                .extracting(MailAttachmentRecord::status)
                .isEqualTo(MailAttachmentStatus.ERROR);

        assertThatThrownBy(() -> new MailAttachmentRecord(
                null, null, " ", null, null, null, 0L, null, null,
                MailAttachmentStatus.NOT_DOWNLOADED, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("partId");
        assertThatThrownBy(() -> new MailAttachmentRecord(
                null, null, "x".repeat(256), null, null, null, 0L, null, null,
                MailAttachmentStatus.NOT_DOWNLOADED, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("255");
        assertThatThrownBy(() -> new MailAttachmentRecord(
                null, null, "p", null, null, null, -1L, null, null,
                MailAttachmentStatus.NOT_DOWNLOADED, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sizeBytes");
        assertThatThrownBy(() -> new MailAttachmentRecord(
                null, null, "p", null, null, null, 0L, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("status");
    }

    @Test
    void syncStatePreservesAttachmentsReconciledAtAcrossOutcomeTransitions() {
        Instant reconciled = NOW.minusSeconds(30);
        MailSyncState state = new MailSyncState(
                1L, NOW.minusSeconds(60), NOW, MailSyncResult.SUCCESS, 2, reconciled);

        assertThat(state.attachmentsReconciledAt()).isEqualTo(reconciled);
        assertThat(state.toString()).doesNotContain("attachmentsReconciledAt");

        MailSyncState outcome = state.withOutcome(
                NOW.minusSeconds(10), NOW.plusSeconds(60), MailSyncResult.FAILED, 0);
        assertThat(outcome.watermark()).isEqualTo(NOW.minusSeconds(10));
        assertThat(outcome.lastSyncAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(outcome.result()).isEqualTo(MailSyncResult.FAILED);
        assertThat(outcome.newMessagesCount()).isZero();
        assertThat(outcome.attachmentsReconciledAt()).isEqualTo(reconciled);

        Instant newReconciled = NOW.plusSeconds(120);
        MailSyncState marked = outcome.withAttachmentsReconciledAt(newReconciled);
        assertThat(marked.attachmentsReconciledAt()).isEqualTo(newReconciled);
        assertThat(marked.watermark()).isEqualTo(outcome.watermark());
        assertThat(marked.lastSyncAt()).isEqualTo(outcome.lastSyncAt());
        assertThat(marked.result()).isEqualTo(outcome.result());
        assertThat(marked.newMessagesCount()).isEqualTo(outcome.newMessagesCount());
        assertThat(marked.withAttachmentsReconciledAt(null).attachmentsReconciledAt()).isNull();
        assertThat(new MailSyncState(1L, null, NOW, MailSyncResult.SUCCESS, 0)
                .attachmentsReconciledAt()).isNull();
    }

    @Test
    void syncStateAndViewValidateFields() {
        MailSyncState state = new MailSyncState(
                1L, NOW.minusSeconds(60), NOW, MailSyncResult.SUCCESS, 2);
        assertThat(state.toString())
                .contains("result=SUCCESS")
                .contains("newMessagesCount=2")
                .doesNotContain("watermark");
        assertThat(new MailSyncState(1L, null, NOW, MailSyncResult.FAILED, 0).watermark())
                .isNull();

        MailSyncStateView view = new MailSyncStateView(
                1L, NOW.minusSeconds(60), NOW, MailSyncResult.PARTIAL, 3, true);
        assertThat(view.inProgress()).isTrue();
        assertThat(view.result()).isEqualTo(MailSyncResult.PARTIAL);
        MailSyncStateView never = MailSyncStateView.neverSynced(2L, false);
        assertThat(never.accountId()).isEqualTo(2L);
        assertThat(never.watermark()).isNull();
        assertThat(never.lastSyncAt()).isNull();
        assertThat(never.result()).isNull();
        assertThat(never.newMessagesCount()).isZero();
        assertThat(never.inProgress()).isFalse();

        assertThatThrownBy(() -> new MailSyncState(
                null, null, NOW, MailSyncResult.SUCCESS, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("accountId");
        assertThatThrownBy(() -> new MailSyncState(
                1L, null, null, MailSyncResult.SUCCESS, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lastSyncAt");
        assertThatThrownBy(() -> new MailSyncState(1L, null, NOW, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("result");
        assertThatThrownBy(() -> new MailSyncState(1L, null, NOW, MailSyncResult.SUCCESS, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("newMessagesCount");
        assertThatThrownBy(() -> new MailSyncStateView(
                null, null, null, null, 0, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("accountId");
        assertThatThrownBy(() -> new MailSyncStateView(
                1L, null, NOW, null, 0, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("result");
        assertThatThrownBy(() -> new MailSyncStateView(
                1L, null, null, null, -1, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("newMessagesCount");
    }

    @Test
    void filterPageAndDetailValidateAndNormalizeCollections() {
        MailMessageFilter filter = new MailMessageFilter(
                "sender", "subject", NOW.minusSeconds(10), NOW);
        assertThat(filter.sender()).isEqualTo("sender");
        assertThat(filter.from()).isEqualTo(NOW.minusSeconds(10));
        assertThat(MailMessageFilter.empty().subject()).isNull();
        assertThatThrownBy(() -> new MailMessageFilter("s", "s", NOW, NOW.minusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("from");

        MailMessageRecord message = new MailMessageRecord(
                null, 1L, "g1", null, null, List.of(), null, NOW, NOW, false, null);
        MailAttachmentRecord attachment = new MailAttachmentRecord(
                null, 2L, "p1", null, null, null, 0L, null, null,
                MailAttachmentStatus.NOT_DOWNLOADED, null, null);
        MailMessageDetail detail = new MailMessageDetail(message, null);
        assertThat(detail.attachments()).isEmpty();
        MailMessageDetail detailWithAttachment =
                new MailMessageDetail(message, List.of(attachment));
        assertThat(detailWithAttachment.attachments()).containsExactly(attachment);
        assertThatThrownBy(() -> new MailMessageDetail(null, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("message");

        MailMessagePage page = new MailMessagePage(null, 0, 20, 0, 0);
        assertThat(page.content()).isEmpty();
        MailMessagePage populated = new MailMessagePage(List.of(message), 1, 10, 11, 2);
        assertThat(populated.content()).containsExactly(message);
        assertThat(populated.page()).isEqualTo(1);
        assertThat(populated.size()).isEqualTo(10);
        assertThat(populated.totalElements()).isEqualTo(11);
        assertThat(populated.totalPages()).isEqualTo(2);

        assertThat(new MailSyncInProgressException("busy").getMessage()).isEqualTo("busy");
        assertThat(new MailMessageNotFoundException("missing").getMessage()).isEqualTo("missing");
        assertThat(new MailboxMessagePage(null, null).messages()).isEmpty();
        assertThat(MailSyncResult.values())
                .containsExactly(MailSyncResult.SUCCESS, MailSyncResult.PARTIAL,
                        MailSyncResult.FAILED);
        assertThat(MailAttachmentStatus.values())
                .containsExactly(MailAttachmentStatus.NOT_DOWNLOADED,
                        MailAttachmentStatus.DOWNLOADED, MailAttachmentStatus.PURGED,
                        MailAttachmentStatus.ERROR);
    }
}
