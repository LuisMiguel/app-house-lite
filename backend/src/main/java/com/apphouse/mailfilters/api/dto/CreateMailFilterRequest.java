package com.apphouse.mailfilters.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code POST /api/v1/mail-filters}: el filtro se crea siempre inactivo. La contraseña
 * de procesado es opcional, de solo escritura y nunca aparece en respuestas, auditoría ni
 * {@code toString}.
 */
public record CreateMailFilterRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description,
        @NotNull Long accountId,
        @NotNull @Valid MailFilterCriteriaDto criteria,
        @NotBlank @Size(max = 64) String processorCode,
        @NotNull @Min(1) Integer periodicityMinutes,
        @Size(max = 500)
        @Schema(
                description = "Contraseña de apertura de PDFs cifrada; opcional y de solo escritura",
                maxLength = 500,
                writeOnly = true)
        String processorPassword) {

    @Override
    public String toString() {
        return "CreateMailFilterRequest[name=" + name
                + ", description=" + description
                + ", accountId=" + accountId
                + ", criteria=" + criteria
                + ", processorCode=" + processorCode
                + ", periodicityMinutes=" + periodicityMinutes
                + ", processorPassword=" + (processorPassword == null ? "null" : "REDACTED")
                + "]";
    }
}
