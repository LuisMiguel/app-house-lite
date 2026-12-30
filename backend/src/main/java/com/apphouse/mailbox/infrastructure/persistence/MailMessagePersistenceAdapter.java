package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailMessageFilter;
import com.apphouse.mailbox.domain.model.MailMessagePage;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptador JPA del puerto {@link MailMessageRepository}. Guarda mensaje y adjuntos de forma
 * atómica y aplica filtros, orden y paginación sobre {@code mail_message}.
 */
public class MailMessagePersistenceAdapter implements MailMessageRepository {

    private final MailMessageSpringDataRepository messageRepository;
    private final MailAttachmentSpringDataRepository attachmentRepository;
    private final MailMessageMapper messageMapper;
    private final MailAttachmentMapper attachmentMapper;

    public MailMessagePersistenceAdapter(
            MailMessageSpringDataRepository messageRepository,
            MailAttachmentSpringDataRepository attachmentRepository,
            MailMessageMapper messageMapper,
            MailAttachmentMapper attachmentMapper) {
        this.messageRepository = messageRepository;
        this.attachmentRepository = attachmentRepository;
        this.messageMapper = messageMapper;
        this.attachmentMapper = attachmentMapper;
    }

    @Override
    public boolean existsByAccountIdAndGmailMessageId(Long accountId, String gmailMessageId) {
        return messageRepository.existsByAccountIdAndGmailMessageId(accountId, gmailMessageId);
    }

    @Override
    public boolean existsByAccountId(Long accountId) {
        return messageRepository.existsByAccountId(accountId);
    }

    @Override
    @Transactional
    public MailMessageRecord saveMessageWithAttachments(
            MailMessageRecord message, List<MailAttachmentRecord> attachments) {
        MailMessageJpaEntity savedMessage =
                messageRepository.saveAndFlush(messageMapper.toEntity(message));
        if (attachments != null && !attachments.isEmpty()) {
            List<MailAttachmentJpaEntity> entities = attachments.stream()
                    .map(attachment ->
                            attachmentMapper.toEntity(attachment, savedMessage.getId()))
                    .toList();
            attachmentRepository.saveAll(entities);
            attachmentRepository.flush();
        }
        return messageMapper.toDomain(savedMessage);
    }

    @Override
    public MailMessagePage findPage(
            Long accountId, MailMessageFilter filter, int page, int size) {
        Specification<MailMessageJpaEntity> specification =
                MailMessageSpecifications.filterBy(accountId, filter);
        PageRequest pageRequest = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.desc("receivedAt"), Sort.Order.desc("id")));
        Page<MailMessageJpaEntity> result = messageRepository.findAll(specification, pageRequest);
        List<MailMessageRecord> content = result.getContent().stream()
                .map(messageMapper::toDomain)
                .toList();
        return new MailMessagePage(
                content, page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Override
    public Optional<MailMessageRecord> findById(Long messageId) {
        return messageRepository.findById(messageId).map(messageMapper::toDomain);
    }

    @Override
    public List<MailAttachmentRecord> findAttachmentsByMessageId(Long messageId) {
        return attachmentRepository.findByMessageIdOrderByIdAsc(messageId).stream()
                .map(attachmentMapper::toDomain)
                .toList();
    }

    @Override
    public List<MailMessageRecord> findMatchCandidates(
            Long accountId, Instant receivedFrom, Boolean hasAttachments, int page, int size) {
        Specification<MailMessageJpaEntity> specification =
                MailMessageSpecifications.matchCandidates(accountId, receivedFrom, hasAttachments);
        PageRequest pageRequest = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.desc("receivedAt"), Sort.Order.desc("id")));
        return messageRepository.findAll(specification, pageRequest).getContent().stream()
                .map(messageMapper::toDomain)
                .toList();
    }

    @Override
    public List<MailAttachmentRecord> findAttachmentsByMessageIds(List<Long> messageIds) {
        if (messageIds == null || messageIds.isEmpty()) {
            return List.of();
        }
        return attachmentRepository.findByMessageIdInOrderByIdAsc(messageIds).stream()
                .map(attachmentMapper::toDomain)
                .toList();
    }

    @Override
    public List<MailMessageRecord> findReconciliationCandidates(
            Long accountId, Long afterId, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        Specification<MailMessageJpaEntity> specification =
                MailMessageSpecifications.reconciliationCandidates(accountId, afterId);
        PageRequest pageRequest = PageRequest.of(
                0, limit, Sort.by(Sort.Order.asc("id")));
        return messageRepository.findAll(specification, pageRequest).getContent().stream()
                .map(messageMapper::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public boolean reconcileMessageAttachments(
            Long messageId, boolean hasAttachments, List<MailAttachmentRecord> attachments) {
        Optional<MailMessageJpaEntity> existing = messageRepository.findById(messageId);
        if (existing.isEmpty()) {
            return false;
        }
        MailMessageJpaEntity message = existing.get();
        message.updateHasAttachments(hasAttachments);
        messageRepository.saveAndFlush(message);
        if (attachments != null && !attachments.isEmpty()) {
            Set<String> existingPartIds = new HashSet<>();
            for (MailAttachmentJpaEntity attachment
                    : attachmentRepository.findByMessageIdOrderByIdAsc(messageId)) {
                existingPartIds.add(attachment.getPartId());
            }
            List<MailAttachmentJpaEntity> missing = new ArrayList<>();
            for (MailAttachmentRecord attachment : attachments) {
                if (attachment != null && existingPartIds.add(attachment.partId())) {
                    missing.add(attachmentMapper.toEntity(attachment, messageId));
                }
            }
            if (!missing.isEmpty()) {
                attachmentRepository.saveAll(missing);
                attachmentRepository.flush();
            }
        }
        return true;
    }
}
