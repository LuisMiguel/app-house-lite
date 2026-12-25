package com.apphouse.users.application.service;

import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserVisibleModule;
import com.apphouse.users.domain.port.in.UserModulesUseCase;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Caso de uso de los módulos visibles del usuario autenticado: solo módulos activos con rol
 * {@code READER} o {@code ADMIN}. Java puro: el bean se registra en una configuración de
 * infraestructura.
 */
public class UserVisibleModulesService implements UserModulesUseCase {

    private final AuthorizationUseCase authorization;
    private final UserModuleRoleRepository userModuleRoleRepository;
    private final ModuleRepository moduleRepository;

    public UserVisibleModulesService(
            AuthorizationUseCase authorization,
            UserModuleRoleRepository userModuleRoleRepository,
            ModuleRepository moduleRepository) {
        this.authorization = authorization;
        this.userModuleRoleRepository = userModuleRoleRepository;
        this.moduleRepository = moduleRepository;
    }

    @Override
    public List<UserVisibleModule> visibleModules(String actorEmail) {
        User actor = authorization.authenticate(actorEmail).actor();
        Map<Long, ModuleRole> rolesByModule = userModuleRoleRepository.findByUserId(actor.id())
                .stream()
                .collect(Collectors.toMap(
                        UserModuleRole::moduleId,
                        UserModuleRole::role,
                        (first, second) -> first));
        return moduleRepository.findAll().stream()
                .filter(Module::active)
                .filter(module -> hasVisibleRole(rolesByModule.get(module.id())))
                .map(module -> new UserVisibleModule(
                        module.id(),
                        module.code(),
                        module.name(),
                        module.description(),
                        module.active(),
                        module.version(),
                        rolesByModule.get(module.id())))
                .sorted(Comparator.comparing(UserVisibleModule::code))
                .toList();
    }

    private static boolean hasVisibleRole(ModuleRole role) {
        return role == ModuleRole.READER || role == ModuleRole.ADMIN;
    }
}
