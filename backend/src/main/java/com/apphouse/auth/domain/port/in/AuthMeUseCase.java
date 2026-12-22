package com.apphouse.auth.domain.port.in;

import com.apphouse.auth.domain.model.CurrentUser;

/**
 * Caso de uso de consulta del usuario autenticado actual, revalidando su estado aprobado.
 */
public interface AuthMeUseCase {

    CurrentUser currentUser(String email);
}
