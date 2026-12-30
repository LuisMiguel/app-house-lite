package com.apphouse.mailbox.api;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.mailbox.api.dto.AuthorizationUrlResponse;
import com.apphouse.mailbox.api.dto.CreateMailAccountRequest;
import com.apphouse.mailbox.api.dto.MailAccountPageResponse;
import com.apphouse.mailbox.api.dto.MailAccountResponse;
import com.apphouse.mailbox.api.dto.UpdateMailAccountRequest;
import com.apphouse.mailbox.api.mapper.MailAccountResponseMapper;
import com.apphouse.mailbox.domain.model.AuthorizeResult;
import com.apphouse.mailbox.domain.model.CreateMailAccountCommand;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountEmailDuplicatedException;
import com.apphouse.mailbox.domain.model.MailAccountHasDataException;
import com.apphouse.mailbox.domain.model.MailAccountInvalidStateException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountQuery;
import com.apphouse.mailbox.domain.model.UpdateMailAccountCommand;
import com.apphouse.mailbox.domain.port.in.MailAccountOAuthUseCase;
import com.apphouse.mailbox.domain.port.in.MailAccountUseCase;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import com.apphouse.shared.api.error.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST de cuentas de correo. Sin lógica de negocio: delega en los casos de
 * uso y traduce sus rechazos a excepciones uniformes.
 */
@RestController
@RequestMapping("/api/v1/mailbox/accounts")
@Validated
public class MailAccountController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final MailAccountUseCase mailAccountUseCase;
    private final MailAccountOAuthUseCase mailAccountOAuthUseCase;
    private final MailAccountResponseMapper responseMapper;

    public MailAccountController(
            MailAccountUseCase mailAccountUseCase,
            MailAccountOAuthUseCase mailAccountOAuthUseCase,
            MailAccountResponseMapper responseMapper) {
        this.mailAccountUseCase = mailAccountUseCase;
        this.mailAccountOAuthUseCase = mailAccountOAuthUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Crear una cuenta de correo",
            description = "Crea una cuenta de Gmail en estado PENDING_AUTH para un grupo del "
                    + "subárbol visible del actor con nombre, email obligatorio (normalizado a "
                    + "minúsculas y único sin distinguir mayúsculas), descripción opcional y grupo. "
                    + "Requiere rol ADMIN sobre el módulo 'mailbox'.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "201",
            description = "Cuenta creada",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailAccountResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Validación de entrada fallida",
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
            description = "Grupo inexistente o fuera del subárbol visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Ya existe una cuenta con ese email (MAIL_ACCOUNT_EMAIL_DUPLICATED)",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public MailAccountResponse create(
            @Valid @RequestBody CreateMailAccountRequest request, Authentication authentication) {
        try {
            MailAccount created = mailAccountUseCase.createAccount(
                    authentication.getName(),
                    new CreateMailAccountCommand(
                            request.name(),
                            request.email(),
                            request.description(),
                            request.groupId()));
            return responseMapper.toResponse(created);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Listar cuentas de correo visibles",
            description = "Devuelve las cuentas de los grupos visibles del actor paginadas por id "
                    + "ascendente (page >= 0, 1 <= size <= 100; por defecto page=0 y size=20). "
                    + "Requiere rol READER o ADMIN sobre el módulo 'mailbox'.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página de cuentas visibles",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailAccountPageResponse.class)))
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
            description = "Sin rol, con NO_ACCESS o sin grupo visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public MailAccountPageResponse list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        try {
            return responseMapper.toPageResponse(mailAccountUseCase.listAccounts(
                    authentication.getName(), new MailAccountQuery(page, size)));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Consultar una cuenta de correo",
            description = "Devuelve la cuenta si pertenece al subárbol visible del actor; si no "
                    + "existe o queda fuera responde 404. Nunca expone el token. Requiere rol "
                    + "READER o ADMIN sobre el módulo 'mailbox'.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Cuenta encontrada",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailAccountResponse.class)))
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
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailAccountResponse get(@PathVariable Long id, Authentication authentication) {
        try {
            return responseMapper.toResponse(
                    mailAccountUseCase.getAccount(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Modificar una cuenta de correo",
            description = "Modifica el nombre, la descripción y, opcionalmente, el estado enviando "
                    + "la versión leída previamente. El email es inmutable: si se envía se ignora. "
                    + "Una descripción nula o vacía borra la descripción. Permite pasar a DISABLED "
                    + "desde cualquier estado y, desde DISABLED, solo a CONNECTED con token o "
                    + "PENDING_AUTH sin token. Requiere rol ADMIN sobre el módulo 'mailbox'.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Cuenta actualizada con nueva versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailAccountResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Validación de entrada fallida",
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
            description = "Cuenta inexistente o fuera del subárbol visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Transición de estado no permitida o conflicto de versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping(
            value = "/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public MailAccountResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMailAccountRequest request,
            Authentication authentication) {
        try {
            MailAccount updated = mailAccountUseCase.updateAccount(
                    authentication.getName(),
                    id,
                    new UpdateMailAccountCommand(
                            request.name(),
                            request.description(),
                            request.status(),
                            request.version()));
            return responseMapper.toResponse(updated);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Eliminar una cuenta de correo",
            description = "Elimina una cuenta vacía del subárbol visible y revoca su token en "
                    + "Google en modo best-effort. Si tiene correos sincronizados o filtros "
                    + "responde 409 MAIL_ACCOUNT_HAS_DATA. Requiere rol ADMIN sobre el módulo "
                    + "'mailbox'.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(responseCode = "204", description = "Cuenta eliminada")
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
            description = "La cuenta tiene datos sincronizados o filtros",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        try {
            mailAccountUseCase.deleteAccount(authentication.getName(), id);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Iniciar la autorización OAuth2 de Google",
            description = "Genera un state de un solo uso en la sesión y devuelve la URL de "
                    + "consentimiento de Google con scope gmail.readonly, access_type=offline, "
                    + "prompt=select_account consent y login_hint con el email registrado de la "
                    + "cuenta. Una cuenta DISABLED responde 409 "
                    + "MAIL_ACCOUNT_INVALID_STATE_TRANSITION. Requiere rol ADMIN sobre el módulo "
                    + "'mailbox'.",
            tags = "mailbox",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "URL de autorización de Google",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = AuthorizationUrlResponse.class)))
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
            description = "La cuenta está DISABLED",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(
            value = "/{id}/authorize",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public AuthorizationUrlResponse authorize(
            @PathVariable Long id, Authentication authentication) {
        try {
            AuthorizeResult result =
                    mailAccountOAuthUseCase.authorize(authentication.getName(), id);
            return new AuthorizationUrlResponse(result.authorizationUrl());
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
                || ex instanceof MailAccountNotFoundException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (ex instanceof WriteOperationForbiddenException) {
            return new AccessDeniedException("Access denied");
        }
        if (ex instanceof MailAccountInvalidStateException) {
            return new ApiException(ErrorCode.MAIL_ACCOUNT_INVALID_STATE_TRANSITION);
        }
        if (ex instanceof MailAccountEmailDuplicatedException) {
            return new ApiException(ErrorCode.MAIL_ACCOUNT_EMAIL_DUPLICATED);
        }
        if (ex instanceof MailAccountHasDataException) {
            return new ApiException(ErrorCode.MAIL_ACCOUNT_HAS_DATA);
        }
        return ex;
    }
}
