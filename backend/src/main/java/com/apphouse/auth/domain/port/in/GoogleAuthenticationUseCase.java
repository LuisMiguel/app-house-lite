package com.apphouse.auth.domain.port.in;

import com.apphouse.auth.domain.model.ClientRequestInfo;
import com.apphouse.auth.domain.model.GoogleIdentity;
import com.apphouse.users.domain.model.User;

/**
 * Caso de uso de autenticación con Google: valida identidad, provisiona en {@code PENDING}
 * si es nueva y solo permite completar el acceso a usuarios {@code APPROVED}. Recibe los datos
 * de la petición HTTP (IP y user agent) para los eventos de acceso.
 */
public interface GoogleAuthenticationUseCase {

    User login(GoogleIdentity identity, ClientRequestInfo requestInfo);
}
