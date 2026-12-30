package com.apphouse.mailbox.domain.model;

import java.util.Arrays;
import java.util.Objects;

/**
 * Adjunto descargado de Gmail con su nombre, tipo MIME y contenido binario. El contenido se copia
 * de forma defensiva en construcción y lectura, se compara por valor y se redacta en
 * {@code toString}.
 */
public record MailAttachment(String filename, String mimeType, byte[] content) {

    public MailAttachment {
        content = content == null ? null : content.clone();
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
        if (!(other instanceof MailAttachment that)) {
            return false;
        }
        return Objects.equals(filename, that.filename)
                && Objects.equals(mimeType, that.mimeType)
                && Arrays.equals(content, that.content);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(filename, mimeType);
        return 31 * result + Arrays.hashCode(content);
    }

    @Override
    public String toString() {
        return "MailAttachment[filename=" + filename
                + ", mimeType=" + mimeType
                + ", content=***]";
    }
}
