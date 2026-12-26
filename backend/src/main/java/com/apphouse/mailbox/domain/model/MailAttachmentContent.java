package com.apphouse.mailbox.domain.model;

import java.util.Arrays;

/**
 * Contenido descargado de un adjunto listo para servirse por la API. No expone ruta local ni ids
 * de Gmail. La copia del contenido es defensiva.
 */
public record MailAttachmentContent(
        Long attachmentId,
        String filename,
        String mimeType,
        byte[] content,
        long sizeBytes) {

    public MailAttachmentContent {
        if (attachmentId == null) {
            throw new IllegalArgumentException("Mail attachment content id must not be null");
        }
        if (sizeBytes < 0) {
            throw new IllegalArgumentException(
                    "Mail attachment content sizeBytes must be greater than or equal to 0");
        }
        if (content == null) {
            throw new IllegalArgumentException("Mail attachment content must not be null");
        }
        content = content.clone();
    }

    @Override
    public byte[] content() {
        return content == null ? null : content.clone();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof MailAttachmentContent that)) {
            return false;
        }
        return sizeBytes == that.sizeBytes
                && attachmentId.equals(that.attachmentId)
                && java.util.Objects.equals(filename, that.filename)
                && java.util.Objects.equals(mimeType, that.mimeType)
                && Arrays.equals(content, that.content);
    }

    @Override
    public int hashCode() {
        int result = java.util.Objects.hash(attachmentId, filename, mimeType, sizeBytes);
        return 31 * result + Arrays.hashCode(content);
    }

    @Override
    public String toString() {
        return "MailAttachmentContent[attachmentId=" + attachmentId
                + ", mimeType=" + mimeType
                + ", sizeBytes=" + sizeBytes
                + ", content=***]";
    }
}
