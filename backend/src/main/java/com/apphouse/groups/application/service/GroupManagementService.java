package com.apphouse.groups.application.service;

import com.apphouse.groups.domain.model.CreateGroupCommand;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupCycleException;
import com.apphouse.groups.domain.model.GroupHasChildrenException;
import com.apphouse.groups.domain.model.GroupHasUsersException;
import com.apphouse.groups.domain.model.GroupNameDuplicatedException;
import com.apphouse.groups.domain.model.GroupRootProtectedException;
import com.apphouse.groups.domain.model.GroupUserPage;
import com.apphouse.groups.domain.model.GroupUserSummary;
import com.apphouse.groups.domain.model.MoveGroupCommand;
import com.apphouse.groups.domain.model.UpdateGroupCommand;
import com.apphouse.groups.domain.port.in.GroupManagementUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Caso de uso de gestión de grupos. Java puro: el bean se registra en una configuración de
 * infraestructura. La autorización provisional se delega en {@link GroupAccessResolver}.
 */
public class GroupManagementService implements GroupManagementUseCase {

    private static final int MAX_PAGE_SIZE = 100;

    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final GroupAccessResolver accessResolver;
    private final Clock clock;

    public GroupManagementService(
            GroupRepository groupRepository,
            UserRepository userRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            ModuleRepository moduleRepository,
            Clock clock) {
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.accessResolver = new GroupAccessResolver(
                groupRepository, userRepository, userModuleRoleRepository, moduleRepository);
        this.clock = clock;
    }

    @Override
    public Group createGroup(String actorEmail, CreateGroupCommand command) {
        GroupAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        Group parent = accessResolver.requireVisible(context, command.parentId());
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
        return groupRepository.save(group);
    }

    @Override
    public List<Group> listGroups(String actorEmail) {
        return sortedVisibleGroups(accessResolver.resolveRead(actorEmail));
    }

    @Override
    public Group getGroup(String actorEmail, Long groupId) {
        GroupAccessResolver.AccessContext context = accessResolver.resolveRead(actorEmail);
        return accessResolver.requireVisible(context, groupId);
    }

    @Override
    public Group updateGroup(String actorEmail, Long groupId, UpdateGroupCommand command) {
        GroupAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        Group target = accessResolver.requireVisible(context, groupId);
        if (groupRepository.existsByParentIdAndNameAndIdNot(
                target.parentId(), command.name(), target.id())) {
            throw new GroupNameDuplicatedException(
                    "A sibling group already uses name: " + command.name());
        }
        Group updated = target.withDetails(
                command.name(), command.description(), command.version());
        return groupRepository.save(updated);
    }

    @Override
    public void deleteGroup(String actorEmail, Long groupId) {
        GroupAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        Group target = accessResolver.requireVisible(context, groupId);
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
    }

    @Override
    public Group moveGroup(String actorEmail, Long groupId, MoveGroupCommand command) {
        GroupAccessResolver.AccessContext context = accessResolver.resolveWrite(actorEmail);
        Group target = accessResolver.requireVisible(context, groupId);
        if (target.parentId() == null) {
            throw new GroupRootProtectedException("The root group cannot be moved");
        }
        Group destination = accessResolver.requireMoveDestination(context, command.parentId());
        Set<Long> subtreeIds = new HashSet<>();
        groupRepository.findSubtreeIncludingSelf(target.id()).forEach(group -> subtreeIds.add(group.id()));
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
        return groupRepository.save(moved);
    }

    @Override
    public List<Group> getVisibleSubtree(String actorEmail) {
        return sortedVisibleGroups(accessResolver.resolveRead(actorEmail));
    }

    @Override
    public GroupUserPage listGroupUsers(
            String actorEmail, Long groupId, int page, int size) {
        GroupAccessResolver.AccessContext context = accessResolver.resolveRead(actorEmail);
        Group target = accessResolver.requireVisible(context, groupId);
        if (page < 0) {
            throw new IllegalArgumentException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        List<GroupUserSummary> content = userRepository.findByGroupId(target.id(), page, size)
                .stream()
                .map(GroupManagementService::toUserSummary)
                .toList();
        long totalElements = userRepository.countByGroupId(target.id());
        int totalPages = (int) ((totalElements + size - 1) / size);
        return new GroupUserPage(content, page, size, totalElements, totalPages);
    }

    private static List<Group> sortedVisibleGroups(GroupAccessResolver.AccessContext context) {
        return context.visibleGroups().stream()
                .sorted(Comparator.comparing(Group::id))
                .toList();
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
