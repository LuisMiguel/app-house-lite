package com.apphouse.shared.api.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

/**
 * Mantiene sincronizado el catálogo {@code docs/api/error-codes.md} con las enumeraciones de
 * códigos de error y de error por campo.
 */
class ErrorCodesCatalogTest {

    @Test
    void catalogDocumentsEveryErrorCode() throws IOException {
        String catalog = loadCatalog();
        for (ErrorCode code : ErrorCode.values()) {
            assertThat(catalog)
                    .as("Falta el código %s en docs/api/error-codes.md", code.name())
                    .contains(code.name());
        }
    }

    @Test
    void catalogDocumentsEveryFieldErrorCode() throws IOException {
        String catalog = loadCatalog();
        for (FieldErrorCode code : FieldErrorCode.values()) {
            assertThat(catalog)
                    .as("Falta el código de campo %s en docs/api/error-codes.md", code.name())
                    .contains(code.name());
        }
    }

    @Test
    void everyErrorCodeExposesStatusAndMessage() {
        for (ErrorCode code : ErrorCode.values()) {
            assertThat(code.status()).isBetween(400, 599);
            assertThat(code.message()).isNotBlank();
        }
    }

    @Test
    void errorResponseNormalizesNullListsToEmpty() {
        ErrorResponse response = new ErrorResponse(400, "VALIDATION_ERROR", "Error", null, null,
                null, "/path");

        assertThat(response.details()).isEmpty();
        assertThat(response.fieldErrors()).isEmpty();
    }

    private static String loadCatalog() throws IOException {
        Path current = Paths.get("").toAbsolutePath();
        while (current != null) {
            Path candidate = current.resolve("docs/api/error-codes.md");
            if (Files.isRegularFile(candidate)) {
                return Files.readString(candidate, StandardCharsets.UTF_8);
            }
            current = current.getParent();
        }
        throw new IllegalStateException("No se encontró docs/api/error-codes.md");
    }
}
