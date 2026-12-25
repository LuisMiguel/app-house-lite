package com.apphouse.users.application.service;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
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
import com.apphouse.users.domain.model.UserDetail;
import com.apphouse.users.domain.model.UserModuleEntry;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserNotFoundException;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Caso de uso de administración de usuarios. Java puro: el bean se registra en una configuración de
 * infraestructura. La autorización se delega en el motor transversal {@link AuthorizationUseCase}.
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
    private final AuthorizationUseCase authorization;
    private final AuditLogRecorder auditLogRecorder;
    private final Clock clock;

    public UserAdministrationService(
            UserRepository userRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            GroupRepository groupRepository,
            ModuleRepository moduleRepository,
            UserNotificationPort userNotificationPort,
            AuthorizationUseCase authorization,
            AuditLogRecorder auditLogRecorder,
            Clock clock) {
        this.userRepository = userRepository;
        this.userModuleRoleRepository = userModuleRoleRepository;
        this.groupRepository = groupRepository;
        this.moduleRepository = moduleRepository;
        this.userNotificationPort = userNotificationPort;
        this.authorization = authorization;
        this.auditLogRecorder = auditLogRecorder;
        this.clock = clock;
    }

    @Override
    public UserPage listUsers(
            String actorEmail, UserStatus status, Long groupId, int page, int size) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        authorization.requireScopeAvailable(context);
        if (groupId != null) {
            authorization.requireGroupInScope(context, groupId);
        }
        validatePage(page, size);
        UserQuery query = new UserQuery(
                status,
                context.scope().visibleGroupIds(),
                context.scope().includesRoot(),
                groupId);
        List<User> content = userRepository.findVisible(query, page, size);
        long totalElements = userRepository.countVisible(query);
        int totalPages = (int) ((totalElements + size - 1) / size);
        return new UserPage(content, page, size, totalElements, totalPages);
    }

    @Override
    public UserDetail getUser(String actorEmail, Long userId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        User target = requireUser(userId);
        authorization.requireElementInScope(context, target.groupId());
        return buildDetail(target);
    }

    @Override
    public long pendingCount(String actorEmail) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        authorization.requireScopeAvailable(context);
        UserQuery query = new UserQuery(
                UserStatus.PENDING,
                context.scope().visibleGroupIds(),
                context.scope().includesRoot(),
                null);
        return userRepository.countVisible(query);
    }

    @Override
    public UserDetail updateUser(String actorEmail, Long userId, UpdateUserCommand command) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        User target = requireUser(userId);
        authorization.requireElementInScope(context, target.groupId());
        authorization.requireWrite(context);
        validateUpdate(command);
        String firstName = command.firstName() != null ? command.firstName() : target.firstName();
        String lastName = command.lastName() != null ? command.lastName() : target.lastName();
        User updated = userRepository.save(
                target.withDetails(firstName, lastName, command.version()));
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.USER_UPDATED,
                AuditEntityTypes.USER,
                updated.id(),
                updated.groupId(),
                values("firstName", target.firstName(), "lastName", target.lastName()),
                values("firstName", updated.firstName(), "lastName", updated.lastName()),
                clock.instant()));
        return buildDetail(updated);
    }

    @Override
    public UserDetail changeGroup(String actorEmail, Long userId, Long groupId, int version) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        User target = requireUser(userId);
        authorization.requireElementInScope(context, target.groupId());
        authorization.requireGroupInScope(context, groupId);
        authorization.requireWrite(context);
        if (version < 0) {
            throw new IllegalArgumentException("Version must be greater than or equal to 0");
        }
        Long previousGroupId = target.groupId();
        User changed = target.changeGroup(groupId, version);
        User saved = userRepository.save(changed);
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.USER_GROUP_CHANGED,
                AuditEntityTypes.USER,
                saved.id(),
                saved.groupId(),
                values("groupId", previousGroupId),
                values("groupId", saved.groupId()),
                clock.instant()));
        return buildDetail(saved);
    }

    @Override
    public UserDetail changeModuleRole(
            String actorEmail, Long userId, String moduleCode, ModuleRole role) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        User target = requireUser(userId);
        authorization.requireElementInScope(context, target.groupId());
        Module module = requireActiveModule(moduleCode);
        authorization.requireWrite(context);
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
        if (target.status() != UserStatus.APPROVED && target.status() != UserStatus.DISABLED) {
            throw new InvalidStateTransitionException(
                    "Role can only change for APPROVED or DISABLED users");
        }
        ModuleRole actorRole = authorization.roleOn(context.actor().id(), module.code());
        ModuleRole targetRole = authorization.roleOn(target.id(), module.code());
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
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.USER_ROLE_CHANGED,
                AuditEntityTypes.USER,
                target.id(),
                target.groupId(),
                values("moduleCode", module.code(), "role", targetRole.name()),
                values("moduleCode", module.code(), "role", role.name()),
                clock.instant()));
        return buildDetail(target);
    }

    @Override
    public UserDetail approveUser(
            String actorEmail, Long userId, Long groupId, Map<String, ModuleRole> modules) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        User target = requireUser(userId);
        authorization.requireElementInScope(context, target.groupId());
        authorization.requireGroupInScope(context, groupId);
        authorization.requireWrite(context);
        if (groupId == null) {
            throw new IllegalArgumentException("Group is required");
        }
        if (target.status() != UserStatus.PENDING) {
            throw new InvalidStateTransitionException("Only PENDING users can be approved");
        }
        Map<String, ModuleRole> requested = modules == null ? Map.of() : modules;
        List<ModuleRoleAssignment> assignments = new ArrayList<>();
        Map<String, String> assignedRoles = new LinkedHashMap<>();
        for (Map.Entry<String, ModuleRole> entry : requested.entrySet()) {
            String code = entry.getKey();
            ModuleRole requestedRole = entry.getValue();
            if (requestedRole == null) {
                throw new IllegalArgumentException("Role is required for module: " + code);
            }
            Module module = requireActiveModule(code);
            ModuleRole actorRole = authorization.roleOn(context.actor().id(), module.code());
            if (rank(requestedRole) > rank(actorRole)) {
                throw new RoleExceedsOwnException(
                        "Requested role exceeds actor role on module '" + module.code() + "'");
            }
            if (requestedRole != ModuleRole.NO_ACCESS) {
                assignments.add(new ModuleRoleAssignment(module.id(), requestedRole));
                assignedRoles.put(code, requestedRole.name());
            }
        }
        User approved = userRepository.save(target.approve(groupId, clock.instant()));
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
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.USER_APPROVED,
                AuditEntityTypes.USER,
                approved.id(),
                approved.groupId(),
                values("status", UserStatus.PENDING.name()),
                values(
                        "status", UserStatus.APPROVED.name(),
                        "groupId", approved.groupId(),
                        "roles", assignedRoles),
                clock.instant()));
        return buildDetail(approved);
    }

    @Override
    public UserDetail rejectUser(String actorEmail, Long userId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        User target = requireUser(userId);
        authorization.requireElementInScope(context, target.groupId());
        authorization.requireWrite(context);
        User rejected = userRepository.save(target.reject());
        userModuleRoleRepository.deleteByUserId(rejected.id());
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.USER_REJECTED,
                AuditEntityTypes.USER,
                rejected.id(),
                rejected.groupId(),
                values("status", UserStatus.PENDING.name()),
                values("status", UserStatus.REJECTED.name()),
                clock.instant()));
        return buildDetail(rejected);
    }

    @Override
    public UserDetail reopenUser(String actorEmail, Long userId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        User target = requireUser(userId);
        authorization.requireElementInScope(context, target.groupId());
        authorization.requireWrite(context);
        User reopened = userRepository.save(target.reopen());
        userModuleRoleRepository.deleteByUserId(reopened.id());
        notifyPendingUser(reopened);
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.USER_REOPENED,
                AuditEntityTypes.USER,
                reopened.id(),
                reopened.groupId(),
                values("status", UserStatus.REJECTED.name()),
                values("status", UserStatus.PENDING.name()),
                clock.instant()));
        return buildDetail(reopened);
    }

    @Override
    public UserDetail disableUser(String actorEmail, Long userId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        User target = requireUser(userId);
        authorization.requireElementInScope(context, target.groupId());
        authorization.requireWrite(context);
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
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.USER_DISABLED,
                AuditEntityTypes.USER,
                saved.id(),
                saved.groupId(),
                values("status", UserStatus.APPROVED.name()),
                values("status", UserStatus.DISABLED.name()),
                clock.instant()));
        return buildDetail(saved);
    }

    @Override
    public UserDetail enableUser(String actorEmail, Long userId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.USERS.code());
        User target = requireUser(userId);
        authorization.requireElementInScope(context, target.groupId());
        authorization.requireWrite(context);
        User saved = userRepository.save(target.enable());
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.USER_ENABLED,
                AuditEntityTypes.USER,
                saved.id(),
                saved.groupId(),
                values("status", UserStatus.DISABLED.name()),
                values("status", UserStatus.APPROVED.name()),
                clock.instant()));
        return buildDetail(saved);
    }

    private User requireUser(Long userId) {
        if (userId == null) {
            throw new UserNotFoundException("User id is required");
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + userId));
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
                .orElseThrow(() -> new ModuleInaccessibleException(
                        "Module not found or inactive: " + moduleCode));
    }

    private boolean isApprovedUsersAdmin(User user) {
        if (user.status() != UserStatus.APPROVED) {
            return false;
        }
        return authorization.roleOn(user.id(), DeclaredModule.USERS.code()) == ModuleRole.ADMIN;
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

    private void recordAudit(AuditEvent event) {
        try {
            auditLogRecorder.record(event);
        } catch (RuntimeException ignored) {
            // Un fallo de auditoría nunca altera la operación administrativa (CA6).
        }
    }

    private static Map<String, Object> values(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private record ModuleRoleAssignment(Long moduleId, ModuleRole role) {
    }
}
