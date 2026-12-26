package com.apphouse.mailbox.api.mapper;

import com.apphouse.mailbox.domain.model.MailAttachmentContent;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Construye la respuesta binaria de descarga de un adjunto con cabeceras seguras: MIME guardado
 * (o {@code application/octet-stream} si falta o no es parseable), longitud real, {@code nosniff} y
 * {@code Content-Disposition} con nombre ASCII seguro y variante RFC 5987 sin CR/LF.
 */
@Component
public class MailAttachmentResponseMapper {

    private static final String OCTET_STREAM = MediaType.APPLICATION_OCTET_STREAM_VALUE;
    private static final int MAX_ASCII_FILENAME_LENGTH = 150;

    public ResponseEntity<byte[]> toDownloadResponse(MailAttachmentContent content) {
        if (content == null) {
            throw new IllegalArgumentException("Mail attachment content is required");
        }
        byte[] body = content.content();
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.CONTENT_TYPE, safeContentType(content.mimeType()));
        headers.setContentLength(body.length);
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                contentDisposition(content.filename(), content.attachmentId()));
        headers.set("X-Content-Type-Options", "nosniff");
        return new ResponseEntity<>(body, headers, HttpStatus.OK);
    }

    public String safeContentType(String mimeType) {
        if (mimeType == null || mimeType.isBlank()) {
            return OCTET_STREAM;
        }
        if (mimeType.indexOf('\r') >= 0 || mimeType.indexOf('\n') >= 0) {
            return OCTET_STREAM;
        }
        try {
            MediaType parsed = MediaType.parseMediaType(mimeType.trim());
            return parsed.toString();
        } catch (RuntimeException ex) {
            return OCTET_STREAM;
        }
    }

    public String contentDisposition(String filename, Long attachmentId) {
        String asciiFallback = asciiFilename(filename, attachmentId);
        String source = filename == null || filename.isBlank() ? asciiFallback : filename;
        return "attachment; filename=\"" + asciiFallback
                + "\"; filename*=UTF-8''" + encodeRfc5987(source);
    }

    private static String asciiFilename(String filename, Long attachmentId) {
        String fallback = "attachment-" + attachmentId;
        if (filename == null || filename.isBlank()) {
            return fallback;
        }
        StringBuilder builder = new StringBuilder(filename.length());
        for (int i = 0; i < filename.length(); i++) {
            char c = filename.charAt(i);
            if (c < 0x20 || c > 0x7e || c == '"' || c == '\\' || c == '/') {
                builder.append('_');
            } else {
                builder.append(c);
            }
        }
        String candidate = builder.toString().trim();
        if (candidate.length() > MAX_ASCII_FILENAME_LENGTH) {
            candidate = candidate.substring(0, MAX_ASCII_FILENAME_LENGTH);
        }
        return candidate.isBlank() ? fallback : candidate;
    }

    private static String encodeRfc5987(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte raw : bytes) {
            int b = raw & 0xff;
            if ((b >= 'a' && b <= 'z')
                    || (b >= 'A' && b <= 'Z')
                    || (b >= '0' && b <= '9')
                    || isRfc5987AttrChar((char) b)) {
                builder.append((char) b);
            } else {
                builder.append('%');
                builder.append(Character.toUpperCase(Character.forDigit(b >> 4, 16)));
                builder.append(Character.toUpperCase(Character.forDigit(b & 0x0f, 16)));
            }
        }
        return builder.toString();
    }

    private static boolean isRfc5987AttrChar(char c) {
        return switch (c) {
            case '!', '#', '$', '&', '+', '-', '.', '^', '_', '`', '|', '~' -> true;
            default -> false;
        };
    }
}
