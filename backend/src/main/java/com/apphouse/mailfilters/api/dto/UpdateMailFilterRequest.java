package com.apphouse.mailfilters.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code PUT /api/v1/mail-filters/{id}} con la versión leída previamente. La contraseña
 * de procesado es opcional, de solo escritura y nunca aparece en respuestas, auditoría ni
 * {@code toString}.
 */
public record UpdateMailFilterRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description,
        @NotNull Long accountId,
        @NotNull @Valid MailFilterCriteriaDto criteria,
        @NotBlank @Size(max = 64) String processorCode,
        @NotNull @Min(1) Integer periodicityMinutes,
        @Size(max = 500)
        @Schema(
                description = "Nueva contraseña de apertura de PDFs; omitir o vacío conserva la "
                        + "actual",
                maxLength = 500,
                writeOnly = true)
        String processorPassword,
        @Schema(description = "Elimina la contraseña guardada si es true; incompatible con "
                + "processorPassword no vacío")
        Boolean clearProcessorPassword,
        @NotNull @Min(0) Integer version) {

    @Override
    public String toString() {
        return "UpdateMailFilterRequest[name=" + name
                + ", description=" + description
                + ", accountId=" + accountId
                + ", criteria=" + criteria
                + ", processorCode=" + processorCode
                + ", periodicityMinutes=" + periodicityMinutes
                + ", processorPassword=" + (processorPassword == null ? "null" : "REDACTED")
                + ", clearProcessorPassword=" + clearProcessorPassword
                + ", version=" + version
                + "]";
    }
}
