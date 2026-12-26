package com.apphouse.mailfilters.api;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailfilters.api.dto.MailFilterExecutionPageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterRunPageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterRunResponse;
import com.apphouse.mailfilters.api.dto.MailFilterSummaryResponse;
import com.apphouse.mailfilters.api.mapper.MailFilterApiMapper;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionPage;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunInProgressException;
import com.apphouse.mailfilters.domain.model.MailFilterRunPage;
import com.apphouse.mailfilters.domain.port.in.MailFilterExecutionUseCase;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import com.apphouse.shared.api.error.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST de ejecución manual, reproceso y consultas de ejecuciones de filtros.
 * Sin lógica de negocio: delega en el caso de uso y traduce sus rechazos a excepciones uniformes.
 */
@RestController
@RequestMapping("/api/v1/mail-filters")
@Validated
public class MailFilterExecutionController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final MailFilterExecutionUseCase mailFilterExecutionUseCase;
    private final MailFilterApiMapper mapper;

    public MailFilterExecutionController(
            MailFilterExecutionUseCase mailFilterExecutionUseCase,
            MailFilterApiMapper mapper) {
        this.mailFilterExecutionUseCase = mailFilterExecutionUseCase;
        this.mapper = mapper;
    }

    @Operation(
            summary = "Lanzar una ejecución manual de un filtro de correo",
            description = "Crea y encola un run MANUAL con el actor como responsable, también si "
                    + "el filtro está inactivo. Si ya hay una ejecución en curso para el filtro "
                    + "responde 409 FILTER_RUN_IN_PROGRESS. Requiere rol ADMIN sobre el módulo "
                    + "'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "202",
            description = "Run manual aceptado y en curso",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterRunResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Rol distinto de ADMIN en alcance o token CSRF inválido",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Ya hay una ejecución en curso para el filtro",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "500",
            description = "Error interno, incluido el rechazo del ejecutor acotado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(value = "/{id}/run", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MailFilterRunResponse run(@PathVariable Long id, Authentication authentication) {
        try {
            MailFilterRun run =
                    mailFilterExecutionUseCase.startManualRun(authentication.getName(), id);
            return mapper.toRunResponse(run);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Reprocesar correos de un filtro de correo",
            description = "Reinicia y encola un run MANUAL para reintentar las parejas en ERROR o "
                    + "FAILED, o todas las parejas con all=true (incluidas PROCESSED y PENDING). "
                    + "Si ya hay una ejecución en curso responde 409 FILTER_RUN_IN_PROGRESS. "
                    + "Requiere rol ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "202",
            description = "Run de reproceso aceptado y en curso",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterRunResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Parámetro all inválido",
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
            responseCode = "403",
            description = "Rol distinto de ADMIN en alcance o token CSRF inválido",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Ya hay una ejecución en curso para el filtro",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "500",
            description = "Error interno, incluido el rechazo del ejecutor acotado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(value = "/{id}/reprocess", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MailFilterRunResponse reprocess(
            @PathVariable Long id,
            @RequestParam(name = "all", defaultValue = "false") boolean all,
            Authentication authentication) {
        try {
            MailFilterRun run =
                    mailFilterExecutionUseCase.reprocess(authentication.getName(), id, all);
            return mapper.toRunResponse(run);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Reprocesar un correo concreto de un filtro de correo",
            description = "Reinicia y encola un run MANUAL que procesa solo la pareja indicada sin "
                    + "reevaluar criterios de coincidencia; si la pareja no existe responde 404. "
                    + "Si ya hay una ejecución en curso responde 409 FILTER_RUN_IN_PROGRESS. "
                    + "Requiere rol ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "202",
            description = "Run de reproceso individual aceptado y en curso",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterRunResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Rol distinto de ADMIN en alcance o token CSRF inválido",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Filtro, cuenta o ejecución inexistente o fuera de alcance",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Ya hay una ejecución en curso para el filtro",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "500",
            description = "Error interno, incluido el rechazo del ejecutor acotado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(
            value = "/{id}/executions/{messageId}/reprocess",
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MailFilterRunResponse reprocessMessage(
            @PathVariable Long id,
            @PathVariable Long messageId,
            Authentication authentication) {
        try {
            MailFilterRun run = mailFilterExecutionUseCase.reprocessMessage(
                    authentication.getName(), id, messageId);
            return mapper.toRunResponse(run);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Listar ejecuciones por correo de un filtro",
            description = "Devuelve las parejas filtro-correo paginadas por fecha del correo "
                    + "descendente (page >= 0, 1 <= size <= 100; por defecto 0/20), con asunto, "
                    + "remitente y fecha del mensaje y filtro opcional status. Requiere rol READER "
                    + "o ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página de ejecuciones del filtro",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterExecutionPageResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Validación de parámetros fallida",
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
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{id}/executions", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailFilterExecutionPageResponse listExecutions(
            @PathVariable Long id,
            @RequestParam(name = "status", required = false)
                    @Pattern(regexp = "PENDING|PROCESSED|ERROR|FAILED") String status,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        try {
            MailFilterExecutionStatus parsedStatus =
                    status == null ? null : MailFilterExecutionStatus.valueOf(status);
            MailFilterExecutionPage result = mailFilterExecutionUseCase.listExecutions(
                    authentication.getName(), id, parsedStatus, page, size);
            return mapper.toExecutionPageResponse(id, result);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Listar el histórico de ejecuciones de un filtro",
            description = "Devuelve los runs del filtro ordenados por fecha de inicio descendente "
                    + "(page >= 0, 1 <= size <= 100; por defecto 0/20). Requiere rol READER o "
                    + "ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página de runs del filtro",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterRunPageResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Paginación inválida",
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
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{id}/runs", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailFilterRunPageResponse listRuns(
            @PathVariable Long id,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        try {
            MailFilterRunPage result = mailFilterExecutionUseCase.listRuns(
                    authentication.getName(), id, page, size);
            return mapper.toRunPageResponse(result);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Consultar el resumen de ejecución de un filtro",
            description = "Devuelve la fecha de la última ejecución, si hay un run en curso y los "
                    + "contadores por estado de las parejas filtro-correo. Requiere rol READER o "
                    + "ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Resumen de ejecución del filtro",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterSummaryResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{id}/summary", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailFilterSummaryResponse summary(
            @PathVariable Long id, Authentication authentication) {
        try {
            return mapper.toSummaryResponse(
                    mailFilterExecutionUseCase.summary(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    private static RuntimeException translate(RuntimeException ex) {
        if (ex instanceof AuthenticationRequiredException) {
            return new InsufficientAuthenticationException("Authentication required");
        }
        if (ex instanceof ModuleInaccessibleException
                || ex instanceof ScopeViolationException
                || ex instanceof MailFilterNotFoundException
                || ex instanceof MailAccountNotFoundException
                || ex instanceof MailFilterExecutionNotFoundException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (ex instanceof WriteOperationForbiddenException) {
            return new AccessDeniedException("Access denied");
        }
        if (ex instanceof MailFilterRunInProgressException) {
            return new ApiException(ErrorCode.FILTER_RUN_IN_PROGRESS);
        }
        return ex;
    }
}
