package com.apphouse.users.api;

import com.apphouse.modules.domain.model.ModuleAccessDeniedException;
import com.apphouse.shared.api.error.ErrorResponse;
import com.apphouse.users.api.dto.MeModuleResponse;
import com.apphouse.users.api.mapper.MeModuleResponseMapper;
import com.apphouse.users.domain.port.in.UserModulesUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST de los módulos visibles del usuario autenticado.
 */
@RestController
@RequestMapping("/api/v1/me")
public class UserModulesController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";

    private final UserModulesUseCase userModulesUseCase;
    private final MeModuleResponseMapper responseMapper;

    public UserModulesController(
            UserModulesUseCase userModulesUseCase, MeModuleResponseMapper responseMapper) {
        this.userModulesUseCase = userModulesUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Módulos visibles del usuario",
            description = "Devuelve solo los módulos activos sobre los que el usuario tiene rol "
                    + "READER o ADMIN, junto con su rol. Los módulos inactivos quedan ocultos.",
            tags = "users",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Módulos visibles del usuario",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    array = @ArraySchema(
                            schema = @Schema(implementation = MeModuleResponse.class))))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: la cuenta no está aprobada",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/modules", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<MeModuleResponse> modules(Authentication authentication) {
        try {
            return responseMapper.toResponses(
                    userModulesUseCase.visibleModules(authentication.getName()));
        } catch (ModuleAccessDeniedException ex) {
            throw new AccessDeniedException("Access denied");
        }
    }
}
