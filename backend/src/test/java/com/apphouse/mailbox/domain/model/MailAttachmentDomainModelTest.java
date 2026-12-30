package com.apphouse.mailbox.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class MailAttachmentDomainModelTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    @Test
    void settingsFromUsesDefaultsForBlankValues() {
        MailAttachmentSettings settings = MailAttachmentSettings.from(null, " ", "");

        assertThat(settings.maxSizeBytes()).isEqualTo(26_214_400L);
        assertThat(settings.downloadTimeout()).isEqualTo(Duration.ofSeconds(30));
        assertThat(settings.retentionDays()).isEqualTo(30);
        assertThat(MailAttachmentSettings.from("1024", "1m", "7"))
                .isEqualTo(new MailAttachmentSettings(
                        1024L, Duration.ofMinutes(1), 7));
        assertThat(MailAttachmentSettings.from("2048", "500ms", "1").downloadTimeout())
                .isEqualTo(Duration.ofMillis(500));
        assertThat(MailAttachmentSettings.from("2048", "PT45S", "1").downloadTimeout())
                .isEqualTo(Duration.ofSeconds(45));
    }

    @Test
    void settingsRejectInvalidValuesNamingPropertyWithoutEchoingValue() {
        assertThatThrownBy(() -> MailAttachmentSettings.from("0", "30s", "30"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mailbox.attachments.max-size-bytes")
                .hasMessageContaining("APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES");
        assertThatThrownBy(() -> MailAttachmentSettings.from("-5", "30s", "30"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("max-size-bytes")
                .hasMessageNotContaining("-5");
        assertThatThrownBy(() -> MailAttachmentSettings.from("not-a-number", "30s", "30"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("max-size-bytes")
                .hasMessageNotContaining("not-a-number");
        assertThatThrownBy(() -> MailAttachmentSettings.from("1024", "0s", "30"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mailbox.attachments.download-timeout")
                .hasMessageContaining("APP_MAILBOX_ATTACHMENTS_DOWNLOAD_TIMEOUT")
                .hasMessageNotContaining("0s");
        assertThatThrownBy(() -> MailAttachmentSettings.from("1024", "bad", "30"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("download-timeout")
                .hasMessageNotContaining("bad");
        assertThatThrownBy(() -> MailAttachmentSettings.from("1024", "-1s", "30"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("download-timeout")
                .hasMessageNotContaining("-1s");
        assertThatThrownBy(() -> MailAttachmentSettings.from("1024", "30s", "0"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mailbox.attachments.retention-days")
                .hasMessageContaining("APP_MAILBOX_ATTACHMENTS_RETENTION_DAYS")
                .hasMessageNotContaining("0");
        assertThatThrownBy(() -> MailAttachmentSettings.from("1024", "30s", "-2"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("retention-days")
                .hasMessageNotContaining("-2");
        assertThatThrownBy(() -> new MailAttachmentSettings(0L, Duration.ofSeconds(1), 1))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new MailAttachmentSettings(
                1L, Duration.ZERO, 1))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new MailAttachmentSettings(
                1L, null, 1))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new MailAttachmentSettings(
                1L, Duration.ofSeconds(1), 0))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void recordValidatesErrorReasonSha256AndLocalPathLimits() {
        assertThatThrownBy(() -> new MailAttachmentRecord(
                1L, 2L, "p1", null, "f.pdf", "application/pdf", 10L, null, null,
                MailAttachmentStatus.ERROR, NOW, " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("errorReason")
                .hasMessageNotContaining("p1");
        assertThatThrownBy(() -> new MailAttachmentRecord(
                1L, 2L, "p1", null, "f.pdf", "application/pdf", 10L, null, null,
                MailAttachmentStatus.ERROR, NOW, "x".repeat(501)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("500");
        assertThatThrownBy(() -> new MailAttachmentRecord(
                1L, 2L, "p1", null, "f.pdf", "application/pdf", 10L,
                "a".repeat(65), null, MailAttachmentStatus.NOT_DOWNLOADED, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sha256");
        assertThatThrownBy(() -> new MailAttachmentRecord(
                1L, 2L, "p1", null, "f.pdf", "application/pdf", 10L, null,
                "p".repeat(1001), MailAttachmentStatus.NOT_DOWNLOADED, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("localPath");
        MailAttachmentRecord boundary = new MailAttachmentRecord(
                1L, 2L, "p1", null, "f.pdf", "application/pdf", 10L,
                "a".repeat(64), "p".repeat(1000), MailAttachmentStatus.ERROR, NOW,
                "x".repeat(500));
        assertThat(boundary.errorReason()).hasSize(500);
    }

    @Test
    void transitionsSetStatusDiscardLocalPathAndPreserveMetadata() {
        MailAttachmentRecord initial = new MailAttachmentRecord(
                5L, 6L, "1.2", "att-1", "secret-file.pdf", "application/pdf", 10L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);

        MailAttachmentRecord downloaded = initial.withDownloaded(
                "1/2/5/doc.pdf", "a".repeat(64), 42L, NOW);
        assertThat(downloaded.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(downloaded.localPath()).isEqualTo("1/2/5/doc.pdf");
        assertThat(downloaded.sha256()).isEqualTo("a".repeat(64));
        assertThat(downloaded.sizeBytes()).isEqualTo(42L);
        assertThat(downloaded.downloadedAt()).isEqualTo(NOW);
        assertThat(downloaded.errorReason()).isNull();
        assertThat(downloaded.filename()).isEqualTo("secret-file.pdf");
        assertThat(downloaded.toString())
                .contains("status=DOWNLOADED")
                .doesNotContain("secret-file.pdf")
                .doesNotContain("1/2/5/doc.pdf")
                .doesNotContain("application/pdf");

        MailAttachmentRecord failed = downloaded.withError("SIZE_LIMIT_EXCEEDED");
        assertThat(failed.status()).isEqualTo(MailAttachmentStatus.ERROR);
        assertThat(failed.errorReason()).isEqualTo("SIZE_LIMIT_EXCEEDED");
        assertThat(failed.localPath()).isNull();
        assertThat(failed.sha256()).isEqualTo("a".repeat(64));
        assertThat(failed.downloadedAt()).isEqualTo(NOW);

        MailAttachmentRecord purged = downloaded.withPurged();
        assertThat(purged.status()).isEqualTo(MailAttachmentStatus.PURGED);
        assertThat(purged.localPath()).isNull();
        assertThat(purged.errorReason()).isNull();
        assertThat(purged.filename()).isEqualTo("secret-file.pdf");
        assertThat(purged.mimeType()).isEqualTo("application/pdf");
        assertThat(purged.sizeBytes()).isEqualTo(42L);
        assertThat(purged.sha256()).isEqualTo("a".repeat(64));
        assertThat(purged.downloadedAt()).isEqualTo(NOW);
    }

    @Test
    void transitionsRejectInvalidArguments() {
        MailAttachmentRecord initial = new MailAttachmentRecord(
                5L, 6L, "1.2", null, "f.pdf", "application/pdf", 10L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);

        assertThatThrownBy(() -> initial.withDownloaded(null, "a".repeat(64), 1L, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("localPath");
        assertThatThrownBy(() -> initial.withDownloaded(" ", "a".repeat(64), 1L, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("localPath");
        assertThatThrownBy(() -> initial.withDownloaded("p", null, 1L, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sha256");
        assertThatThrownBy(() -> initial.withDownloaded("p", " ", 1L, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sha256");
        assertThatThrownBy(() -> initial.withDownloaded("p", "a".repeat(65), 1L, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sha256");
        assertThatThrownBy(() -> initial.withDownloaded("p", "a".repeat(64), 1L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("downloadedAt");
        assertThatThrownBy(() -> initial.withDownloaded("p", "a".repeat(64), -1L, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sizeBytes");
        assertThatThrownBy(() -> initial.withError(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("errorReason");
        assertThatThrownBy(() -> initial.withError(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("errorReason");
        assertThatThrownBy(() -> initial.withError("x".repeat(501)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("500");
    }

    @Test
    void contentMakesDefensiveCopiesAndRedactsToString() {
        byte[] source = new byte[] {1, 2, 3};
        MailAttachmentContent content = new MailAttachmentContent(
                9L, "secret-name.pdf", "application/pdf", source, 3L);
        source[0] = 99;
        byte[] firstRead = content.content();
        firstRead[1] = 88;

        assertThat(content.content()).containsExactly(1, 2, 3);
        assertThat(Arrays.equals(content.content(), new byte[] {1, 2, 3})).isTrue();
        assertThat(content.toString())
                .contains("attachmentId=9")
                .contains("sizeBytes=3")
                .doesNotContain("secret-name.pdf")
                .doesNotContain("[1, 2, 3]");
        MailAttachmentContent same = new MailAttachmentContent(
                9L, "secret-name.pdf", "application/pdf", new byte[] {1, 2, 3}, 3L);
        MailAttachmentContent different = new MailAttachmentContent(
                9L, "secret-name.pdf", "application/pdf", new byte[] {1, 2, 4}, 3L);
        assertThat(content).isEqualTo(same).hasSameHashCodeAs(same);
        assertThat(content).isNotEqualTo(different).isNotEqualTo("other");

        assertThatThrownBy(() -> new MailAttachmentContent(
                null, "f", "mime", new byte[] {1}, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("id");
        assertThatThrownBy(() -> new MailAttachmentContent(
                1L, "f", "mime", new byte[] {1}, -1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sizeBytes");
        assertThatThrownBy(() -> new MailAttachmentContent(
                1L, "f", "mime", null, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("content");
    }

    @Test
    void attachmentMakesDefensiveCopiesComparesByContentAndRedactsToString() {
        byte[] source = new byte[] {1, 2, 3};
        MailAttachment attachment = new MailAttachment(
                "secret-name.pdf", "application/pdf", source);
        source[0] = 99;
        byte[] read = attachment.content();
        read[1] = 88;

        assertThat(attachment.content()).containsExactly(1, 2, 3);
        assertThat(attachment.toString())
                .contains("content=***")
                .doesNotContain("[1, 2, 3]")
                .doesNotContain("1, 2, 3");

        MailAttachment same = new MailAttachment(
                "secret-name.pdf", "application/pdf", new byte[] {1, 2, 3});
        MailAttachment differentContent = new MailAttachment(
                "secret-name.pdf", "application/pdf", new byte[] {1, 2, 4});
        MailAttachment differentFilename = new MailAttachment(
                "other.pdf", "application/pdf", new byte[] {1, 2, 3});
        MailAttachment differentMime = new MailAttachment(
                "secret-name.pdf", "text/plain", new byte[] {1, 2, 3});
        assertThat(attachment).isEqualTo(same).hasSameHashCodeAs(same);
        assertThat(attachment).isNotEqualTo(differentContent)
                .isNotEqualTo(differentFilename)
                .isNotEqualTo(differentMime)
                .isNotEqualTo("other");
    }

    @Test
    void attachmentSupportsNullContentWithoutLeakingInToString() {
        MailAttachment nullContent = new MailAttachment(
                "f.pdf", "application/pdf", null);
        MailAttachment otherNullContent = new MailAttachment(
                "f.pdf", "application/pdf", null);
        MailAttachment withContent = new MailAttachment(
                "f.pdf", "application/pdf", new byte[] {1});

        assertThat(nullContent.content()).isNull();
        assertThat(nullContent).isEqualTo(otherNullContent)
                .hasSameHashCodeAs(otherNullContent)
                .isNotEqualTo(withContent);
        assertThat(nullContent.toString()).contains("content=***");
    }

    @Test
    void exceptionsOutcomesAndReasonConstantsAreExposed() {
        Throwable cause = new IllegalStateException("root");
        assertThat(new MailAttachmentNotFoundException("missing").getMessage())
                .isEqualTo("missing");
        assertThat(new MailAccountNotAvailableException("unavailable").getMessage())
                .isEqualTo("unavailable");
        assertThat(new MailAttachmentDownloadTimeoutException("timeout", cause).getCause())
                .isSameAs(cause);
        assertThat(new MailAttachmentDownloadTimeoutException("timeout").getMessage())
                .isEqualTo("timeout");
        assertThat(new MailAttachmentDownloadException("failed", cause).getCause())
                .isSameAs(cause);
        assertThat(new MailAttachmentDownloadException("failed").getMessage())
                .isEqualTo("failed");
        assertThat(MailAttachmentDownloadOutcome.values())
                .containsExactly(
                        MailAttachmentDownloadOutcome.DOWNLOADED,
                        MailAttachmentDownloadOutcome.SKIPPED,
                        MailAttachmentDownloadOutcome.ERROR);
        assertThat(MailAttachmentErrorReasons.GMAIL_DOWNLOAD_FAILED)
                .isEqualTo("GMAIL_DOWNLOAD_FAILED");
        assertThat(MailAttachmentErrorReasons.GMAIL_AUTH_REJECTED)
                .isEqualTo("GMAIL_AUTH_REJECTED");
        assertThat(MailAttachmentErrorReasons.TOKEN_UNAVAILABLE)
                .isEqualTo("TOKEN_UNAVAILABLE");
        assertThat(MailAttachmentErrorReasons.SIZE_LIMIT_EXCEEDED)
                .isEqualTo("SIZE_LIMIT_EXCEEDED");
        assertThat(MailAttachmentErrorReasons.STORAGE_FAILED)
                .isEqualTo("STORAGE_FAILED");
        assertThat(MailAttachmentErrorReasons.DOWNLOAD_TIMEOUT)
                .isEqualTo("DOWNLOAD_TIMEOUT");
        assertThat(MailAttachmentErrorReasons.DOWNLOAD_CANCELLED)
                .isEqualTo("DOWNLOAD_CANCELLED");
    }
}
