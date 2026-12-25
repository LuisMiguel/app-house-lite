package com.apphouse.users.domain.port.in;

import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.UpdateUserCommand;
import com.apphouse.users.domain.model.UserDetail;
import com.apphouse.users.domain.model.UserPage;
import com.apphouse.users.domain.model.UserStatus;
import java.util.Map;

/**
 * Puerto de entrada de administración de usuarios: listado, detalle, contador de pendientes,
 * modificación, cambio de grupo y rol, y transiciones de estado.
 */
public interface UserAdministrationUseCase {

    UserPage listUsers(
            String actorEmail, UserStatus status, Long groupId, int page, int size);

    UserDetail getUser(String actorEmail, Long userId);

    UserDetail updateUser(String actorEmail, Long userId, UpdateUserCommand command);

    UserDetail changeGroup(String actorEmail, Long userId, Long groupId, int version);

    UserDetail changeModuleRole(
            String actorEmail, Long userId, String moduleCode, ModuleRole role);

    UserDetail approveUser(
            String actorEmail, Long userId, Long groupId, Map<String, ModuleRole> modules);

    UserDetail rejectUser(String actorEmail, Long userId);

    UserDetail reopenUser(String actorEmail, Long userId);

    UserDetail disableUser(String actorEmail, Long userId);

    UserDetail enableUser(String actorEmail, Long userId);

    long pendingCount(String actorEmail);
}
