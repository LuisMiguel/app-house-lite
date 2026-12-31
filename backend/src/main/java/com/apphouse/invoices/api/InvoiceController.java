package com.apphouse.invoices.api;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.invoices.api.dto.InvoiceDetailResponse;
import com.apphouse.invoices.api.dto.InvoicePageResponse;
import com.apphouse.invoices.api.mapper.InvoiceApiMapper;
import com.apphouse.invoices.domain.model.InvoiceNotFoundException;
import com.apphouse.invoices.domain.model.InvoiceQuery;
import com.apphouse.invoices.domain.port.in.InvoiceQueryUseCase;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import com.apphouse.shared.api.error.ErrorResponse;
import com.apphouse.shared.api.error.FieldErrorCode;
import com.apphouse.shared.api.error.FieldErrorDetail;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST de consulta de facturas (solo lectura). Sin lógica de negocio: delega
 * en el caso de uso y traduce sus rechazos a errores uniformes.
 */
@RestController
@RequestMapping("/api/v1/invoices")
@Validated
public class InvoiceController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final InvoiceQueryUseCase invoiceQueryUseCase;
    private final InvoiceApiMapper mapper;

    public InvoiceController(
            InvoiceQueryUseCase invoiceQueryUseCase, InvoiceApiMapper mapper) {
        this.invoiceQueryUseCase = invoiceQueryUseCase;
        this.mapper = mapper;
    }

    @Operation(
            summary = "Listar facturas visibles",
            description = "Devuelve las facturas del módulo en el subárbol visible del actor, "
                    + "ordenadas por fecha de emisión descendente y luego por id descendente. "
                    + "Admite filtros opcionales por proveedor, número de factura y número de "
                    + "documento parciales insensibles a mayúsculas y rango inclusivo de fecha "
                    + "de emisión. Requiere rol READER o ADMIN sobre el módulo 'invoices'.",
            tags = "invoices",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página de facturas visibles",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = InvoicePageResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Paginación, fecha o filtros inválidos",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Módulo inaccesible o actor sin alcance de grupos",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public InvoicePageResponse list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "supplier", required = false) String supplier,
            @RequestParam(name = "invoiceNumber", required = false) String invoiceNumber,
            @RequestParam(name = "documentNumber", required = false) String documentNumber,
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "to", required = false) String to,
            Authentication authentication) {
        try {
            InvoiceQuery query = new InvoiceQuery(
                    page,
                    size,
                    supplier,
                    invoiceNumber,
                    documentNumber,
                    parseDate("from", from),
                    parseDate("to", to));
            return mapper.toPageResponse(
                    invoiceQueryUseCase.listInvoices(authentication.getName(), query));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Consultar una factura",
            description = "Devuelve la cabecera, las líneas ordenadas y, si existe, el detalle de "
                    + "agua de una factura si pertenece al subárbol visible del actor; si no "
                    + "existe o queda fuera responde 404. Requiere rol READER o ADMIN sobre el "
                    + "módulo 'invoices'.",
            tags = "invoices",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Factura encontrada",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = InvoiceDetailResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Identificador de factura inválido",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Factura inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public InvoiceDetailResponse get(@PathVariable Long id, Authentication authentication) {
        try {
            return mapper.toDetailResponse(
                    invoiceQueryUseCase.getInvoice(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    private static LocalDate parseDate(String field, String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(rawValue.trim());
        } catch (DateTimeParseException ex) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    List.of(new FieldErrorDetail(
                            field,
                            FieldErrorCode.PATTERN.name(),
                            "Must match yyyy-MM-dd")));
        }
    }

    private static RuntimeException translate(RuntimeException ex) {
        if (ex instanceof AuthenticationRequiredException) {
            return new InsufficientAuthenticationException("Authentication required");
        }
        if (ex instanceof ModuleInaccessibleException
                || ex instanceof ScopeViolationException
                || ex instanceof InvoiceNotFoundException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (ex instanceof IllegalArgumentException) {
            return new ApiException(ErrorCode.VALIDATION_ERROR);
        }
        return ex;
    }
}
