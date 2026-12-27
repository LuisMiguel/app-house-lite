package com.apphouse.groups.application.service;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.groups.domain.model.CreateGroupCommand;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupCycleException;
import com.apphouse.groups.domain.model.GroupHasChildrenException;
import com.apphouse.groups.domain.model.GroupHasUsersException;
import com.apphouse.groups.domain.model.GroupMoveOutOfScopeException;
import com.apphouse.groups.domain.model.GroupNameDuplicatedException;
import com.apphouse.groups.domain.model.GroupNotFoundException;
import com.apphouse.groups.domain.model.GroupRootProtectedException;
import com.apphouse.groups.domain.model.GroupUserPage;
import com.apphouse.groups.domain.model.GroupUserSummary;
import com.apphouse.groups.domain.model.MoveGroupCommand;
import com.apphouse.groups.domain.model.UpdateGroupCommand;
import com.apphouse.groups.domain.port.in.GroupManagementUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Caso de uso de gestión de grupos. Java puro: el bean se registra en una configuración de
 * infraestructura. La autorización se delega en el motor transversal {@link AuthorizationUseCase}.
 */
public class GroupManagementService implements GroupManagementUseCase {

    private static final int MAX_PAGE_SIZE = 100;

    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final AuthorizationUseCase authorization;
    private final AuditLogRecorder auditLogRecorder;
    private final Clock clock;

    public GroupManagementService(
            GroupRepository groupRepository,
            UserRepository userRepository,
            AuthorizationUseCase authorization,
            AuditLogRecorder auditLogRecorder,
            Clock clock) {
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.authorization = authorization;
        this.auditLogRecorder = auditLogRecorder;
        this.clock = clock;
    }

    @Override
    public Group createGroup(String actorEmail, CreateGroupCommand command) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.GROUPS.code());
        authorization.requireGroupInScope(context, command.parentId());
        Group parent = requireGroup(command.parentId());
        authorization.requireWrite(context);
        if (groupRepository.existsByParentIdAndName(parent.id(), command.name())) {
            throw new GroupNameDuplicatedException(
                    "A sibling group already uses name: " + command.name());
        }
        Group group = new Group(
                null,
                command.name(),
                command.description(),
                parent.id(),
                clock.instant(),
                0);
        Group saved = groupRepository.save(group);
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.GROUP_CREATED,
                AuditEntityTypes.GROUP,
                saved.id(),
                saved.parentId(),
                null,
                values(
                        "name", saved.name(),
                        "description", saved.description(),
                        "parentId", saved.parentId()),
                clock.instant()));
        return saved;
    }

    @Override
    public List<Group> listGroups(String actorEmail) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.GROUPS.code());
        return sortedVisibleGroups(context);
    }

    @Override
    public Group getGroup(String actorEmail, Long groupId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.GROUPS.code());
        authorization.requireGroupInScope(context, groupId);
        return requireGroup(groupId);
    }

    @Override
    public Group updateGroup(String actorEmail, Long groupId, UpdateGroupCommand command) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.GROUPS.code());
        authorization.requireGroupInScope(context, groupId);
        Group target = requireGroup(groupId);
        authorization.requireWrite(context);
        if (groupRepository.existsByParentIdAndNameAndIdNot(
                target.parentId(), command.name(), target.id())) {
            throw new GroupNameDuplicatedException(
                    "A sibling group already uses name: " + command.name());
        }
        Group updated = target.withDetails(
                command.name(), command.description(), command.version());
        Group saved = groupRepository.save(updated);
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.GROUP_UPDATED,
                AuditEntityTypes.GROUP,
                saved.id(),
                saved.parentId(),
                values("name", target.name(), "description", target.description()),
                values("name", saved.name(), "description", saved.description()),
                clock.instant()));
        return saved;
    }

    @Override
    public void deleteGroup(String actorEmail, Long groupId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.GROUPS.code());
        authorization.requireGroupInScope(context, groupId);
        Group target = requireGroup(groupId);
        authorization.requireWrite(context);
        if (target.parentId() == null) {
            throw new GroupRootProtectedException("The root group cannot be deleted");
        }
        if (groupRepository.existsByParentId(target.id())) {
            throw new GroupHasChildrenException(
                    "Group has child groups and cannot be deleted: " + target.id());
        }
        if (userRepository.existsByGroupId(target.id())) {
            throw new GroupHasUsersException(
                    "Group has assigned users and cannot be deleted: " + target.id());
        }
        groupRepository.deleteById(target.id());
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.GROUP_DELETED,
                AuditEntityTypes.GROUP,
                target.id(),
                target.parentId(),
                values(
                        "name", target.name(),
                        "description", target.description(),
                        "parentId", target.parentId()),
                null,
                clock.instant()));
    }

    @Override
    public Group moveGroup(String actorEmail, Long groupId, MoveGroupCommand command) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.GROUPS.code());
        authorization.requireGroupInScope(context, groupId);
        Group target = requireGroup(groupId);
        Long destinationId = command.parentId();
        if (destinationId == null) {
            throw new ScopeViolationException("Destination group is required");
        }
        Group destination = groupRepository.findById(destinationId)
                .orElseThrow(() -> new ScopeViolationException(
                        "Destination group not found: " + destinationId));
        if (!context.scope().containsGroup(destination.id())) {
            throw new GroupMoveOutOfScopeException(
                    "Destination group is out of the actor subtree: " + destinationId);
        }
        authorization.requireWrite(context);
        if (target.parentId() == null) {
            throw new GroupRootProtectedException("The root group cannot be moved");
        }
        Set<Long> subtreeIds = new HashSet<>();
        groupRepository.findSubtreeIncludingSelf(target.id())
                .forEach(group -> subtreeIds.add(group.id()));
        subtreeIds.add(target.id());
        if (subtreeIds.contains(destination.id())) {
            throw new GroupCycleException("A group cannot be moved under its own subtree");
        }
        if (groupRepository.existsByParentIdAndNameAndIdNot(
                destination.id(), target.name(), target.id())) {
            throw new GroupNameDuplicatedException(
                    "A sibling group already uses name: " + target.name());
        }
        Group moved = target.changeParent(destination.id(), subtreeIds, command.version());
        Group saved = groupRepository.save(moved);
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.GROUP_MOVED,
                AuditEntityTypes.GROUP,
                saved.id(),
                saved.parentId(),
                values("parentId", target.parentId()),
                values("parentId", saved.parentId()),
                clock.instant()));
        return saved;
    }

    @Override
    public List<Group> getVisibleSubtree(String actorEmail) {
        AuthorizationContext context = authorizeGroupTree(actorEmail);
        return sortedVisibleGroups(context);
    }

    @Override
    public GroupUserPage listGroupUsers(
            String actorEmail, Long groupId, int page, int size) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.GROUPS.code());
        authorization.requireGroupInScope(context, groupId);
        if (page < 0) {
            throw new IllegalArgumentException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        List<GroupUserSummary> content = userRepository.findByGroupId(groupId, page, size)
                .stream()
                .map(GroupManagementService::toUserSummary)
                .toList();
        long totalElements = userRepository.countByGroupId(groupId);
        int totalPages = (int) ((totalElements + size - 1) / size);
        return new GroupUserPage(content, page, size, totalElements, totalPages);
    }

    private AuthorizationContext authorizeGroupTree(String actorEmail) {
        try {
            return authorization.authorizeModule(
                    actorEmail, DeclaredModule.GROUPS.code());
        } catch (ModuleInaccessibleException ex) {
            try {
                return authorization.authorizeModule(
                        actorEmail, DeclaredModule.USERS.code());
            } catch (ModuleInaccessibleException ignored) {
                throw ex;
            }
        }
    }

    private List<Group> sortedVisibleGroups(AuthorizationContext context) {
        authorization.requireScopeAvailable(context);
        Long actorGroupId = context.actor().groupId();
        return groupRepository.findSubtreeIncludingSelf(actorGroupId).stream()
                .filter(group -> context.scope().containsGroup(group.id()))
                .sorted(Comparator.comparing(Group::id))
                .toList();
    }

    private Group requireGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new GroupNotFoundException("Group not found: " + groupId));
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

    private static GroupUserSummary toUserSummary(User user) {
        return new GroupUserSummary(
                user.id(),
                user.email(),
                user.firstName(),
                user.lastName(),
                user.status().name());
    }
}
