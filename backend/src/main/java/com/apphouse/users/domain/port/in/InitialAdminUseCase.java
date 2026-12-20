package com.apphouse.users.domain.port.in;

/**
 * Puerto de entrada del bootstrap del administrador inicial.
 */
public interface InitialAdminUseCase {

    void ensureInitialAdmin(String initialAdminEmail);
}
