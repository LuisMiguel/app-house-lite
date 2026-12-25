package com.apphouse.mailbox.domain.port.in;

import com.apphouse.mailbox.domain.model.MailMessageDetail;
import com.apphouse.mailbox.domain.model.MailMessageFilter;
import com.apphouse.mailbox.domain.model.MailMessagePage;

/**
 * Puerto de entrada de consulta de correos sincronizados y sus adjuntos.
 */
public interface MailMessageUseCase {

    MailMessagePage listMessages(
            String actorEmail, Long accountId, MailMessageFilter filter, int page, int size);

    MailMessageDetail getMessage(String actorEmail, Long messageId);
}
