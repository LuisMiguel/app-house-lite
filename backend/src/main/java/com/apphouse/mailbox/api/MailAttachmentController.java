package com.apphouse.mailbox.api;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.mailbox.api.mapper.MailAttachmentResponseMapper;
import com.apphouse.mailbox.domain.model.MailAccountNotAvailableException;
import com.apphouse.mailbox.domain.model.MailAttachmentContent;
import com.apphouse.mailbox.domain.model.MailAttachmentDownloadException;
import com.apphouse.mailbox.domain.model.MailAttachmentDownloadTimeoutException;
import com.apphouse.mailbox.domain.model.MailAttachmentNotFoundException;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import com.apphouse.shared.api.error.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST de descarga bajo demanda de adjuntos de correo. Controlador fino: delega
 * en el caso de uso, construye la respuesta binaria con cabeceras seguras y traduce las
 * excepciones de dominio a errores uniformes sin exponer detalles internos.
 */
@RestController
@RequestMapping("/api/v1/mailbox/attachments")
public class MailAttachmentController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final MailAttachmentDownloadUseCase downloadUseCase;
    private final MailAttachmentResponseMapper responseMapper;

    public MailAttachmentController(
            MailAttachmentDownloadUseCase downloadUseCase,
            MailAttachmentResponseMapper responseMapper) {
        this.downloadUseCase = downloadUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Descargar un adjunto de correo",
            description = "Devuelve el contenido binario de un adjunto, sirviéndolo del "
                    + "almacenamiento local si ya está descargado o recuperándolo de Gmail si la "
                    + "cuenta está CONNECTED. Responde 404 si el adjunto no existe o la cuenta "
                    + "propietaria está fuera del alcance visible, 409 si hay que recuperarlo y la "
                    + "cuenta no está CONNECTED y 504 si se supera el tiempo máximo de descarga. "
                    + "Requiere rol READER o ADMIN sobre el módulo 'mailbox' y CSRF por ser POST.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Contenido binario del adjunto con Content-Type guardado, "
                    + "Content-Disposition seguro y X-Content-Type-Options: nosniff",
            content = @Content(
                    mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE,
                    schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Token CSRF inválido",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Adjunto, correo o cuenta inexistente, cuenta fuera del subárbol visible "
                    + "o sin rol",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "La cuenta no está CONNECTED y hay que recuperar el adjunto de Gmail",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "504",
            description = "La descarga del adjunto superó el tiempo máximo configurable",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping("/{id}/download")
    public ResponseEntity<byte[]> downloadAttachment(
            @PathVariable Long id, Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new InsufficientAuthenticationException("Authentication required");
        }
        try {
            MailAttachmentContent content =
                    downloadUseCase.downloadForUser(authentication.getName(), id);
            return responseMapper.toDownloadResponse(content);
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
                || ex instanceof MailAttachmentNotFoundException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (ex instanceof MailAccountNotAvailableException) {
            return new ApiException(ErrorCode.MAIL_ACCOUNT_NOT_AVAILABLE);
        }
        if (ex instanceof MailAttachmentDownloadTimeoutException) {
            return new ApiException(ErrorCode.ATTACHMENT_DOWNLOAD_TIMEOUT);
        }
        if (ex instanceof MailAttachmentDownloadException) {
            return new ApiException(ErrorCode.INTERNAL_ERROR);
        }
        return ex;
    }
}
