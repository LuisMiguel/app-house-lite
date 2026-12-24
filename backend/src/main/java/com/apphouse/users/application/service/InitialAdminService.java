package com.apphouse.users.application.service;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.InitialAdminException;
import com.apphouse.users.domain.model.InvalidEmailException;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.in.InitialAdminUseCase;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Caso de uso del administrador inicial. Java puro: el bean se registra en una configuración de
 * infraestructura.
 *
 * <p>Es idempotente: si ya existe un rol {@code ADMIN} sobre el módulo {@code users} no hace nada.
 * En caso contrario crea el usuario indicado en estado {@code APPROVED}, en el grupo raíz y con
 * rol {@code ADMIN} en todos los módulos existentes.</p>
 */
public class InitialAdminService implements InitialAdminUseCase {

    static final String USERS_MODULE_CODE = DeclaredModule.USERS.code();
    static final String ADMIN_FIRST_NAME = "Administrador";
    static final String ADMIN_LAST_NAME = "Inicial";

    private final UserRepository userRepository;
    private final UserModuleRoleRepository userModuleRoleRepository;
    private final GroupRepository groupRepository;
    private final ModuleRepository moduleRepository;
    private final Clock clock;

    public InitialAdminService(
            UserRepository userRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            GroupRepository groupRepository,
            ModuleRepository moduleRepository,
            Clock clock) {
        this.userRepository = userRepository;
        this.userModuleRoleRepository = userModuleRoleRepository;
        this.groupRepository = groupRepository;
        this.moduleRepository = moduleRepository;
        this.clock = clock;
    }

    @Override
    public void ensureInitialAdmin(String initialAdminEmail) {
        if (userModuleRoleRepository.existsAdminForModule(USERS_MODULE_CODE)) {
            return;
        }
        if (initialAdminEmail == null || initialAdminEmail.isBlank()) {
            throw new InitialAdminException(
                    "APP_INITIAL_ADMIN_EMAIL is required to create the initial ADMIN user "
                            + "for module 'users'");
        }
        String normalizedEmail;
        try {
            normalizedEmail = User.normalizeEmail(initialAdminEmail);
        } catch (InvalidEmailException ex) {
            throw new InitialAdminException(
                    "APP_INITIAL_ADMIN_EMAIL does not contain a valid email address");
        }
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new InitialAdminException(
                    "A user already exists for APP_INITIAL_ADMIN_EMAIL without the ADMIN role "
                            + "on module 'users'; resolve the conflict manually");
        }
        Group rootGroup = groupRepository.findRoot()
                .orElseThrow(() -> new InitialAdminException(
                        "Root group not found; check Flyway seed data before creating the "
                                + "initial ADMIN user"));
        List<Module> modules = moduleRepository.findAll();
        if (modules.isEmpty()) {
            throw new InitialAdminException(
                    "No modules found; check Flyway seed data before creating the initial ADMIN "
                            + "user");
        }

        Instant now = clock.instant();
        User admin = new User(
                null,
                normalizedEmail,
                ADMIN_FIRST_NAME,
                ADMIN_LAST_NAME,
                UserStatus.APPROVED,
                rootGroup.id(),
                now,
                now,
                null);
        User saved = userRepository.save(admin);
        for (Module module : modules) {
            userModuleRoleRepository.save(
                    new UserModuleRole(saved.id(), module.id(), ModuleRole.ADMIN));
        }
    }
}
