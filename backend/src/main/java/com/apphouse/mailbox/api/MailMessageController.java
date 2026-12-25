package com.apphouse.mailbox.api;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.mailbox.api.dto.MailMessageDetailResponse;
import com.apphouse.mailbox.api.mapper.MailMessageResponseMapper;
import com.apphouse.mailbox.domain.model.MailMessageNotFoundException;
import com.apphouse.mailbox.domain.port.in.MailMessageUseCase;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import com.apphouse.shared.api.error.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST del detalle de un correo sincronizado y sus adjuntos.
 */
@RestController
@RequestMapping("/api/v1/mailbox/messages")
public class MailMessageController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final MailMessageUseCase mailMessageUseCase;
    private final MailMessageResponseMapper responseMapper;

    public MailMessageController(
            MailMessageUseCase mailMessageUseCase,
            MailMessageResponseMapper responseMapper) {
        this.mailMessageUseCase = mailMessageUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Consultar el detalle de un correo sincronizado",
            description = "Devuelve los metadatos del correo y sus adjuntos con estado y sin "
                    + "identificadores internos de Gmail ni rutas locales. Responde 404 si no "
                    + "existe o la cuenta propietaria está fuera del alcance visible. Requiere "
                    + "rol READER o ADMIN sobre el módulo 'mailbox'.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Detalle del correo con adjuntos",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailMessageDetailResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Correo inexistente, cuenta fuera del subárbol visible o sin rol",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailMessageDetailResponse getMessage(
            @PathVariable Long id, Authentication authentication) {
        try {
            return responseMapper.toDetailResponse(
                    mailMessageUseCase.getMessage(authentication.getName(), id));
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
                || ex instanceof MailMessageNotFoundException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return ex;
    }
}
