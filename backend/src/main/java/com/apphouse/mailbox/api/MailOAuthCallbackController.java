package com.apphouse.mailbox.api;

import com.apphouse.mailbox.domain.model.OAuthCallbackResult;
import com.apphouse.mailbox.domain.port.in.MailAccountOAuthUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Callback público del flujo OAuth2 de Google para cuentas de correo. Siempre responde 302 a una
 * redirección fija al frontend; nunca devuelve JSON ni usa parámetros de la petición en el destino.
 */
@RestController
@RequestMapping("/api/v1/mailbox/oauth")
public class MailOAuthCallbackController {

    private final MailAccountOAuthUseCase mailAccountOAuthUseCase;

    public MailOAuthCallbackController(MailAccountOAuthUseCase mailAccountOAuthUseCase) {
        this.mailAccountOAuthUseCase = mailAccountOAuthUseCase;
    }

    @Operation(
            summary = "Callback OAuth2 de Google para una cuenta de correo",
            description = "Endpoint público que valida el state de un solo uso contra la sesión, "
                    + "intercambia el código, obtiene el email del perfil de Gmail y exige que "
                    + "coincida sin distinguir mayúsculas con el email registrado de la cuenta "
                    + "(si no coincide registra MAIL_ACCOUNT_EMAIL_MISMATCH y responde ERROR); si "
                    + "coincide, cifra el refresh token y pasa la cuenta a CONNECTED (o "
                    + "DENIED/ERROR). Responde siempre 302 a "
                    + "${APP_FRONTEND_URL}/mantenimiento/correo?result=<CONNECTED|DENIED|ERROR>"
                    + "&account=<id o vacío>.")
    @ApiResponse(
            responseCode = "302",
            description = "Redirección fija al frontend con result y account",
            headers = @Header(
                    name = "Location",
                    description = "URL fija al frontend",
                    schema = @Schema(implementation = String.class)))
    @GetMapping("/callback")
    public ResponseEntity<Void> callback(
            @RequestParam(name = "state", required = false) String state,
            @RequestParam(name = "code", required = false) String code,
            @RequestParam(name = "error", required = false) String error) {
        OAuthCallbackResult result = mailAccountOAuthUseCase.handleCallback(state, code, error);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(result.redirectUrl()))
                .build();
    }
}
