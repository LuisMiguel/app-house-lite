package com.apphouse.mailbox.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atMost;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentSettings;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLock;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MailAttachmentRetentionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Instant EXPIRED = NOW.minus(Duration.ofDays(31));
    private static final Instant CUTOFF = NOW.minus(Duration.ofDays(30));
    private static final long ATTACHMENT_ID = 21L;
    private static final String LOCAL_PATH = "7/11/21/invoice.pdf";

    private final MailAttachmentRepository attachmentRepository =
            mock(MailAttachmentRepository.class);
    private final MailAttachmentStoragePort storage = mock(MailAttachmentStoragePort.class);
    private final MailAttachmentLockPort lockPort = mock(MailAttachmentLockPort.class);
    private final MailAttachmentLock lock = mock(MailAttachmentLock.class);
    private final MailAttachmentSettings settings =
            new MailAttachmentSettings(1024L, Duration.ofSeconds(30), 30);
    private final MailAttachmentRetentionService service = new MailAttachmentRetentionService(
            attachmentRepository, storage, lockPort, settings, CLOCK);

    @Test
    void purgesExpiredDownloadedAttachmentKeepingMetadata() {
        MailAttachmentRecord record = record(MailAttachmentStatus.DOWNLOADED, EXPIRED, LOCAL_PATH);
        given(attachmentRepository.findPurgeable(CUTOFF, 100))
                .willReturn(List.of(record))
                .willReturn(List.of());
        given(lockPort.tryLockAttachment(ATTACHMENT_ID)).willReturn(Optional.of(lock));
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(record));
        given(attachmentRepository.saveAttachment(any()))
                .willAnswer(invocation -> invocation.getArgument(0));

        int purged = service.purgeExpired();

        assertThat(purged).isEqualTo(1);
        verify(storage).delete(LOCAL_PATH);
        ArgumentCaptor<MailAttachmentRecord> saved =
                ArgumentCaptor.forClass(MailAttachmentRecord.class);
        verify(attachmentRepository).saveAttachment(saved.capture());
        MailAttachmentRecord purgedRecord = saved.getValue();
        assertThat(purgedRecord.status()).isEqualTo(MailAttachmentStatus.PURGED);
        assertThat(purgedRecord.localPath()).isNull();
        assertThat(purgedRecord.filename()).isEqualTo("invoice.pdf");
        assertThat(purgedRecord.mimeType()).isEqualTo("application/pdf");
        assertThat(purgedRecord.sizeBytes()).isEqualTo(3L);
        assertThat(purgedRecord.sha256()).isEqualTo("a".repeat(64));
        assertThat(purgedRecord.downloadedAt()).isEqualTo(EXPIRED);
        verify(lock).close();
    }

    @Test
    void skipsLockedAttachmentAndFinishesWithoutLoopingForever() {
        MailAttachmentRecord record = record(MailAttachmentStatus.DOWNLOADED, EXPIRED, LOCAL_PATH);
        given(attachmentRepository.findPurgeable(CUTOFF, 100)).willReturn(List.of(record));
        given(lockPort.tryLockAttachment(ATTACHMENT_ID)).willReturn(Optional.empty());

        int purged = service.purgeExpired();

        assertThat(purged).isZero();
        verify(storage, never()).delete(any());
        verify(attachmentRepository, never()).saveAttachment(any());
        verify(attachmentRepository, atMost(2)).findPurgeable(eq(CUTOFF), eq(100));
    }

    @Test
    void deleteFailureLeavesAttachmentDownloaded() {
        MailAttachmentRecord record = record(MailAttachmentStatus.DOWNLOADED, EXPIRED, LOCAL_PATH);
        given(attachmentRepository.findPurgeable(CUTOFF, 100))
                .willReturn(List.of(record))
                .willReturn(List.of());
        given(lockPort.tryLockAttachment(ATTACHMENT_ID)).willReturn(Optional.of(lock));
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(record));
        org.mockito.Mockito.doThrow(new RuntimeException("disk error"))
                .when(storage).delete(LOCAL_PATH);

        int purged = service.purgeExpired();

        assertThat(purged).isZero();
        verify(attachmentRepository, never()).saveAttachment(any());
        verify(lock).close();
    }

    @Test
    void saveFailureIsLoggedAndLockReleased() {
        MailAttachmentRecord record = record(MailAttachmentStatus.DOWNLOADED, EXPIRED, LOCAL_PATH);
        given(attachmentRepository.findPurgeable(CUTOFF, 100))
                .willReturn(List.of(record))
                .willReturn(List.of());
        given(lockPort.tryLockAttachment(ATTACHMENT_ID)).willReturn(Optional.of(lock));
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(record));
        given(attachmentRepository.saveAttachment(any()))
                .willThrow(new IllegalStateException("db fail"));

        int purged = service.purgeExpired();

        assertThat(purged).isZero();
        verify(storage).delete(LOCAL_PATH);
        verify(lock).close();
    }

    @Test
    void skipsRecordsThatAreNoLongerPurgeableAndThoseWithoutLocalPath() {
        MailAttachmentRecord alreadyPurged =
                record(MailAttachmentStatus.PURGED, EXPIRED, null);
        MailAttachmentRecord recent = record(MailAttachmentStatus.DOWNLOADED, NOW, LOCAL_PATH);
        given(attachmentRepository.findPurgeable(CUTOFF, 100))
                .willReturn(List.of(alreadyPurged));
        given(lockPort.tryLockAttachment(ATTACHMENT_ID)).willReturn(Optional.of(lock));
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(alreadyPurged));

        assertThat(service.purgeExpired()).isZero();
        verify(storage, never()).delete(any());
        verify(attachmentRepository, never()).saveAttachment(any());

        given(attachmentRepository.findPurgeable(CUTOFF, 100))
                .willReturn(List.of(recent))
                .willReturn(List.of());
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(recent));
        assertThat(service.purgeExpired()).isZero();
        verify(storage, never()).delete(any());
    }

    @Test
    void purgesRecordWithoutLocalPathAndHandlesRepositoryEmpty() {
        MailAttachmentRecord record = record(MailAttachmentStatus.DOWNLOADED, EXPIRED, null);
        given(attachmentRepository.findPurgeable(CUTOFF, 100))
                .willReturn(List.of(record))
                .willReturn(List.of());
        given(lockPort.tryLockAttachment(ATTACHMENT_ID)).willReturn(Optional.of(lock));
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(record));
        given(attachmentRepository.saveAttachment(any()))
                .willAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.purgeExpired()).isEqualTo(1);
        verify(storage, never()).delete(any());

        org.mockito.Mockito.clearInvocations(lockPort);
        given(attachmentRepository.findPurgeable(CUTOFF, 100)).willReturn(List.of());
        assertThat(service.purgeExpired()).isZero();
        verifyNoInteractions(lockPort);
    }

    @Test
    void validatesConstructorArguments() {
        assertThatThrownBy(() -> new MailAttachmentRetentionService(
                null, storage, lockPort, settings, CLOCK))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentRetentionService(
                attachmentRepository, null, lockPort, settings, CLOCK))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentRetentionService(
                attachmentRepository, storage, null, settings, CLOCK))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentRetentionService(
                attachmentRepository, storage, lockPort, null, CLOCK))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentRetentionService(
                attachmentRepository, storage, lockPort, settings, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static MailAttachmentRecord record(
            MailAttachmentStatus status, Instant downloadedAt, String localPath) {
        return new MailAttachmentRecord(
                ATTACHMENT_ID, 11L, "part-1", "gmail-att", "invoice.pdf",
                "application/pdf", 3L, "a".repeat(64), localPath, status,
                downloadedAt, null);
    }
}
