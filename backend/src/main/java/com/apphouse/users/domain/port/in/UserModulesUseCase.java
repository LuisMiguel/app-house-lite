package com.apphouse.users.domain.port.in;

import com.apphouse.users.domain.model.UserVisibleModule;
import java.util.List;

/**
 * Puerto de entrada de los módulos visibles del usuario autenticado.
 */
public interface UserModulesUseCase {

    List<UserVisibleModule> visibleModules(String actorEmail);
}
