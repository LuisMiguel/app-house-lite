package com.apphouse.mailbox.domain.port.in;

import com.apphouse.mailbox.domain.model.AuthorizeResult;
import com.apphouse.mailbox.domain.model.OAuthCallbackResult;

/**
 * Puerto de entrada del flujo OAuth2 de conexión de cuentas de correo con Google.
 */
public interface MailAccountOAuthUseCase {

    AuthorizeResult authorize(String actorEmail, Long accountId);

    OAuthCallbackResult handleCallback(String state, String code, String error);
}
