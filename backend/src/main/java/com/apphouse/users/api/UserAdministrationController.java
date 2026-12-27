package com.apphouse.users.api;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import com.apphouse.shared.api.error.ErrorResponse;
import com.apphouse.users.api.dto.ApproveUserRequest;
import com.apphouse.users.api.dto.PendingCountResponse;
import com.apphouse.users.api.dto.UpdateUserGroupRequest;
import com.apphouse.users.api.dto.UpdateUserModuleRoleRequest;
import com.apphouse.users.api.dto.UpdateUserRequest;
import com.apphouse.users.api.dto.UserDetailResponse;
import com.apphouse.users.api.dto.UserPageResponse;
import com.apphouse.users.api.mapper.UserAdministrationResponseMapper;
import com.apphouse.users.domain.model.InvalidStateTransitionException;
import com.apphouse.users.domain.model.LastAdminProtectedException;
import com.apphouse.users.domain.model.RoleExceedsOwnException;
import com.apphouse.users.domain.model.SelfDisableForbiddenException;
import com.apphouse.users.domain.model.SelfRoleReductionForbiddenException;
import com.apphouse.users.domain.model.UpdateUserCommand;
import com.apphouse.users.domain.model.UserNotFoundException;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.in.UserAdministrationUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST de administración de usuarios. Sin lógica de negocio: delega en el
 * caso de uso y traduce sus rechazos a excepciones uniformes.
 */
@RestController
@RequestMapping("/api/v1/users")
@Validated
public class UserAdministrationController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final UserAdministrationUseCase userAdministrationUseCase;
    private final UserAdministrationResponseMapper responseMapper;

    public UserAdministrationController(
            UserAdministrationUseCase userAdministrationUseCase,
            UserAdministrationResponseMapper responseMapper) {
        this.userAdministrationUseCase = userAdministrationUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Listar usuarios visibles",
            description = "Devuelve una página de usuarios visibles por el subárbol del actor, "
                    + "ordenada con los usuarios PENDING primero y por id ascendente en el resto, "
                    + "con filtros opcionales por estado y grupo. Incluye lastAccessAt (null si "
                    + "nunca ha accedido). Requiere rol READER o ADMIN sobre el módulo 'users'.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página de usuarios visibles",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = UserPageResponse.class)))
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
            description = "Sin rol, sin grupo o grupo fuera del subárbol visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public UserPageResponse list(
            @RequestParam(name = "status", required = false)
                    @Pattern(regexp = "PENDING|APPROVED|REJECTED|DISABLED") String status,
            @RequestParam(name = "groupId", required = false) Long groupId,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        try {
            UserStatus parsedStatus = status == null ? null : UserStatus.valueOf(status);
            return responseMapper.toPageResponse(userAdministrationUseCase.listUsers(
                    authentication.getName(), parsedStatus, groupId, page, size));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Contar usuarios pendientes visibles",
            description = "Devuelve el número de usuarios PENDING visibles para el actor. "
                    + "Requiere rol READER o ADMIN sobre el módulo 'users'.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Contador de pendientes",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = PendingCountResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Sin rol, sin grupo o sin alcance sobre la raíz",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/pending-count", produces = MediaType.APPLICATION_JSON_VALUE)
    public PendingCountResponse pendingCount(Authentication authentication) {
        try {
            return responseMapper.toPendingCountResponse(
                    userAdministrationUseCase.pendingCount(authentication.getName()));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Consultar un usuario",
            description = "Devuelve los datos del usuario, su versión, lastAccessAt (null si "
                    + "nunca ha accedido) y los módulos activos con su rol efectivo (NO_ACCESS si "
                    + "no hay fila o el usuario está PENDING/REJECTED). Requiere rol READER o "
                    + "ADMIN sobre el módulo 'users'.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Detalle del usuario",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = UserDetailResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Usuario inexistente, fuera del alcance visible o sin rol",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public UserDetailResponse get(@PathVariable Long id, Authentication authentication) {
        try {
            return responseMapper.toDetailResponse(
                    userAdministrationUseCase.getUser(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Modificar nombre y apellidos de un usuario",
            description = "Modifica firstName y/o lastName enviando la versión leída previamente. "
                    + "Requiere rol ADMIN sobre el módulo 'users'.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Usuario modificado con nueva versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = UserDetailResponse.class)))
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
            description = "Usuario inexistente o fuera del alcance visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Conflicto de versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PatchMapping(
            value = "/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public UserDetailResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request,
            Authentication authentication) {
        try {
            return responseMapper.toDetailResponse(userAdministrationUseCase.updateUser(
                    authentication.getName(),
                    id,
                    new UpdateUserCommand(
                            request.firstName(), request.lastName(), request.version())));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Cambiar el grupo de un usuario",
            description = "Asigna un grupo visible al usuario en estado APPROVED o DISABLED con la "
                    + "versión leída previamente. Requiere rol ADMIN sobre el módulo 'users'.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Usuario con el nuevo grupo y versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = UserDetailResponse.class)))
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
            description = "Usuario o grupo inexistente o fuera del alcance visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Transición no permitida o conflicto de versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping(
            value = "/{id}/group",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public UserDetailResponse changeGroup(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserGroupRequest request,
            Authentication authentication) {
        try {
            return responseMapper.toDetailResponse(userAdministrationUseCase.changeGroup(
                    authentication.getName(), id, request.groupId(), request.version()));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Cambiar el rol de un usuario en un módulo",
            description = "Actualiza el rol del usuario sobre un módulo activo. Requiere rol ADMIN "
                    + "sobre el módulo 'users'; no se puede superar el rol propio ni reducir el "
                    + "propio rol en 'users' ni dejar el módulo sin administradores.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Usuario con el rol actualizado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = UserDetailResponse.class)))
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
            description = "Acceso denegado, token CSRF inválido o rol superior al propio",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Usuario o módulo inexistente o fuera del alcance visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Transición, protección propia o del último administrador",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping(
            value = "/{id}/modules/{moduleCode}/role",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public UserDetailResponse changeModuleRole(
            @PathVariable Long id,
            @PathVariable String moduleCode,
            @Valid @RequestBody UpdateUserModuleRoleRequest request,
            Authentication authentication) {
        try {
            return responseMapper.toDetailResponse(userAdministrationUseCase.changeModuleRole(
                    authentication.getName(), id, moduleCode, request.role()));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Aprobar un usuario pendiente",
            description = "Pasa un usuario PENDING a APPROVED con grupo visible y roles opcionales "
                    + "por módulo (los no indicados quedan en NO_ACCESS). Requiere rol ADMIN sobre "
                    + "el módulo 'users' y alcance sobre el grupo raíz.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Usuario aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = UserDetailResponse.class)))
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
            description = "Acceso denegado, token CSRF inválido o rol superior al propio",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Usuario, grupo o módulo inexistente o fuera del alcance visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Transición de estado no permitida",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(
            value = "/{id}/approve",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public UserDetailResponse approve(
            @PathVariable Long id,
            @Valid @RequestBody ApproveUserRequest request,
            Authentication authentication) {
        try {
            return responseMapper.toDetailResponse(userAdministrationUseCase.approveUser(
                    authentication.getName(), id, request.groupId(), request.modules()));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Rechazar un usuario pendiente",
            description = "Pasa un usuario PENDING a REJECTED, limpia grupo y roles. Requiere rol "
                    + "ADMIN sobre el módulo 'users'.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Usuario rechazado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = UserDetailResponse.class)))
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
            description = "Usuario inexistente o fuera del alcance visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Transición de estado no permitida",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(value = "/{id}/reject", produces = MediaType.APPLICATION_JSON_VALUE)
    public UserDetailResponse reject(@PathVariable Long id, Authentication authentication) {
        try {
            return responseMapper.toDetailResponse(
                    userAdministrationUseCase.rejectUser(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Reabrir un usuario rechazado",
            description = "Pasa un usuario REJECTED a PENDING sin grupo ni roles y avisa a los "
                    + "administradores del grupo raíz. Requiere rol ADMIN sobre el módulo 'users'.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Usuario reabierto",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = UserDetailResponse.class)))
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
            description = "Usuario inexistente o fuera del alcance visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Transición de estado no permitida",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(value = "/{id}/reopen", produces = MediaType.APPLICATION_JSON_VALUE)
    public UserDetailResponse reopen(@PathVariable Long id, Authentication authentication) {
        try {
            return responseMapper.toDetailResponse(
                    userAdministrationUseCase.reopenUser(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Deshabilitar un usuario aprobado",
            description = "Pasa un usuario APPROVED a DISABLED conservando grupo, roles y fecha de "
                    + "aprobación. Un administrador no puede deshabilitarse ni dejar el módulo "
                    + "'users' sin administradores aprobados.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Usuario deshabilitado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = UserDetailResponse.class)))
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
            description = "Usuario inexistente o fuera del alcance visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Transición no permitida, auto-deshabilitación o último administrador",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(value = "/{id}/disable", produces = MediaType.APPLICATION_JSON_VALUE)
    public UserDetailResponse disable(@PathVariable Long id, Authentication authentication) {
        try {
            return responseMapper.toDetailResponse(
                    userAdministrationUseCase.disableUser(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Rehabilitar un usuario deshabilitado",
            description = "Pasa un usuario DISABLED a APPROVED conservando grupo, roles y fecha de "
                    + "aprobación. Requiere rol ADMIN sobre el módulo 'users'.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Usuario rehabilitado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = UserDetailResponse.class)))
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
            description = "Usuario inexistente o fuera del alcance visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Transición de estado no permitida",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(value = "/{id}/enable", produces = MediaType.APPLICATION_JSON_VALUE)
    public UserDetailResponse enable(@PathVariable Long id, Authentication authentication) {
        try {
            return responseMapper.toDetailResponse(
                    userAdministrationUseCase.enableUser(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    private static RuntimeException translate(RuntimeException ex) {
        if (ex instanceof AuthenticationRequiredException) {
            return new InsufficientAuthenticationException("Authentication required");
        }
        if (ex instanceof ModuleInaccessibleException || ex instanceof ScopeViolationException
                || ex instanceof UserNotFoundException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (ex instanceof WriteOperationForbiddenException) {
            return new AccessDeniedException("Access denied");
        }
        if (ex instanceof InvalidStateTransitionException) {
            return new ApiException(ErrorCode.INVALID_STATE_TRANSITION);
        }
        if (ex instanceof RoleExceedsOwnException) {
            return new ApiException(ErrorCode.ROLE_EXCEEDS_OWN);
        }
        if (ex instanceof SelfDisableForbiddenException) {
            return new ApiException(ErrorCode.SELF_DISABLE_FORBIDDEN);
        }
        if (ex instanceof SelfRoleReductionForbiddenException) {
            return new ApiException(ErrorCode.SELF_ROLE_REDUCTION_FORBIDDEN);
        }
        if (ex instanceof LastAdminProtectedException) {
            return new ApiException(ErrorCode.LAST_ADMIN_PROTECTED);
        }
        return ex;
    }
}
