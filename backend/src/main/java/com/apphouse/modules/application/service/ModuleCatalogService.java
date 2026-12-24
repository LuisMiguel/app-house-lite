package com.apphouse.modules.application.service;

import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.model.ModuleAccessDeniedException;
import com.apphouse.modules.domain.model.ModuleNotFoundException;
import com.apphouse.modules.domain.model.ModuleUpdateCommand;
import com.apphouse.modules.domain.model.SystemModuleProtectedException;
import com.apphouse.modules.domain.port.in.ModuleCatalogUseCase;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.InvalidEmailException;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.util.Comparator;
import java.util.List;

/**
 * Caso de uso del catálogo de módulos. Java puro: el bean se registra en una configuración de
 * infraestructura.
 *
 * <p>La comprobación provisional de acceso sobre el módulo {@code modules} queda aislada en este
 * servicio para que HIST-015 la sustituya sin tocar la API ni la persistencia.</p>
 */
public class ModuleCatalogService implements ModuleCatalogUseCase {

    private final UserRepository userRepository;
    private final UserModuleRoleRepository userModuleRoleRepository;
    private final ModuleRepository moduleRepository;

    public ModuleCatalogService(
            UserRepository userRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            ModuleRepository moduleRepository) {
        this.userRepository = userRepository;
        this.userModuleRoleRepository = userModuleRoleRepository;
        this.moduleRepository = moduleRepository;
    }

    @Override
    public List<Module> listModules(String actorEmail) {
        requireModulesRole(actorEmail, false);
        return moduleRepository.findAll().stream()
                .sorted(Comparator.comparing(Module::code))
                .toList();
    }

    @Override
    public Module getModule(String actorEmail, String code) {
        requireModulesRole(actorEmail, false);
        return moduleRepository.findByCode(code)
                .orElseThrow(() -> new ModuleNotFoundException(code));
    }

    @Override
    public Module updateModule(String actorEmail, String code, ModuleUpdateCommand command) {
        requireModulesRole(actorEmail, true);
        Module current = moduleRepository.findByCode(code)
                .orElseThrow(() -> new ModuleNotFoundException(code));
        if (!command.active() && DeclaredModule.isSystemCode(current.code())) {
            throw new SystemModuleProtectedException(current.code());
        }
        Module updated = current.withDetails(
                command.name(), command.description(), command.active(), command.version());
        return moduleRepository.save(updated);
    }

    private void requireModulesRole(String actorEmail, boolean adminRequired) {
        User actor = requireApprovedActor(actorEmail);
        ModuleRole role = roleOnModulesModule(actor);
        boolean allowed = adminRequired
                ? role == ModuleRole.ADMIN
                : role == ModuleRole.READER || role == ModuleRole.ADMIN;
        if (!allowed) {
            throw new ModuleAccessDeniedException(
                    "Required role on module '" + DeclaredModule.MODULES.code() + "' not granted");
        }
    }

    private User requireApprovedActor(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new ModuleAccessDeniedException("Authenticated email is required");
        }
        String email;
        try {
            email = User.normalizeEmail(rawEmail);
        } catch (InvalidEmailException ex) {
            throw new ModuleAccessDeniedException("Authenticated email is not valid");
        }
        User actor = userRepository.findByEmail(email)
                .orElseThrow(() -> new ModuleAccessDeniedException("Authenticated user not found"));
        if (actor.status() != UserStatus.APPROVED) {
            throw new ModuleAccessDeniedException("Authenticated user is not approved");
        }
        return actor;
    }

    private ModuleRole roleOnModulesModule(User actor) {
        Module modulesModule = moduleRepository
                .findByCode(DeclaredModule.MODULES.code())
                .orElse(null);
        if (modulesModule == null) {
            return ModuleRole.NO_ACCESS;
        }
        return userModuleRoleRepository.findByUserId(actor.id()).stream()
                .filter(role -> modulesModule.id().equals(role.moduleId()))
                .map(UserModuleRole::role)
                .findFirst()
                .orElse(ModuleRole.NO_ACCESS);
    }
}
