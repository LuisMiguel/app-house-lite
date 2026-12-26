package com.apphouse.mailbox.domain.port.out;

/**
 * Puerto de almacenamiento binario de adjuntos bajo un directorio base. Las rutas son relativas al
 * directorio base y las validaciones contra path traversal las aplica el adaptador.
 */
public interface MailAttachmentStoragePort {

    String store(
            Long accountId, Long messageId, Long attachmentId, String filename, byte[] content);

    boolean exists(String relativePath);

    byte[] read(String relativePath);

    void delete(String relativePath);
}
