package com.apphouse.modules.api;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.modules.api.dto.ModuleResponse;
import com.apphouse.modules.api.dto.UpdateModuleRequest;
import com.apphouse.modules.api.mapper.ModuleResponseMapper;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.model.ModuleNotFoundException;
import com.apphouse.modules.domain.model.ModuleUpdateCommand;
import com.apphouse.modules.domain.model.SystemModuleProtectedException;
import com.apphouse.modules.domain.port.in.ModuleCatalogUseCase;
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
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST del catálogo de módulos. Sin lógica de negocio: delega en el caso de
 * uso y traduce sus rechazos a excepciones uniformes.
 */
@RestController
@RequestMapping("/api/v1/modules")
public class ModuleController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";

    private final ModuleCatalogUseCase moduleCatalogUseCase;
    private final ModuleResponseMapper responseMapper;

    public ModuleController(
            ModuleCatalogUseCase moduleCatalogUseCase, ModuleResponseMapper responseMapper) {
        this.moduleCatalogUseCase = moduleCatalogUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Listar módulos del catálogo",
            description = "Devuelve todos los módulos, incluidos los inactivos, ordenados por "
                    + "código. Requiere rol READER o ADMIN sobre el módulo 'modules'.",
            tags = "modules",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Catálogo de módulos",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    array = @ArraySchema(schema = @Schema(implementation = ModuleResponse.class))))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Sin rol o con NO_ACCESS en el módulo 'modules' o módulo inactivo",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public List<ModuleResponse> list(Authentication authentication) {
        try {
            return responseMapper.toResponses(
                    moduleCatalogUseCase.listModules(authentication.getName()));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Consultar un módulo del catálogo",
            description = "Devuelve el módulo indicado por su código inmutable. Requiere rol "
                    + "READER o ADMIN sobre el módulo 'modules'.",
            tags = "modules",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Módulo encontrado",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ModuleResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Módulo inexistente, inactivo, sin rol o con NO_ACCESS",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{code}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ModuleResponse get(@PathVariable String code, Authentication authentication) {
        try {
            return responseMapper.toResponse(
                    moduleCatalogUseCase.getModule(authentication.getName(), code));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Modificar un módulo del catálogo",
            description = "Modifica nombre, descripción y estado activo enviando la versión leída "
                    + "previamente; el código es inmutable. Requiere rol ADMIN sobre el módulo "
                    + "'modules'. Los módulos del sistema no se pueden desactivar.",
            tags = "modules",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Módulo actualizado con nueva versión",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ModuleResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Validación de entrada fallida",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Rol distinto de ADMIN en alcance o token CSRF inválido",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Módulo inexistente, inactivo, sin rol o con NO_ACCESS",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Módulo del sistema protegido o conflicto de versión",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping(value = "/{code}", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ModuleResponse update(
            @PathVariable String code,
            @Valid @RequestBody UpdateModuleRequest request,
            Authentication authentication) {
        try {
            Module updated = moduleCatalogUseCase.updateModule(
                    authentication.getName(),
                    code,
                    new ModuleUpdateCommand(
                            request.name(),
                            request.description(),
                            request.active(),
                            request.version()));
            return responseMapper.toResponse(updated);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    private static RuntimeException translate(RuntimeException ex) {
        if (ex instanceof AuthenticationRequiredException) {
            return new InsufficientAuthenticationException("Authentication required");
        }
        if (ex instanceof ModuleInaccessibleException || ex instanceof ScopeViolationException
                || ex instanceof ModuleNotFoundException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (ex instanceof WriteOperationForbiddenException) {
            return new AccessDeniedException("Access denied");
        }
        if (ex instanceof SystemModuleProtectedException) {
            return new ApiException(ErrorCode.SYSTEM_MODULE_PROTECTED);
        }
        return ex;
    }
}
