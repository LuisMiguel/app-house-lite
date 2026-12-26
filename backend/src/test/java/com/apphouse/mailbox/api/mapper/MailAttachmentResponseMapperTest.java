package com.apphouse.mailbox.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.mailbox.domain.model.MailAttachmentContent;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

class MailAttachmentResponseMapperTest {

    private final MailAttachmentResponseMapper mapper = new MailAttachmentResponseMapper();

    @Test
    void buildsBinaryResponseWithSafeHeaders() {
        byte[] content = "pdf-data".getBytes(StandardCharsets.UTF_8);
        MailAttachmentContent attachment = new MailAttachmentContent(
                21L, "factura 2026/01 \"final\".pdf", "application/pdf", content, content.length);

        ResponseEntity<byte[]> response = mapper.toDownloadResponse(attachment);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(content);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(response.getHeaders().getContentLength()).isEqualTo(content.length);
        assertThat(response.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        String disposition = response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        assertThat(disposition)
                .startsWith("attachment; filename=\"factura 2026_01 _final_.pdf\"; filename*=UTF-8''")
                .doesNotContain("\r")
                .doesNotContain("\n")
                .contains("%2F")
                .contains("%20")
                .contains("%22");
    }

    @Test
    void fallsBackToOctetStreamForMissingOrInvalidMimeType() {
        assertThat(mapper.safeContentType(null)).isEqualTo("application/octet-stream");
        assertThat(mapper.safeContentType(" ")).isEqualTo("application/octet-stream");
        assertThat(mapper.safeContentType("not a mime type"))
                .isEqualTo("application/octet-stream");
        assertThat(mapper.safeContentType("application/pdf\r\nX-Evil: 1"))
                .isEqualTo("application/octet-stream");
        assertThat(mapper.safeContentType("application/pdf")).isEqualTo("application/pdf");
        assertThat(mapper.safeContentType("text/plain;charset=UTF-8"))
                .isEqualTo("text/plain;charset=UTF-8");
    }

    @Test
    void contentDispositionHandlesNullBlankAndNonAsciiFilenames() {
        assertThat(mapper.contentDisposition(null, 21L))
                .isEqualTo("attachment; filename=\"attachment-21\"; filename*=UTF-8''attachment-21");
        assertThat(mapper.contentDisposition("   ", 21L))
                .isEqualTo("attachment; filename=\"attachment-21\"; filename*=UTF-8''attachment-21");

        String disposition = mapper.contentDisposition("factura nº1\r\n.pdf", 21L);
        assertThat(disposition)
                .startsWith("attachment; filename=\"factura n_1__.pdf\"; filename*=UTF-8''")
                .doesNotContain("\r")
                .doesNotContain("\n")
                .contains("%C2%BA")
                .contains("%0D%0A");
    }

    @Test
    void rejectsNullContent() {
        assertThatThrownBy(() -> mapper.toDownloadResponse(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
