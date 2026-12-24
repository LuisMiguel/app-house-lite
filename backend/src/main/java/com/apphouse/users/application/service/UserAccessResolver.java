package com.apphouse.users.application.service;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.InvalidEmailException;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserAccessDeniedException;
import com.apphouse.users.domain.model.UserAccessUnavailableException;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserNotFoundException;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Resolución provisional de acceso a la administración de usuarios (ADR-016): exige usuario
 * aprobado, rol sobre el módulo {@code users} y alcance por subárbol del grupo del actor. Los
 * usuarios sin grupo ({@code PENDING}/{@code REJECTED}) son visibles solo si el actor tiene alcance
 * sobre el grupo raíz. Punto único de sustitución para HIST-015.
 */
public class UserAccessResolver {

    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final UserModuleRoleRepository userModuleRoleRepository;
    private final ModuleRepository moduleRepository;

    public UserAccessResolver(
            GroupRepository groupRepository,
            UserRepository userRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            ModuleRepository moduleRepository) {
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.userModuleRoleRepository = userModuleRoleRepository;
        this.moduleRepository = moduleRepository;
    }

    public AccessContext resolveRead(String actorEmail) {
        return resolve(actorEmail, false);
    }

    public AccessContext resolveWrite(String actorEmail) {
        return resolve(actorEmail, true);
    }

    /**
     * Exige que el grupo indicado exista y pertenezca al subárbol visible del actor.
     */
    public Group requireVisibleGroup(AccessContext context, Long groupId) {
        if (groupId == null) {
            throw new UserAccessUnavailableException("Group is required");
        }
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new UserAccessUnavailableException(
                        "Group not found: " + groupId));
        if (!context.visibleIds().contains(group.id())) {
            throw new UserAccessUnavailableException(
                    "Group is out of the actor subtree: " + groupId);
        }
        return group;
    }

    /**
     * Exige que el usuario exista y sea visible para el alcance del actor.
     */
    public User requireVisibleUser(AccessContext context, Long userId) {
        if (userId == null) {
            throw new UserNotFoundException("User id is required");
        }
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + userId));
        boolean visible = target.groupId() == null
                ? context.includesRoot()
                : context.visibleIds().contains(target.groupId());
        if (!visible) {
            throw new UserAccessUnavailableException("User is not visible: " + userId);
        }
        return target;
    }

    private AccessContext resolve(String rawEmail, boolean writeOperation) {
        User actor = requireApprovedActor(rawEmail);
        ModuleRole role = resolveUsersRole(actor);
        if (role == ModuleRole.NO_ACCESS) {
            throw new UserAccessUnavailableException(
                    "No role on module '" + DeclaredModule.USERS.code() + "'");
        }
        if (writeOperation && role != ModuleRole.ADMIN) {
            throw new UserAccessDeniedException(
                    "Required role ADMIN on module '" + DeclaredModule.USERS.code() + "'");
        }
        if (actor.groupId() == null) {
            throw new UserAccessUnavailableException("Authenticated user has no group");
        }
        List<Group> visibleGroups = groupRepository.findSubtreeIncludingSelf(actor.groupId());
        Set<Long> visibleIds = visibleGroups.stream()
                .map(Group::id)
                .collect(Collectors.toUnmodifiableSet());
        if (visibleIds.isEmpty() || !visibleIds.contains(actor.groupId())) {
            throw new UserAccessUnavailableException(
                    "Authenticated user group is not accessible");
        }
        boolean includesRoot = groupRepository.findRoot()
                .map(root -> visibleIds.contains(root.id()))
                .orElse(false);
        return new AccessContext(actor, role, visibleGroups, visibleIds, includesRoot);
    }

    private User requireApprovedActor(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new UserAccessDeniedException("Authenticated email is required");
        }
        String email;
        try {
            email = User.normalizeEmail(rawEmail);
        } catch (InvalidEmailException ex) {
            throw new UserAccessDeniedException("Authenticated email is not valid");
        }
        User actor = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserAccessDeniedException("Authenticated user not found"));
        if (actor.status() != UserStatus.APPROVED) {
            throw new UserAccessDeniedException("Authenticated user is not approved");
        }
        return actor;
    }

    private ModuleRole resolveUsersRole(User actor) {
        Module usersModule = moduleRepository
                .findByCode(DeclaredModule.USERS.code())
                .orElse(null);
        if (usersModule == null) {
            return ModuleRole.NO_ACCESS;
        }
        return userModuleRoleRepository.findByUserId(actor.id()).stream()
                .filter(role -> usersModule.id().equals(role.moduleId()))
                .map(UserModuleRole::role)
                .findFirst()
                .orElse(ModuleRole.NO_ACCESS);
    }

    /**
     * Contexto de acceso resuelto para un actor: usuario, rol en {@code users}, subárbol visible y
     * si el alcance incluye el grupo raíz.
     */
    public record AccessContext(
            User actor,
            ModuleRole role,
            List<Group> visibleGroups,
            Set<Long> visibleIds,
            boolean includesRoot) {

        public AccessContext {
            visibleGroups = visibleGroups == null ? List.of() : List.copyOf(visibleGroups);
            visibleIds = visibleIds == null ? Set.of() : Set.copyOf(visibleIds);
        }
    }
}
