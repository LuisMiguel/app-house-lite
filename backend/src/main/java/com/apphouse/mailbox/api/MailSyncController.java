package com.apphouse.mailbox.api;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.mailbox.api.dto.MailMessagePageResponse;
import com.apphouse.mailbox.api.dto.MailSyncStateResponse;
import com.apphouse.mailbox.api.mapper.MailMessageResponseMapper;
import com.apphouse.mailbox.domain.model.MailAccountInvalidStateException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailMessageFilter;
import com.apphouse.mailbox.domain.model.MailMessageNotFoundException;
import com.apphouse.mailbox.domain.model.MailSyncInProgressException;
import com.apphouse.mailbox.domain.port.in.MailMessageUseCase;
import com.apphouse.mailbox.domain.port.in.MailSyncUseCase;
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
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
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
 * Adaptador de entrada REST de sincronización y listado de correos de una cuenta. Sin lógica de
 * negocio: delega en los casos de uso y traduce sus rechazos a excepciones uniformes.
 */
@RestController
@RequestMapping("/api/v1/mailbox")
@Validated
public class MailSyncController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final MailSyncUseCase mailSyncUseCase;
    private final MailMessageUseCase mailMessageUseCase;
    private final MailMessageResponseMapper responseMapper;

    public MailSyncController(
            MailSyncUseCase mailSyncUseCase,
            MailMessageUseCase mailMessageUseCase,
            MailMessageResponseMapper responseMapper) {
        this.mailSyncUseCase = mailSyncUseCase;
        this.mailMessageUseCase = mailMessageUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Lanzar una sincronización manual de la cuenta",
            description = "Encola una sincronización asíncrona de metadatos y lista de adjuntos "
                    + "de la cuenta CONNECTED y responde 202 sin esperar el resultado. Si ya hay "
                    + "una en curso responde 409 SYNC_IN_PROGRESS; si la cuenta no está CONNECTED "
                    + "responde 409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION. Requiere rol ADMIN "
                    + "sobre el módulo 'mailbox'.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(responseCode = "202", description = "Sincronización encolada")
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
            description = "Cuenta inexistente o fuera del subárbol visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Sincronización en curso o cuenta no CONNECTED",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping("/accounts/{id}/sync")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void triggerSync(@PathVariable Long id, Authentication authentication) {
        try {
            mailSyncUseCase.triggerManualSync(authentication.getName(), id);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Consultar el estado de sincronización de la cuenta",
            description = "Devuelve la última sincronización (marca de agua, fecha, resultado y "
                    + "correos nuevos) y si hay una sincronización en curso. Requiere rol READER "
                    + "o ADMIN sobre el módulo 'mailbox'.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Estado de sincronización",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailSyncStateResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Cuenta inexistente, fuera del subárbol visible o sin rol",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/accounts/{id}/sync-state", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailSyncStateResponse getSyncState(
            @PathVariable Long id, Authentication authentication) {
        try {
            return responseMapper.toStateResponse(
                    mailSyncUseCase.getSyncState(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Listar correos sincronizados de una cuenta",
            description = "Devuelve los correos sincronizados paginados y ordenados por fecha e id "
                    + "descendentes, con filtros opcionales por remitente y asunto (contienen, sin "
                    + "distinguir mayúsculas) y rango inclusivo de fechas ISO-8601. Requiere rol "
                    + "READER o ADMIN sobre el módulo 'mailbox'.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página de correos sincronizados",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailMessagePageResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Validación de parámetros fallida o rango de fechas inválido",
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
            description = "Cuenta inexistente, fuera del subárbol visible o sin rol",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/accounts/{id}/messages", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailMessagePageResponse listMessages(
            @PathVariable Long id,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @Parameter(description = "Filtra por remitente; contiene, sin distinguir mayúsculas")
            @RequestParam(name = "sender", required = false) @Size(max = 500) String sender,
            @Parameter(description = "Filtra por asunto; contiene, sin distinguir mayúsculas")
            @RequestParam(name = "subject", required = false) @Size(max = 1000) String subject,
            @Parameter(description = "Fecha/hora mínima inclusiva de recepción en ISO-8601")
            @RequestParam(name = "from", required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @Parameter(description = "Fecha/hora máxima inclusiva de recepción en ISO-8601")
            @RequestParam(name = "to", required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            Authentication authentication) {
        try {
            return responseMapper.toPageResponse(mailMessageUseCase.listMessages(
                    authentication.getName(),
                    id,
                    new MailMessageFilter(sender, subject, from, to),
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
        if (ex instanceof ModuleInaccessibleException
                || ex instanceof ScopeViolationException
                || ex instanceof MailAccountNotFoundException
                || ex instanceof MailMessageNotFoundException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (ex instanceof WriteOperationForbiddenException) {
            return new AccessDeniedException("Access denied");
        }
        if (ex instanceof MailAccountInvalidStateException) {
            return new ApiException(ErrorCode.MAIL_ACCOUNT_INVALID_STATE_TRANSITION);
        }
        if (ex instanceof MailSyncInProgressException) {
            return new ApiException(ErrorCode.SYNC_IN_PROGRESS);
        }
        if (ex instanceof IllegalArgumentException) {
            return new ApiException(ErrorCode.VALIDATION_ERROR);
        }
        return ex;
    }
}
