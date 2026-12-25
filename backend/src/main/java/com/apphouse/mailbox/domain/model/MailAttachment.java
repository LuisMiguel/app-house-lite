package com.apphouse.mailbox.domain.model;

/**
 * Adjunto descargado de Gmail con su nombre, tipo MIME y contenido binario.
 */
public record MailAttachment(String filename, String mimeType, byte[] content) {
}
