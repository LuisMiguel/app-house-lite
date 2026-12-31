package com.apphouse.invoices.domain.model;

/**
 * Fragmento de texto extraído de un PDF con su página y posición dentro de la página. Java puro.
 */
public record PdfTextLine(int page, double x, double y, String text) {

    public PdfTextLine {
        if (page < 1) {
            throw new IllegalArgumentException("PDF text line page must be greater than or equal to 1");
        }
        if (Double.isNaN(x) || Double.isInfinite(x)
                || Double.isNaN(y) || Double.isInfinite(y)) {
            throw new IllegalArgumentException("PDF text line coordinates must be finite");
        }
        if (text == null) {
            throw new IllegalArgumentException("PDF text line text must not be null");
        }
    }
}
