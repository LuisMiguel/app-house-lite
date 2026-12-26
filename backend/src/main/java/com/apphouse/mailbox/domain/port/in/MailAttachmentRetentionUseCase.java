package com.apphouse.mailbox.domain.port.in;

/**
 * Caso de uso de retención de adjuntos: purga ficheros vencidos conservando los metadatos.
 */
public interface MailAttachmentRetentionUseCase {

    int purgeExpired();
}
