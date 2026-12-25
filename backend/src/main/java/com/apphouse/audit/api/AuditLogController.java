package com.apphouse.audit.api;

import com.apphouse.audit.api.dto.AuditLogPageResponse;
import com.apphouse.audit.api.mapper.AuditLogResponseMapper;
import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditLogQuery;
import com.apphouse.audit.domain.port.in.AuditLogQueryUseCase;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import com.apphouse.shared.api.error.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST de consulta de auditoría. Sin lógica de negocio: valida parámetros,
 * delega en el caso de uso y traduce sus rechazos a excepciones uniformes.
 */
@RestController
@RequestMapping("/api/v1/audit-logs")
@Validated
public class AuditLogController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final AuditLogQueryUseCase auditLogQueryUseCase;
    private final AuditLogResponseMapper responseMapper;

    public AuditLogController(
            AuditLogQueryUseCase auditLogQueryUseCase,
            AuditLogResponseMapper responseMapper) {
        this.auditLogQueryUseCase = auditLogQueryUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Consultar registros de auditoría",
            description = "Devuelve los registros de auditoría paginados y ordenados por fecha e "
                    + "id descendentes. Admiten filtros opcionales por actor (userId), código de "
                    + "acción exacto y rango inclusivo de fechas ISO-8601. Requiere rol READER o "
                    + "ADMIN sobre el módulo 'access-logs'; cada actor solo ve los registros cuyo "
                    + "grupo está en su subárbol y los registros sin grupo solo los ve el alcance "
                    + "que incluye la raíz.",
            tags = "audit",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página de registros de auditoría",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = AuditLogPageResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Validación de parámetros fallida o fecha no ISO-8601",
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
            description = "Sin rol, con NO_ACCESS, módulo inactivo o sin alcance disponible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public AuditLogPageResponse list(
            @Parameter(description = "Filtra por identificador del actor")
            @RequestParam(name = "userId", required = false) Long userId,
            @Parameter(description = "Código exacto de acción de auditoría")
            @RequestParam(name = "action", required = false)
                    @Pattern(regexp = AuditActions.ACTION_PATTERN) String action,
            @Parameter(description = "Fecha/hora mínima inclusiva en ISO-8601")
            @RequestParam(name = "from", required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @Parameter(description = "Fecha/hora máxima inclusiva en ISO-8601")
            @RequestParam(name = "to", required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        try {
            return responseMapper.toPageResponse(auditLogQueryUseCase.listAuditLogs(
                    authentication.getName(),
                    new AuditLogQuery(userId, action, from, to),
                    page,
                    size));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    private static RuntimeException translate(RuntimeException ex) {
        if (ex instanceof AuthenticationRequiredException) {
            return new InsufficientAuthenticationException("Authentication required");
        }
        if (ex instanceof ModuleInaccessibleException || ex instanceof ScopeViolationException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (ex instanceof IllegalArgumentException) {
            return new ApiException(ErrorCode.VALIDATION_ERROR);
        }
        return ex;
    }
}
