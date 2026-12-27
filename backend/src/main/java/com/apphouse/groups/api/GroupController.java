package com.apphouse.groups.api;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.groups.api.dto.CreateGroupRequest;
import com.apphouse.groups.api.dto.GroupResponse;
import com.apphouse.groups.api.dto.GroupTreeNodeResponse;
import com.apphouse.groups.api.dto.GroupUserPageResponse;
import com.apphouse.groups.api.dto.MoveGroupRequest;
import com.apphouse.groups.api.dto.UpdateGroupRequest;
import com.apphouse.groups.api.mapper.GroupResponseMapper;
import com.apphouse.groups.domain.model.CreateGroupCommand;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupHasChildrenException;
import com.apphouse.groups.domain.model.GroupHasUsersException;
import com.apphouse.groups.domain.model.GroupMoveOutOfScopeException;
import com.apphouse.groups.domain.model.GroupNameDuplicatedException;
import com.apphouse.groups.domain.model.GroupNotFoundException;
import com.apphouse.groups.domain.model.GroupRootProtectedException;
import com.apphouse.groups.domain.model.InvalidGroupHierarchyException;
import com.apphouse.groups.domain.model.MoveGroupCommand;
import com.apphouse.groups.domain.model.UpdateGroupCommand;
import com.apphouse.groups.domain.port.in.GroupManagementUseCase;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import com.apphouse.shared.api.error.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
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
 * Adaptador de entrada REST de gestión de grupos. Sin lógica de negocio: delega en el caso de uso
 * y traduce sus rechazos a excepciones uniformes.
 */
@RestController
@RequestMapping("/api/v1/groups")
@Validated
public class GroupController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final GroupManagementUseCase groupManagementUseCase;
    private final GroupResponseMapper responseMapper;

    public GroupController(
            GroupManagementUseCase groupManagementUseCase,
            GroupResponseMapper responseMapper) {
        this.groupManagementUseCase = groupManagementUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Crear un grupo",
            description = "Crea un grupo bajo un padre existente del subárbol visible del actor. "
                    + "El nombre es obligatorio, único entre hermanos y de máximo 120 caracteres. "
                    + "Requiere rol ADMIN sobre el módulo 'groups'.",
            tags = "groups",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "201",
            description = "Grupo creado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = GroupResponse.class)))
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
            description = "Grupo padre inexistente o fuera del subárbol visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Nombre duplicado entre hermanos",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse create(
            @Valid @RequestBody CreateGroupRequest request, Authentication authentication) {
        try {
            Group created = groupManagementUseCase.createGroup(
                    authentication.getName(),
                    new CreateGroupCommand(
                            request.name(), request.description(), request.parentId()));
            return responseMapper.toResponse(created);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Listar grupos visibles",
            description = "Devuelve el subárbol visible del actor en lista plana ordenada por id. "
                    + "Requiere rol READER o ADMIN sobre el módulo 'groups'.",
            tags = "groups",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Grupos visibles en lista plana",
            content = @Content(
                    mediaType = JSON,
                    array = @ArraySchema(schema = @Schema(implementation = GroupResponse.class))))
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
    public List<GroupResponse> list(Authentication authentication) {
        try {
            return responseMapper.toResponses(
                    groupManagementUseCase.listGroups(authentication.getName()));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Consultar el árbol visible de grupos",
            description = "Devuelve el subárbol visible del actor como árbol anidado con children. "
                    + "Requiere rol READER o ADMIN sobre el módulo 'groups' o, si no lo tiene, "
                    + "sobre el módulo 'users'; en ambos casos con la misma política de subárbol "
                    + "y solo para lectura (la escritura de grupos sigue exigiendo ADMIN en "
                    + "'groups').",
            tags = "groups",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Árbol visible de grupos",
            content = @Content(
                    mediaType = JSON,
                    array = @ArraySchema(
                            schema = @Schema(implementation = GroupTreeNodeResponse.class))))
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
    @GetMapping(value = "/tree", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<GroupTreeNodeResponse> tree(Authentication authentication) {
        try {
            return responseMapper.toTree(
                    groupManagementUseCase.getVisibleSubtree(authentication.getName()));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Consultar un grupo",
            description = "Devuelve el grupo indicado si pertenece al subárbol visible del actor; "
                    + "si no existe o queda fuera, responde 404. Requiere rol READER o ADMIN sobre "
                    + "el módulo 'groups'.",
            tags = "groups",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Grupo encontrado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = GroupResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Grupo inexistente, fuera del subárbol visible o sin rol visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public GroupResponse get(
            @PathVariable Long id, Authentication authentication) {
        try {
            return responseMapper.toResponse(
                    groupManagementUseCase.getGroup(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Modificar un grupo",
            description = "Modifica nombre y descripción enviando la versión leída previamente. "
                    + "El nombre debe ser único entre hermanos excluyendo al propio grupo; la "
                    + "versión obsoleta responde 409 OPTIMISTIC_LOCK_CONFLICT. Requiere rol ADMIN "
                    + "sobre el módulo 'groups'.",
            tags = "groups",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Grupo actualizado con nueva versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = GroupResponse.class)))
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
            description = "Nombre duplicado entre hermanos o conflicto de versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping(
            value = "/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public GroupResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateGroupRequest request,
            Authentication authentication) {
        try {
            Group updated = groupManagementUseCase.updateGroup(
                    authentication.getName(),
                    id,
                    new UpdateGroupCommand(
                            request.name(), request.description(), request.version()));
            return responseMapper.toResponse(updated);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Eliminar un grupo",
            description = "Elimina un grupo vacío del subárbol visible. Se rechaza el grupo raíz, "
                    + "los grupos con hijos y los grupos con usuarios asignados. Requiere rol ADMIN "
                    + "sobre el módulo 'groups'.",
            tags = "groups",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(responseCode = "204", description = "Grupo eliminado")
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
            description = "Grupo raíz protegido, con hijos o con usuarios",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        try {
            groupManagementUseCase.deleteGroup(authentication.getName(), id);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Mover un grupo a otro padre",
            description = "Cambia el padre de un grupo dentro del subárbol visible. Exige la "
                    + "versión leída previamente. Rechaza el grupo raíz, los ciclos, los destinos "
                    + "fuera del subárbol (409 GROUP_MOVE_OUT_OF_SCOPE) y los nombres duplicados en "
                    + "el destino. Requiere rol ADMIN sobre el módulo 'groups'.",
            tags = "groups",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Grupo movido con nueva versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = GroupResponse.class)))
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
            description = "Grupo o destino inexistente o fuera del subárbol visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Raíz protegida, ciclo, destino fuera de alcance, duplicado o conflicto de versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping(
            value = "/{id}/parent",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public GroupResponse move(
            @PathVariable Long id,
            @Valid @RequestBody MoveGroupRequest request,
            Authentication authentication) {
        try {
            Group moved = groupManagementUseCase.moveGroup(
                    authentication.getName(),
                    id,
                    new MoveGroupCommand(request.parentId(), request.version()));
            return responseMapper.toResponse(moved);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Listar usuarios de un grupo",
            description = "Devuelve los usuarios del grupo exacto paginados por id ascendente "
                    + "(page >= 0, 1 <= size <= 100; por defecto page=0 y size=20). Requiere rol "
                    + "READER o ADMIN sobre el módulo 'groups'.",
            tags = "groups",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página de usuarios del grupo",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = GroupUserPageResponse.class)))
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
            description = "Grupo inexistente, fuera del subárbol visible o sin rol visible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{id}/users", produces = MediaType.APPLICATION_JSON_VALUE)
    public GroupUserPageResponse users(
            @PathVariable Long id,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        try {
            return responseMapper.toUserPage(
                    groupManagementUseCase.listGroupUsers(
                            authentication.getName(), id, page, size));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    private static RuntimeException translate(RuntimeException ex) {
        if (ex instanceof AuthenticationRequiredException) {
            return new InsufficientAuthenticationException("Authentication required");
        }
        if (ex instanceof ModuleInaccessibleException || ex instanceof ScopeViolationException
                || ex instanceof GroupNotFoundException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (ex instanceof WriteOperationForbiddenException) {
            return new AccessDeniedException("Access denied");
        }
        if (ex instanceof GroupNameDuplicatedException) {
            return new ApiException(ErrorCode.GROUP_NAME_DUPLICATED);
        }
        if (ex instanceof InvalidGroupHierarchyException) {
            return new ApiException(ErrorCode.GROUP_CYCLE);
        }
        if (ex instanceof GroupMoveOutOfScopeException) {
            return new ApiException(ErrorCode.GROUP_MOVE_OUT_OF_SCOPE);
        }
        if (ex instanceof GroupHasChildrenException) {
            return new ApiException(ErrorCode.GROUP_HAS_CHILDREN);
        }
        if (ex instanceof GroupHasUsersException) {
            return new ApiException(ErrorCode.GROUP_HAS_USERS);
        }
        if (ex instanceof GroupRootProtectedException) {
            return new ApiException(ErrorCode.GROUP_ROOT_PROTECTED);
        }
        return ex;
    }
}
