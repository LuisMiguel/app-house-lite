package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositorio Spring Data de adjuntos sincronizados.
 */
public interface MailAttachmentSpringDataRepository
        extends JpaRepository<MailAttachmentJpaEntity, Long> {

    List<MailAttachmentJpaEntity> findByMessageIdOrderByIdAsc(Long messageId);

    List<MailAttachmentJpaEntity> findByMessageIdInOrderByIdAsc(List<Long> messageIds);

    List<MailAttachmentJpaEntity> findByStatusAndDownloadedAtLessThanEqualOrderByIdAsc(
            MailAttachmentStatus status, Instant cutoff, Pageable pageable);
}
