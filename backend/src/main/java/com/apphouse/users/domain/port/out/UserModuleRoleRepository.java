package com.apphouse.users.domain.port.out;

import com.apphouse.users.domain.model.UserModuleRole;
import java.util.List;

/**
 * Puerto de persistencia de roles por usuario y módulo.
 */
public interface UserModuleRoleRepository {

    List<UserModuleRole> findByUserId(Long userId);

    boolean existsAdminForModule(String moduleCode);

    UserModuleRole save(UserModuleRole userModuleRole);
}
