package com.apphouse.mailbox.domain.port.out;

import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Puerto de persistencia de metadatos de adjuntos sincronizados.
 */
public interface MailAttachmentRepository {

    Optional<MailAttachmentRecord> findAttachmentById(Long id);

    MailAttachmentRecord saveAttachment(MailAttachmentRecord attachment);

    List<MailAttachmentRecord> findPurgeable(Instant cutoff, int limit);
}
