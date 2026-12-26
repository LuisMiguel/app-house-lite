package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/**
 * Adaptador JPA del puerto {@link MailAttachmentRepository}. Actualiza metadatos de descarga sin
 * tocar el contenido y pagina la purga ordenada por id.
 */
public class MailAttachmentPersistenceAdapter implements MailAttachmentRepository {

    private final MailAttachmentSpringDataRepository repository;
    private final MailAttachmentMapper mapper;

    public MailAttachmentPersistenceAdapter(
            MailAttachmentSpringDataRepository repository, MailAttachmentMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<MailAttachmentRecord> findAttachmentById(Long id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public MailAttachmentRecord saveAttachment(MailAttachmentRecord attachment) {
        if (attachment == null) {
            throw new IllegalArgumentException("Mail attachment is required");
        }
        if (attachment.messageId() == null) {
            throw new IllegalArgumentException("Mail attachment messageId is required");
        }
        return mapper.toDomain(
                repository.saveAndFlush(mapper.toEntity(attachment, attachment.messageId())));
    }

    @Override
    public List<MailAttachmentRecord> findPurgeable(Instant cutoff, int limit) {
        if (cutoff == null) {
            throw new IllegalArgumentException("Purge cutoff is required");
        }
        if (limit <= 0) {
            throw new IllegalArgumentException("Purge limit must be greater than 0");
        }
        PageRequest page = PageRequest.of(0, limit, Sort.by(Sort.Order.asc("id")));
        return repository.findByStatusAndDownloadedAtLessThanEqualOrderByIdAsc(
                        MailAttachmentStatus.DOWNLOADED, cutoff, page).stream()
                .map(mapper::toDomain)
                .toList();
    }
}
