package com.apphouse.mailbox.domain.port.out;

import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailMessage;
import com.apphouse.mailbox.domain.model.MailboxMessagePage;
import com.apphouse.mailbox.domain.model.MailMessageQuery;

/**
 * Puerto de dominio de acceso de solo lectura a Gmail. Expone modelos propios sin SDK de Google.
 */
public interface MailboxGateway {

    MailboxMessagePage listMessages(String accessToken, MailMessageQuery query);

    MailMessage getMessage(String accessToken, String messageId);

    MailAttachment downloadAttachment(String accessToken, String messageId, String partId);
}
