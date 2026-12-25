package com.apphouse.audit.api;

import com.apphouse.audit.api.dto.AccessLogPageResponse;
import com.apphouse.audit.api.mapper.AccessLogResponseMapper;
import com.apphouse.audit.domain.model.AccessLogQuery;
import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.audit.domain.port.in.AccessLogQueryUseCase;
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
 * Adaptador de entrada REST de consulta de eventos de acceso. Sin lógica de negocio: valida
 * parámetros, delega en el caso de uso y traduce sus rechazos a excepciones uniformes.
 */
@RestController
@RequestMapping("/api/v1/access-logs")
@Validated
public class AccessLogController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;
    private static final String TYPE_PATTERN =
            "LOGIN_OK|LOGIN_DENIED_PENDING|LOGIN_DENIED_REJECTED|LOGIN_DENIED_DISABLED"
                    + "|LOGIN_DENIED_DOMAIN|LOGIN_DENIED_EMAIL_NOT_VERIFIED|LOGIN_FAILED|LOGOUT";

    private final AccessLogQueryUseCase accessLogQueryUseCase;
    private final AccessLogResponseMapper responseMapper;

    public AccessLogController(
            AccessLogQueryUseCase accessLogQueryUseCase,
            AccessLogResponseMapper responseMapper) {
        this.accessLogQueryUseCase = accessLogQueryUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Consultar eventos de acceso",
            description = "Devuelve los eventos de acceso paginados y ordenados por fecha e id "
                    + "descendentes. Admiten filtros opcionales por usuario, tipo de evento y "
                    + "rango inclusivo de fechas ISO-8601. Requiere rol READER o ADMIN sobre el "
                    + "módulo 'access-logs'; cada actor solo ve los eventos de usuarios de su "
                    + "subárbol actual; los eventos sin usuario o de usuarios sin grupo solo los "
                    + "ve el alcance que incluye la raíz.",
            tags = "audit",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página de eventos de acceso",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = AccessLogPageResponse.class)))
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
    public AccessLogPageResponse list(
            @Parameter(description = "Filtra por identificador de usuario registrado")
            @RequestParam(name = "userId", required = false) Long userId,
            @Parameter(description = "Tipo de evento de acceso exacto")
            @RequestParam(name = "type", required = false) @Pattern(regexp = TYPE_PATTERN)
                    String type,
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
            AccessLogType parsedType = type == null ? null : AccessLogType.valueOf(type);
            return responseMapper.toPageResponse(accessLogQueryUseCase.listAccessLogs(
                    authentication.getName(),
                    new AccessLogQuery(userId, parsedType, from, to),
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
