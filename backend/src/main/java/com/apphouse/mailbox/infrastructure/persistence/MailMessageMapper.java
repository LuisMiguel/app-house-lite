package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailMessageRecord;
import java.util.Arrays;
import java.util.List;

/**
 * Mapeo explícito entre {@link MailMessageRecord} y {@link MailMessageJpaEntity}. La lista de
 * destinatarios se persiste unida por {@code ", "} y se reconstruye al leer.
 */
public class MailMessageMapper {

    private static final String RECIPIENTS_SEPARATOR = ", ";

    public MailMessageRecord toDomain(MailMessageJpaEntity entity) {
        return new MailMessageRecord(
                entity.getId(),
                entity.getAccountId(),
                entity.getGmailMessageId(),
                entity.getThreadId(),
                entity.getSender(),
                splitRecipients(entity.getRecipients()),
                entity.getSubject(),
                entity.getReceivedAt(),
                entity.getReadAt(),
                entity.isHasAttachments(),
                entity.getSnippet());
    }

    public MailMessageJpaEntity toEntity(MailMessageRecord message) {
        return new MailMessageJpaEntity(
                message.id(),
                message.accountId(),
                message.gmailMessageId(),
                message.threadId(),
                message.sender(),
                joinRecipients(message.recipients()),
                message.subject(),
                message.receivedAt(),
                message.readAt(),
                message.hasAttachments(),
                message.snippet());
    }

    private static String joinRecipients(List<String> recipients) {
        return recipients == null ? "" : String.join(RECIPIENTS_SEPARATOR, recipients);
    }

    private static List<String> splitRecipients(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(part -> !part.isEmpty())
                .toList();
    }
}
