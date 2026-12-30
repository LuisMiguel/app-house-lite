package com.apphouse.invoices.domain.model;

import java.util.List;

/**
 * Resultado tipado de leer el texto de un PDF: líneas con posición o motivo de no disponibilidad.
 * Java puro.
 */
public record PdfReadResult(PdfReadStatus status, List<PdfTextLine> lines) {

    public PdfReadResult {
        if (status == null) {
            throw new IllegalArgumentException("PDF read status must not be null");
        }
        lines = lines == null ? List.of() : List.copyOf(lines);
        if (status == PdfReadStatus.READY && lines.isEmpty()) {
            throw new IllegalArgumentException("Ready PDF read result requires text lines");
        }
        if (status != PdfReadStatus.READY && !lines.isEmpty()) {
            throw new IllegalArgumentException(
                    "Non-ready PDF read result must not include text lines");
        }
    }

    public static PdfReadResult ready(List<PdfTextLine> lines) {
        return new PdfReadResult(PdfReadStatus.READY, lines);
    }

    public static PdfReadResult passwordRequired() {
        return new PdfReadResult(PdfReadStatus.PASSWORD_REQUIRED, List.of());
    }

    public static PdfReadResult passwordInvalid() {
        return new PdfReadResult(PdfReadStatus.PASSWORD_INVALID, List.of());
    }

    public static PdfReadResult textUnavailable() {
        return new PdfReadResult(PdfReadStatus.TEXT_UNAVAILABLE, List.of());
    }

    public boolean isReady() {
        return status == PdfReadStatus.READY;
    }
}
