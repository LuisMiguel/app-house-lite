package com.apphouse.mailbox.api.dto;

import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import java.time.Instant;

/**
 * Adjunto de un correo expuesto por la API, sin identificador de Gmail ni ruta local.
 */
public record MailMessageAttachmentResponse(
        Long id,
        String partId,
        String filename,
        String mimeType,
        long sizeBytes,
        String sha256,
        MailAttachmentStatus status,
        Instant downloadedAt) {
}
