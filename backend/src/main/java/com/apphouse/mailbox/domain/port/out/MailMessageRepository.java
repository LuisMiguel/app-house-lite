package com.apphouse.mailbox.domain.port.out;

import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailMessageFilter;
import com.apphouse.mailbox.domain.model.MailMessagePage;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import java.util.List;
import java.util.Optional;

/**
 * Puerto de persistencia de metadatos de correos y adjuntos sincronizados.
 */
public interface MailMessageRepository {

    boolean existsByAccountIdAndGmailMessageId(Long accountId, String gmailMessageId);

    boolean existsByAccountId(Long accountId);

    MailMessageRecord saveMessageWithAttachments(
            MailMessageRecord message, List<MailAttachmentRecord> attachments);

    MailMessagePage findPage(
            Long accountId, MailMessageFilter filter, int page, int size);

    Optional<MailMessageRecord> findById(Long messageId);

    List<MailAttachmentRecord> findAttachmentsByMessageId(Long messageId);
}
