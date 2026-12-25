package com.apphouse.auth.domain.port.in;

import com.apphouse.auth.domain.model.ClientRequestInfo;

/**
 * Caso de uso de cierre de sesión: registra el evento {@code LOGOUT} del usuario autenticado.
 */
public interface LogoutUseCase {

    void logout(String email, ClientRequestInfo requestInfo);
}
