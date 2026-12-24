package com.apphouse.groups.application.service;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupAccessDeniedException;
import com.apphouse.groups.domain.model.GroupAccessUnavailableException;
import com.apphouse.groups.domain.model.GroupMoveOutOfScopeException;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.InvalidEmailException;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Resolución provisional de acceso a grupos (ADR-015): exige usuario aprobado, rol sobre el
 * módulo {@code groups} y subárbol visible del grupo del actor. Punto único de sustitución para
 * HIST-015.
 */
public class GroupAccessResolver {

    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final UserModuleRoleRepository userModuleRoleRepository;
    private final ModuleRepository moduleRepository;

    public GroupAccessResolver(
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

    public Group requireVisible(AccessContext context, Long groupId) {
        if (groupId == null || !context.visibleIds().contains(groupId)) {
            throw new GroupAccessUnavailableException("Group is not visible: " + groupId);
        }
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new GroupAccessUnavailableException("Group not found: " + groupId));
    }

    public Group requireMoveDestination(AccessContext context, Long destinationId) {
        if (destinationId == null) {
            throw new GroupAccessUnavailableException("Destination group is required");
        }
        Group destination = groupRepository.findById(destinationId)
                .orElseThrow(() -> new GroupAccessUnavailableException(
                        "Destination group not found: " + destinationId));
        if (!context.visibleIds().contains(destination.id())) {
            throw new GroupMoveOutOfScopeException(
                    "Destination group is out of the actor subtree: " + destinationId);
        }
        return destination;
    }

    private AccessContext resolve(String rawEmail, boolean writeOperation) {
        User actor = requireApprovedActor(rawEmail);
        ModuleRole role = resolveGroupsRole(actor);
        if (role == ModuleRole.NO_ACCESS) {
            throw new GroupAccessUnavailableException(
                    "No role on module '" + DeclaredModule.GROUPS.code() + "'");
        }
        if (writeOperation && role != ModuleRole.ADMIN) {
            throw new GroupAccessDeniedException(
                    "Required role ADMIN on module '" + DeclaredModule.GROUPS.code() + "'");
        }
        if (actor.groupId() == null) {
            throw new GroupAccessUnavailableException("Authenticated user has no group");
        }
        List<Group> visibleGroups = groupRepository.findSubtreeIncludingSelf(actor.groupId());
        Set<Long> visibleIds = visibleGroups.stream()
                .map(Group::id)
                .collect(Collectors.toUnmodifiableSet());
        if (visibleIds.isEmpty() || !visibleIds.contains(actor.groupId())) {
            throw new GroupAccessUnavailableException("Authenticated user group is not accessible");
        }
        return new AccessContext(role, actor.groupId(), visibleGroups, visibleIds);
    }

    private User requireApprovedActor(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new GroupAccessDeniedException("Authenticated email is required");
        }
        String email;
        try {
            email = User.normalizeEmail(rawEmail);
        } catch (InvalidEmailException ex) {
            throw new GroupAccessDeniedException("Authenticated email is not valid");
        }
        User actor = userRepository.findByEmail(email)
                .orElseThrow(() -> new GroupAccessDeniedException("Authenticated user not found"));
        if (actor.status() != UserStatus.APPROVED) {
            throw new GroupAccessDeniedException("Authenticated user is not approved");
        }
        return actor;
    }

    private ModuleRole resolveGroupsRole(User actor) {
        Module groupsModule = moduleRepository
                .findByCode(DeclaredModule.GROUPS.code())
                .orElse(null);
        if (groupsModule == null) {
            return ModuleRole.NO_ACCESS;
        }
        return userModuleRoleRepository.findByUserId(actor.id()).stream()
                .filter(role -> groupsModule.id().equals(role.moduleId()))
                .map(UserModuleRole::role)
                .findFirst()
                .orElse(ModuleRole.NO_ACCESS);
    }

    /**
     * Contexto de acceso resuelto para un actor: rol, grupo propio y subárbol visible.
     */
    public record AccessContext(
            ModuleRole role,
            Long actorGroupId,
            List<Group> visibleGroups,
            Set<Long> visibleIds) {

        public AccessContext {
            visibleGroups = visibleGroups == null ? List.of() : List.copyOf(visibleGroups);
            visibleIds = visibleIds == null ? Set.of() : Set.copyOf(visibleIds);
        }
    }
}
