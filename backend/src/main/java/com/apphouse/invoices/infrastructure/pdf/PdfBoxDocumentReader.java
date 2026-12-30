package com.apphouse.invoices.infrastructure.pdf;

import com.apphouse.invoices.domain.model.PdfReadResult;
import com.apphouse.invoices.domain.model.PdfTextLine;
import com.apphouse.invoices.domain.port.out.PdfDocumentReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * Adaptador de {@link PdfDocumentReader} basado en PDFBox 3 (sin OCR). Extrae el texto por páginas,
 * línea y posición, agrupa las palabras de una misma línea en fragmentos separados por columnas y
 * devuelve un resultado tipado sin exponer el contenido en caso de error. No registra contenido,
 * contraseña ni bytes.
 */
public class PdfBoxDocumentReader implements PdfDocumentReader {

    @Override
    public PdfReadResult read(byte[] content, String password) {
        if (content == null || content.length == 0) {
            return PdfReadResult.textUnavailable();
        }
        String effectivePassword =
                password == null || password.isEmpty() ? null : password;
        try (PDDocument document = load(content, effectivePassword)) {
            if (!document.getCurrentAccessPermission().canExtractContent()) {
                return PdfReadResult.textUnavailable();
            }
            PositionalTextStripper stripper = new PositionalTextStripper();
            stripper.setSortByPosition(true);
            stripper.getText(document);
            List<PdfTextLine> lines = stripper.toLines();
            if (lines.isEmpty()) {
                return PdfReadResult.textUnavailable();
            }
            return PdfReadResult.ready(lines);
        } catch (InvalidPasswordException ex) {
            return effectivePassword == null
                    ? PdfReadResult.passwordRequired()
                    : PdfReadResult.passwordInvalid();
        } catch (IOException | RuntimeException ex) {
            return PdfReadResult.textUnavailable();
        }
    }

    private static PDDocument load(byte[] content, String password) throws IOException {
        if (password == null) {
            return Loader.loadPDF(content);
        }
        return Loader.loadPDF(content, password);
    }

    /**
     * Captura cada fragmento escrito por PDFBox con su página y coordenadas y los agrupa en líneas
     * y fragmentos separados por huecos horizontales amplios (columnas).
     */
    private static final class PositionalTextStripper extends PDFTextStripper {

        private static final double ROW_TOLERANCE = 2.5;
        private static final double FRAGMENT_GAP = 12.0;

        private final List<TextChunk> chunks = new ArrayList<>();

        private PositionalTextStripper() throws IOException {
            super();
        }

        @Override
        protected void writeString(String text, List<TextPosition> textPositions) {
            if (text == null || text.isBlank()) {
                return;
            }
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return;
            }
            double x = 0;
            double endX = 0;
            double y = 0;
            if (textPositions != null && !textPositions.isEmpty()) {
                TextPosition first = textPositions.get(0);
                TextPosition last = textPositions.get(textPositions.size() - 1);
                x = first.getXDirAdj();
                y = first.getYDirAdj();
                endX = last.getXDirAdj() + last.getWidthDirAdj();
            }
            chunks.add(new TextChunk(getCurrentPageNo(), x, endX, y, trimmed));
        }

        private List<PdfTextLine> toLines() {
            List<TextChunk> sorted = new ArrayList<>(chunks);
            sorted.sort(Comparator.comparingInt(TextChunk::page)
                    .thenComparingDouble(TextChunk::y)
                    .thenComparingDouble(TextChunk::x));
            List<PdfTextLine> lines = new ArrayList<>();
            int index = 0;
            while (index < sorted.size()) {
                TextChunk first = sorted.get(index);
                double rowY = first.y();
                List<TextChunk> row = new ArrayList<>();
                while (index < sorted.size()) {
                    TextChunk candidate = sorted.get(index);
                    if (candidate.page() != first.page()
                            || candidate.y() - rowY > ROW_TOLERANCE) {
                        break;
                    }
                    row.add(candidate);
                    index++;
                }
                row.sort(Comparator.comparingDouble(TextChunk::x));
                appendRowFragments(lines, row);
            }
            return lines;
        }

        private static void appendRowFragments(
                List<PdfTextLine> lines, List<TextChunk> row) {
            List<TextChunk> current = new ArrayList<>();
            double currentEnd = Double.NEGATIVE_INFINITY;
            for (TextChunk chunk : row) {
                if (current.isEmpty() || chunk.x() - currentEnd > FRAGMENT_GAP) {
                    flush(lines, current);
                    current = new ArrayList<>();
                    currentEnd = Double.NEGATIVE_INFINITY;
                }
                current.add(chunk);
                currentEnd = Math.max(currentEnd, chunk.endX());
            }
            flush(lines, current);
        }

        private static void flush(List<PdfTextLine> lines, List<TextChunk> items) {
            if (items.isEmpty()) {
                return;
            }
            TextChunk first = items.get(0);
            String text = items.stream()
                    .map(TextChunk::text)
                    .collect(Collectors.joining(" "));
            lines.add(new PdfTextLine(first.page(), first.x(), first.y(), text));
        }
    }

    private record TextChunk(int page, double x, double endX, double y, String text) {
    }
}
