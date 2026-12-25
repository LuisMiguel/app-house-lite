package com.apphouse.auth.api;

import com.apphouse.auth.api.dto.MeResponse;
import com.apphouse.auth.api.mapper.AuthResponseMapper;
import com.apphouse.auth.domain.model.ClientRequestInfo;
import com.apphouse.auth.domain.port.in.AuthMeUseCase;
import com.apphouse.auth.domain.port.in.LogoutUseCase;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.shared.api.error.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST de autenticación. Sin lógica de negocio: delega en los casos de uso
 * y traduce los rechazos de dominio a excepciones de Spring Security para el advice uniforme.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSESSIONID = "JSESSIONID";

    private final AuthMeUseCase authMeUseCase;
    private final LogoutUseCase logoutUseCase;
    private final AuthResponseMapper responseMapper;

    public AuthController(
            AuthMeUseCase authMeUseCase,
            LogoutUseCase logoutUseCase,
            AuthResponseMapper responseMapper) {
        this.authMeUseCase = authMeUseCase;
        this.logoutUseCase = logoutUseCase;
        this.responseMapper = responseMapper;
    }

    @Operation(
            summary = "Usuario autenticado actual",
            description = "Devuelve el usuario con sesión activa revalidando que siga APPROVED. "
                    + "Requiere cookie de sesión JSESSIONID; si el usuario no existe o no está "
                    + "aprobado responde 401.",
            tags = "auth",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Usuario autenticado y aprobado",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = MeResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/me", produces = MediaType.APPLICATION_JSON_VALUE)
    public MeResponse me(Authentication authentication) {
        try {
            return responseMapper.toResponse(authMeUseCase.currentUser(authentication.getName()));
        } catch (AuthenticationRequiredException ex) {
            throw new InsufficientAuthenticationException("Authentication required");
        }
    }

    @Operation(
            summary = "Cerrar sesión",
            description = "Invalida la sesión HTTP, limpia el contexto de seguridad y borra la "
                    + "cookie JSESSIONID. Requiere sesión autenticada y token CSRF válido: "
                    + "cabecera X-XSRF-TOKEN con el valor plano de la cookie XSRF-TOKEN. "
                    + "Responde 204 con sesión y CSRF válido, 401 sin sesión y 403 con "
                    + "CSRF_TOKEN_INVALID si el token falta o es inválido, conservando la sesión.",
            tags = "auth",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Token CSRF ausente o inválido (CSRF_TOKEN_INVALID)",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String email = authentication == null ? null : authentication.getName();
        logoutUseCase.logout(
                email,
                new ClientRequestInfo(
                        request.getRemoteAddr(), request.getHeader("User-Agent")));
        new SecurityContextLogoutHandler().logout(request, response, authentication);

        Cookie cookie = new Cookie(JSESSIONID, "");
        String contextPath = request.getContextPath();
        cookie.setPath(contextPath == null || contextPath.isEmpty() ? "/" : contextPath);
        cookie.setMaxAge(0);
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
    }
}
