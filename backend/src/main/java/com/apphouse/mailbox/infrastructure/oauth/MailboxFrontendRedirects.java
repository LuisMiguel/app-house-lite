package com.apphouse.mailbox.infrastructure.oauth;

import com.apphouse.mailbox.domain.model.OAuthResult;
import com.apphouse.mailbox.domain.port.out.OAuthRedirectPort;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Construye la redirección fija al frontend a partir de la URL base validada por {@code AuthSettings}.
 * Solo concatena la base, un resultado de la enumeración cerrada y el id numérico de la cuenta (o
 * vacío); ningún parámetro de la petición altera el destino.
 */
public class MailboxFrontendRedirects implements OAuthRedirectPort {

    private static final String RESULT_PATH = "/mantenimiento/correo?result=";

    private final String frontendUrl;

    public MailboxFrontendRedirects(String frontendUrl) {
        if (frontendUrl == null || frontendUrl.isBlank()) {
            throw new IllegalArgumentException("frontendUrl must not be blank");
        }
        this.frontendUrl = Objects.requireNonNull(frontendUrl.trim());
    }

    @Override
    public String redirect(OAuthResult result, Long accountId) {
        OAuthResult effectiveResult = result == null ? OAuthResult.ERROR : result;
        String encodedResult = encode(effectiveResult.name());
        String encodedAccount = accountId == null ? "" : encode(String.valueOf(accountId));
        return frontendUrl + RESULT_PATH + encodedResult + "&account=" + encodedAccount;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
