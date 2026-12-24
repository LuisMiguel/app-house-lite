package com.apphouse.users.application.service;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.InvalidStateTransitionException;
import com.apphouse.users.domain.model.LastAdminProtectedException;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.RoleExceedsOwnException;
import com.apphouse.users.domain.model.SelfDisableForbiddenException;
import com.apphouse.users.domain.model.SelfRoleReductionForbiddenException;
import com.apphouse.users.domain.model.UpdateUserCommand;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserAccessUnavailableException;
import com.apphouse.users.domain.model.UserDetail;
import com.apphouse.users.domain.model.UserModuleEntry;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserPage;
import com.apphouse.users.domain.model.UserQuery;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.in.UserAdministrationUseCase;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserNotificationPort;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Caso de uso de administración de usuarios. Java puro: el bean se registra en una configuración de
 * infraestructura. La autorización provisional se delega en {@link UserAccessResolver}.
 */
public class UserAdministrationService implements UserAdministrationUseCase {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_FIRST_NAME_LENGTH = 120;
    private static final int MAX_LAST_NAME_LENGTH = 200;

    private final UserRepository userRepository;
    private final UserModuleRoleRepository userModuleRoleRepository;
    private final GroupRepository groupRepository;
    private final ModuleRepository moduleRepository;
    private final UserNotificationPort userNotificationPort;
    private final UserAccessResolver accessResolver;
    private final Clock clock;

    public UserAdministrationService(
            UserRepository userRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            GroupRepository groupRepository,
            ModuleRepository moduleRepository,
            UserNotificationPort userNotificationPort,
            UserAccessResolver accessResolver,
            Clock clock) {
        this.userRepository = userRepository;
        this.userModuleRoleRepository = userModuleRoleRepository;
        this.groupRepository = groupRepository;
        this.moduleRepository = moduleRepository;
        this.userNotificationPort = userNotificationPort;
        this.accessResolver = accessResolver;
        this.clock = clock;
    }

    @Override
    public UserPage listUsers(
            String actorEmail, UserStatus status, Long groupId, int page, int size) {
        validatePage(page, size);
        UserAccessResolver.AccessContext context = accessResolver.resolveRead(actorEmail);
        if (groupId != null) {
            accessResolver.requireVisibleGroup(context, groupId);
        }
        UserQuery query = new UserQuery(
                status, context.visibleIds(), context.includesRoot(), groupId);
        List<User> content = userRepository.findVisible(query, page, size);
        long totalElements = userRepository.countVisible(query);
        int totalPages = (int) ((totalElements + size - 1) / size);
        return new UserPage(content, page, size, totalElements, totalPages);
    }

    @Override
    public UserDetail getUser(String actorEmail, Long userId) {
        UserAccessResolver.AccessContext context = accessResolver.resolveRead(actorEmail);
        User target = accessResolver.requireVisibleUser(context, userId);
        return buildDetail(target);
    }

    @Override
    public long pendingCount(String actorEmail) {
        UserAccessResolver.AccessContext context = accessResolver.resolveRead(actorEmail);
        UserQuery query = new UserQuery(
                UserStatus.PENDING, context.visibleIds(), context.includesRoot(), null);
        return userRepository.countVisible(query);
    }

    @Override
    public UserDetail updateUser(String actorEmail, Long userId, UpdateUserCommand command) {
        UserAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        User target = accessResolver.requireVisibleUser(context, userId);
        validateUpdate(command);
        String firstName = command.firstName() != null ? command.firstName() : target.firstName();
        String lastName = command.lastName() != null ? command.lastName() : target.lastName();
        User updated = userRepository.save(
                target.withDetails(firstName, lastName, command.version()));
        return buildDetail(updated);
    }

    @Override
    public UserDetail changeGroup(String actorEmail, Long userId, Long groupId, int version) {
        UserAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        User target = accessResolver.requireVisibleUser(context, userId);
        if (version < 0) {
            throw new IllegalArgumentException("Version must be greater than or equal to 0");
        }
        User changed = target.changeGroup(groupId, version);
        accessResolver.requireVisibleGroup(context, groupId);
        User saved = userRepository.save(changed);
        return buildDetail(saved);
    }

    @Override
    public UserDetail changeModuleRole(
            String actorEmail, Long userId, String moduleCode, ModuleRole role) {
        UserAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        User target = accessResolver.requireVisibleUser(context, userId);
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
        Module module = requireActiveModule(moduleCode);
        if (target.status() != UserStatus.APPROVED && target.status() != UserStatus.DISABLED) {
            throw new InvalidStateTransitionException(
                    "Role can only change for APPROVED or DISABLED users");
        }
        ModuleRole actorRole = roleOn(context.actor(), module);
        ModuleRole targetRole = roleOn(target, module);
        if (rank(targetRole) > rank(actorRole)) {
            throw new RoleExceedsOwnException(
                    "Target role exceeds actor role on module '" + module.code() + "'");
        }
        if (rank(role) > rank(actorRole)) {
            throw new RoleExceedsOwnException(
                    "Requested role exceeds actor role on module '" + module.code() + "'");
        }
        boolean usersModule = isUsersModule(module);
        if (target.id().equals(context.actor().id()) && usersModule && role != ModuleRole.ADMIN) {
            throw new SelfRoleReductionForbiddenException(
                    "An administrator cannot reduce their own role on module 'users'");
        }
        if (usersModule
                && targetRole == ModuleRole.ADMIN
                && target.status() == UserStatus.APPROVED
                && role != ModuleRole.ADMIN
                && !userModuleRoleRepository.existsApprovedAdminForModuleExcluding(
                        DeclaredModule.USERS.code(), target.id())) {
            throw new LastAdminProtectedException(
                    "The last approved administrator of module 'users' cannot be modified");
        }
        if (role == ModuleRole.NO_ACCESS) {
            userModuleRoleRepository.deleteByUserIdAndModuleId(target.id(), module.id());
        } else {
            userModuleRoleRepository.upsert(
                    new UserModuleRole(target.id(), module.id(), role));
        }
        return buildDetail(target);
    }

    @Override
    public UserDetail approveUser(
            String actorEmail, Long userId, Long groupId, Map<String, ModuleRole> modules) {
        UserAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        User target = accessResolver.requireVisibleUser(context, userId);
        if (groupId == null) {
            throw new IllegalArgumentException("Group is required");
        }
        if (target.status() != UserStatus.PENDING) {
            throw new InvalidStateTransitionException("Only PENDING users can be approved");
        }
        Group group = accessResolver.requireVisibleGroup(context, groupId);
        Map<String, ModuleRole> requested = modules == null ? Map.of() : modules;
        List<ModuleRoleAssignment> assignments = new ArrayList<>();
        for (Map.Entry<String, ModuleRole> entry : requested.entrySet()) {
            String code = entry.getKey();
            ModuleRole requestedRole = entry.getValue();
            if (requestedRole == null) {
                throw new IllegalArgumentException("Role is required for module: " + code);
            }
            Module module = requireActiveModule(code);
            ModuleRole actorRole = roleOn(context.actor(), module);
            if (rank(requestedRole) > rank(actorRole)) {
                throw new RoleExceedsOwnException(
                        "Requested role exceeds actor role on module '" + module.code() + "'");
            }
            if (requestedRole != ModuleRole.NO_ACCESS) {
                assignments.add(new ModuleRoleAssignment(module.id(), requestedRole));
            }
        }
        User approved = userRepository.save(target.approve(group.id(), clock.instant()));
        userModuleRoleRepository.deleteByUserId(approved.id());
        for (ModuleRoleAssignment assignment : assignments) {
            userModuleRoleRepository.upsert(new UserModuleRole(
                    approved.id(), assignment.moduleId(), assignment.role()));
        }
        try {
            userNotificationPort.sendApprovalNotice(approved);
        } catch (RuntimeException ignored) {
            // Un fallo de correo no revierte la aprobación ni altera la respuesta.
        }
        return buildDetail(approved);
    }

    @Override
    public UserDetail rejectUser(String actorEmail, Long userId) {
        UserAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        User target = accessResolver.requireVisibleUser(context, userId);
        User rejected = userRepository.save(target.reject());
        userModuleRoleRepository.deleteByUserId(rejected.id());
        return buildDetail(rejected);
    }

    @Override
    public UserDetail reopenUser(String actorEmail, Long userId) {
        UserAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        User target = accessResolver.requireVisibleUser(context, userId);
        User reopened = userRepository.save(target.reopen());
        userModuleRoleRepository.deleteByUserId(reopened.id());
        notifyPendingUser(reopened);
        return buildDetail(reopened);
    }

    @Override
    public UserDetail disableUser(String actorEmail, Long userId) {
        UserAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        User target = accessResolver.requireVisibleUser(context, userId);
        User disabled = target.disable();
        if (target.id().equals(context.actor().id())) {
            throw new SelfDisableForbiddenException(
                    "An administrator cannot disable themselves");
        }
        if (isApprovedUsersAdmin(target)
                && !userModuleRoleRepository.existsApprovedAdminForModuleExcluding(
                        DeclaredModule.USERS.code(), target.id())) {
            throw new LastAdminProtectedException(
                    "The last approved administrator of module 'users' cannot be disabled");
        }
        User saved = userRepository.save(disabled);
        return buildDetail(saved);
    }

    @Override
    public UserDetail enableUser(String actorEmail, Long userId) {
        UserAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        User target = accessResolver.requireVisibleUser(context, userId);
        User saved = userRepository.save(target.enable());
        return buildDetail(saved);
    }

    private UserDetail buildDetail(User user) {
        List<Module> activeModules = moduleRepository.findAll().stream()
                .filter(Module::active)
                .sorted(Comparator.comparing(Module::code))
                .toList();
        Map<Long, ModuleRole> rolesByModule = new HashMap<>();
        if (user.status() != UserStatus.PENDING && user.status() != UserStatus.REJECTED) {
            for (UserModuleRole role : userModuleRoleRepository.findByUserId(user.id())) {
                rolesByModule.putIfAbsent(role.moduleId(), role.role());
            }
        }
        List<UserModuleEntry> entries = activeModules.stream()
                .map(module -> new UserModuleEntry(
                        module.code(),
                        module.name(),
                        rolesByModule.getOrDefault(module.id(), ModuleRole.NO_ACCESS)))
                .toList();
        return new UserDetail(user, entries);
    }

    private void notifyPendingUser(User pending) {
        try {
            Optional<Group> root = groupRepository.findRoot();
            if (root.isEmpty()) {
                return;
            }
            List<User> admins = userRepository.findApprovedAdminsForModuleInGroup(
                    DeclaredModule.USERS.code(), root.get().id());
            if (admins != null && !admins.isEmpty()) {
                userNotificationPort.sendPendingUserNotice(pending, admins);
            }
        } catch (RuntimeException ignored) {
            // Un fallo al resolver destinatarios o notificar no revierte ni altera la respuesta.
        }
    }

    private Module requireActiveModule(String moduleCode) {
        return moduleRepository.findByCode(moduleCode)
                .filter(Module::active)
                .orElseThrow(() -> new UserAccessUnavailableException(
                        "Module not found or inactive: " + moduleCode));
    }

    private ModuleRole roleOn(User user, Module module) {
        return userModuleRoleRepository.findByUserId(user.id()).stream()
                .filter(role -> module.id().equals(role.moduleId()))
                .map(UserModuleRole::role)
                .findFirst()
                .orElse(ModuleRole.NO_ACCESS);
    }

    private boolean isApprovedUsersAdmin(User user) {
        if (user.status() != UserStatus.APPROVED) {
            return false;
        }
        Optional<Module> usersModule = moduleRepository.findByCode(DeclaredModule.USERS.code());
        return usersModule.isPresent()
                && roleOn(user, usersModule.get()) == ModuleRole.ADMIN;
    }

    private static boolean isUsersModule(Module module) {
        return DeclaredModule.USERS.code().equals(module.code());
    }

    private static int rank(ModuleRole role) {
        return switch (role) {
            case NO_ACCESS -> 0;
            case READER -> 1;
            case ADMIN -> 2;
        };
    }

    private static void validatePage(int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }

    private static void validateUpdate(UpdateUserCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("Update command is required");
        }
        if (command.version() == null) {
            throw new IllegalArgumentException("Version is required");
        }
        if (command.version() < 0) {
            throw new IllegalArgumentException("Version must be greater than or equal to 0");
        }
        if (command.firstName() == null && command.lastName() == null) {
            throw new IllegalArgumentException("At least one of firstName or lastName is required");
        }
        if (command.firstName() != null) {
            if (command.firstName().isBlank()) {
                throw new IllegalArgumentException("First name must not be blank");
            }
            if (command.firstName().length() > MAX_FIRST_NAME_LENGTH) {
                throw new IllegalArgumentException("First name is too long");
            }
        }
        if (command.lastName() != null) {
            if (command.lastName().isBlank()) {
                throw new IllegalArgumentException("Last name must not be blank");
            }
            if (command.lastName().length() > MAX_LAST_NAME_LENGTH) {
                throw new IllegalArgumentException("Last name is too long");
            }
        }
    }

    private record ModuleRoleAssignment(Long moduleId, ModuleRole role) {
    }
}
