package com.apphouse.mailbox.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;

class MailAttachmentPersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant DOWNLOADED_AT = Instant.parse("2026-12-25T08:00:00Z");

    private final MailAttachmentSpringDataRepository repository =
            mock(MailAttachmentSpringDataRepository.class);
    private final MailAttachmentMapper mapper = new MailAttachmentMapper();
    private final MailAttachmentPersistenceAdapter adapter =
            new MailAttachmentPersistenceAdapter(repository, mapper);

    @Test
    void mapperCopiesErrorReasonBothWays() {
        MailAttachmentJpaEntity entity = entity(11L, "SIZE_LIMIT_EXCEEDED");
        MailAttachmentRecord domain = mapper.toDomain(entity);
        MailAttachmentJpaEntity back = mapper.toEntity(domain, 20L);

        assertThat(domain.id()).isEqualTo(11L);
        assertThat(domain.messageId()).isEqualTo(20L);
        assertThat(domain.partId()).isEqualTo("1.2");
        assertThat(domain.gmailAttachmentId()).isEqualTo("att-1");
        assertThat(domain.filename()).isEqualTo("doc.pdf");
        assertThat(domain.mimeType()).isEqualTo("application/pdf");
        assertThat(domain.sizeBytes()).isEqualTo(42L);
        assertThat(domain.sha256()).isEqualTo("a".repeat(64));
        assertThat(domain.localPath()).isEqualTo("1/2/11/doc.pdf");
        assertThat(domain.status()).isEqualTo(MailAttachmentStatus.ERROR);
        assertThat(domain.downloadedAt()).isEqualTo(NOW);
        assertThat(domain.errorReason()).isEqualTo("SIZE_LIMIT_EXCEEDED");
        assertThat(back.getId()).isEqualTo(11L);
        assertThat(back.getMessageId()).isEqualTo(20L);
        assertThat(back.getPartId()).isEqualTo("1.2");
        assertThat(back.getGmailAttachmentId()).isEqualTo("att-1");
        assertThat(back.getFilename()).isEqualTo("doc.pdf");
        assertThat(back.getMimeType()).isEqualTo("application/pdf");
        assertThat(back.getSizeBytes()).isEqualTo(42L);
        assertThat(back.getSha256()).isEqualTo("a".repeat(64));
        assertThat(back.getLocalPath()).isEqualTo("1/2/11/doc.pdf");
        assertThat(back.getStatus()).isEqualTo(MailAttachmentStatus.ERROR);
        assertThat(back.getDownloadedAt()).isEqualTo(NOW);
        assertThat(back.getErrorReason()).isEqualTo("SIZE_LIMIT_EXCEEDED");
    }

    @Test
    void findsAttachmentByIdAndReturnsEmptyWhenMissing() {
        given(repository.findById(7L)).willReturn(Optional.of(entity(7L, null)));
        given(repository.findById(8L)).willReturn(Optional.empty());

        assertThat(adapter.findAttachmentById(7L))
                .map(MailAttachmentRecord::id)
                .contains(7L);
        assertThat(adapter.findAttachmentById(8L)).isEmpty();
    }

    @Test
    void savesAttachmentUsingRecordMessageIdAndReturnsMappedResult() {
        MailAttachmentRecord attachment = record(null).withDownloaded(
                "1/2/9/doc.pdf", "b".repeat(64), 99L, DOWNLOADED_AT);
        given(repository.saveAndFlush(any(MailAttachmentJpaEntity.class)))
                .willAnswer(invocation -> {
                    MailAttachmentJpaEntity entity = invocation.getArgument(0);
                    return new MailAttachmentJpaEntity(
                            9L, entity.getMessageId(), entity.getPartId(),
                            entity.getGmailAttachmentId(), entity.getFilename(),
                            entity.getMimeType(), entity.getSizeBytes(), entity.getSha256(),
                            entity.getLocalPath(), entity.getStatus(),
                            entity.getDownloadedAt(), entity.getErrorReason());
                });

        MailAttachmentRecord saved = adapter.saveAttachment(attachment);

        ArgumentCaptor<MailAttachmentJpaEntity> captor =
                ArgumentCaptor.forClass(MailAttachmentJpaEntity.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getMessageId()).isEqualTo(2L);
        assertThat(captor.getValue().getErrorReason()).isNull();
        assertThat(captor.getValue().getLocalPath()).isEqualTo("1/2/9/doc.pdf");
        assertThat(saved.id()).isEqualTo(9L);
        assertThat(saved.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);

        assertThatThrownBy(() -> adapter.saveAttachment(null))
                .isInstanceOf(IllegalArgumentException.class);
        MailAttachmentRecord noMessageId = new MailAttachmentRecord(
                1L, null, "p1", null, "f.pdf", "application/pdf", 1L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);
        assertThatThrownBy(() -> adapter.saveAttachment(noMessageId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("messageId");
    }

    @Test
    void findPurgeableQueriesDownloadedBeforeCutoffWithLimitAndOrder() {
        given(repository.findByStatusAndDownloadedAtLessThanEqualOrderByIdAsc(
                eq(MailAttachmentStatus.DOWNLOADED), eq(NOW), any(Pageable.class)))
                .willReturn(List.of(entity(1L, null), entity(2L, null)));

        List<MailAttachmentRecord> result = adapter.findPurgeable(NOW, 25);

        assertThat(result).extracting(MailAttachmentRecord::id).containsExactly(1L, 2L);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findByStatusAndDownloadedAtLessThanEqualOrderByIdAsc(
                eq(MailAttachmentStatus.DOWNLOADED), eq(NOW), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(25);
        assertThat(pageable.getValue().getSort().getOrderFor("id").getDirection().isAscending())
                .isTrue();
    }

    @Test
    void findPurgeableValidatesArguments() {
        assertThatThrownBy(() -> adapter.findPurgeable(null, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cutoff");
        assertThatThrownBy(() -> adapter.findPurgeable(NOW, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit");
        assertThatThrownBy(() -> adapter.findPurgeable(NOW, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit");
    }

    private static MailAttachmentRecord record(Long id) {
        return new MailAttachmentRecord(
                id, 2L, "1.2", "att-1", "doc.pdf", "application/pdf", 42L,
                "a".repeat(64), "1/2/1/doc.pdf", MailAttachmentStatus.DOWNLOADED, NOW, null);
    }

    private static MailAttachmentJpaEntity entity(Long id, String errorReason) {
        return new MailAttachmentJpaEntity(
                id, 20L, "1.2", "att-1", "doc.pdf", "application/pdf", 42L,
                "a".repeat(64), "1/2/11/doc.pdf", MailAttachmentStatus.ERROR, NOW,
                errorReason);
    }
}
