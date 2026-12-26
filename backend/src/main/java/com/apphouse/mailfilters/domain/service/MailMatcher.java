package com.apphouse.mailfilters.domain.service;

import com.apphouse.mailfilters.domain.model.AttachmentCriteria;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterSettings;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Único componente de coincidencia del sistema: decide si un correo con sus adjuntos coincide con
 * un filtro y reconstruye páginas exactas de correos coincidentes de una cuenta. La vista previa,
 * la descarga de adjuntos y la ejecución periódica lo reutilizan sin duplicar reglas. Java puro
 * salvo SLF4J para el aviso de regex inválida o agotada; nunca registra asunto, remitente ni
 * contenido.
 */
public class MailMatcher {

    private static final Logger log = LoggerFactory.getLogger(MailMatcher.class);
    static final int CANDIDATE_BATCH_SIZE = 100;
    private static final int MAX_PAGE_SIZE = 100;

    private final MailMessageRepository mailMessageRepository;
    private final MailFilterSettings settings;

    public MailMatcher(
            MailMessageRepository mailMessageRepository, MailFilterSettings settings) {
        if (mailMessageRepository == null) {
            throw new IllegalArgumentException("Mail message repository must not be null");
        }
        if (settings == null) {
            throw new IllegalArgumentException("Mail filter settings must not be null");
        }
        this.mailMessageRepository = mailMessageRepository;
        this.settings = settings;
    }

    /**
     * Decide si el correo coincide con el filtro aplicando todos los criterios con AND. Un filtro
     * de otra cuenta nunca coincide. Los adjuntos solo se evalúan si el filtro declara criterios
     * de adjunto.
     */
    public boolean matches(
            MailFilter filter,
            MailMessageRecord message,
            List<MailAttachmentRecord> attachments) {
        if (filter == null) {
            throw new IllegalArgumentException("Mail filter must not be null");
        }
        if (message == null) {
            throw new IllegalArgumentException("Mail message must not be null");
        }
        List<MailAttachmentRecord> effectiveAttachments =
                attachments == null ? List.of() : attachments;
        if (!Objects.equals(filter.accountId(), message.accountId())) {
            return false;
        }
        MailFilterCriteria criteria = filter.criteria();
        if (!matchesText(filter, criteria.sender(), message.sender(), "sender")) {
            return false;
        }
        if (!matchesText(filter, criteria.subject(), message.subject(), "subject")) {
            return false;
        }
        if (criteria.hasAttachment() != null
                && criteria.hasAttachment() != message.hasAttachments()) {
            return false;
        }
        if (criteria.receivedFrom() != null
                && message.receivedAt().isBefore(criteria.receivedFrom())) {
            return false;
        }
        if (criteria.attachment() != null
                && !matchesAttachment(filter, criteria.attachment(), effectiveAttachments)) {
            return false;
        }
        return true;
    }

    /**
     * Recorre los candidatos de la cuenta en lotes de 100 con el prefiltro SQL seguro (cuenta, fecha
     * desde y {@code has_attachments} exacto), carga adjuntos por lote solo si hay criterios de
     * adjunto y devuelve la página exacta de coincidencias reales.
     */
    public MailMatchPage findMatches(MailFilter filter, int page, int size) {
        if (filter == null) {
            throw new IllegalArgumentException("Mail filter must not be null");
        }
        if (page < 0) {
            throw new IllegalArgumentException("Page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Size must be between 1 and " + MAX_PAGE_SIZE);
        }
        MailFilterCriteria criteria = filter.criteria();
        boolean needsAttachments = criteria.attachment() != null;
        List<MailMessageRecord> matched = new ArrayList<>();
        int candidatePage = 0;
        while (true) {
            List<MailMessageRecord> batch = mailMessageRepository.findMatchCandidates(
                    filter.accountId(),
                    criteria.receivedFrom(),
                    criteria.hasAttachment(),
                    candidatePage,
                    CANDIDATE_BATCH_SIZE);
            if (batch == null || batch.isEmpty()) {
                break;
            }
            Map<Long, List<MailAttachmentRecord>> attachmentsByMessage = Collections.emptyMap();
            if (needsAttachments) {
                List<Long> messageIds = batch.stream()
                        .map(MailMessageRecord::id)
                        .filter(Objects::nonNull)
                        .toList();
                List<MailAttachmentRecord> batchAttachments = messageIds.isEmpty()
                        ? List.of()
                        : mailMessageRepository.findAttachmentsByMessageIds(messageIds);
                attachmentsByMessage = groupAttachments(batchAttachments);
            }
            for (MailMessageRecord message : batch) {
                List<MailAttachmentRecord> messageAttachments =
                        attachmentsByMessage.getOrDefault(message.id(), List.of());
                if (matches(filter, message, messageAttachments)) {
                    matched.add(message);
                }
            }
            if (batch.size() < CANDIDATE_BATCH_SIZE) {
                break;
            }
            candidatePage++;
        }
        long totalElements = matched.size();
        int totalPages = totalElements == 0
                ? 0
                : (int) ((totalElements + size - 1) / size);
        long offset = (long) page * size;
        List<MailMessageRecord> content;
        if (offset >= totalElements) {
            content = List.of();
        } else {
            int fromIndex = (int) offset;
            int toIndex = (int) Math.min(totalElements, offset + size);
            content = List.copyOf(matched.subList(fromIndex, toIndex));
        }
        return new MailMatchPage(content, page, size, totalElements, totalPages);
    }

    private boolean matchesAttachment(
            MailFilter filter,
            AttachmentCriteria criteria,
            List<MailAttachmentRecord> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return false;
        }
        for (MailAttachmentRecord attachment : attachments) {
            if (attachment == null) {
                continue;
            }
            if (criteria.filename() != null
                    && !matchesText(
                            filter, criteria.filename(), attachment.filename(),
                            "attachment.filename")) {
                continue;
            }
            if (criteria.mimeType() != null
                    && !matchesText(
                            filter, criteria.mimeType(), attachment.mimeType(),
                            "attachment.mimeType")) {
                continue;
            }
            return true;
        }
        return false;
    }

    private boolean matchesText(
            MailFilter filter, TextCriterion criterion, String text, String field) {
        if (criterion == null) {
            return true;
        }
        if (text == null) {
            return false;
        }
        return switch (criterion.mode()) {
            case EQUALS -> text.equalsIgnoreCase(criterion.value());
            case CONTAINS -> text.toLowerCase(Locale.ROOT)
                    .contains(criterion.value().toLowerCase(Locale.ROOT));
            case REGEX -> matchesRegex(filter, text, criterion.value(), field);
        };
    }

    private boolean matchesRegex(
            MailFilter filter, String text, String patternValue, String field) {
        if (patternValue.length() > settings.regexMaxLength()) {
            log.warn(
                    "Mail filter {} has a regex on field {} longer than the configured maximum; "
                            + "treated as non-matching",
                    filter.id(), field);
            return false;
        }
        Pattern pattern;
        try {
            pattern = Pattern.compile(patternValue);
        } catch (PatternSyntaxException ex) {
            log.warn(
                    "Mail filter {} has an invalid regex on field {}; treated as non-matching",
                    filter.id(), field);
            return false;
        }
        long deadlineNanos = System.nanoTime() + settings.regexTimeout().toNanos();
        try {
            DeadlineCharSequence bounded = new DeadlineCharSequence(text, deadlineNanos);
            return pattern.matcher(bounded).find();
        } catch (RegexTimeoutException ex) {
            log.warn(
                    "Mail filter {} regex on field {} exceeded the evaluation timeout; "
                            + "treated as non-matching",
                    filter.id(), field);
            return false;
        } catch (StackOverflowError ex) {
            log.warn(
                    "Mail filter {} regex on field {} exhausted the stack; "
                            + "treated as non-matching",
                    filter.id(), field);
            return false;
        }
    }

    private static Map<Long, List<MailAttachmentRecord>> groupAttachments(
            List<MailAttachmentRecord> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, List<MailAttachmentRecord>> grouped = new HashMap<>();
        for (MailAttachmentRecord attachment : attachments) {
            if (attachment == null || attachment.messageId() == null) {
                continue;
            }
            grouped.computeIfAbsent(attachment.messageId(), key -> new ArrayList<>())
                    .add(attachment);
        }
        return grouped;
    }

    private static final class RegexTimeoutException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private RegexTimeoutException() {
            super(null, null, false, false);
        }
    }

    private static final class DeadlineCharSequence implements CharSequence {

        private final String delegate;
        private final long deadlineNanos;

        private DeadlineCharSequence(String delegate, long deadlineNanos) {
            this.delegate = delegate;
            this.deadlineNanos = deadlineNanos;
        }

        @Override
        public int length() {
            return delegate.length();
        }

        @Override
        public char charAt(int index) {
            if (System.nanoTime() - deadlineNanos > 0) {
                throw new RegexTimeoutException();
            }
            return delegate.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return new DeadlineCharSequence(delegate.substring(start, end), deadlineNanos);
        }

        @Override
        public String toString() {
            return delegate;
        }
    }
}
