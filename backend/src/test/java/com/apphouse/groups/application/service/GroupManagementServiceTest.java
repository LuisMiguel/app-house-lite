package com.apphouse.groups.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.application.service.AuthorizationService;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.groups.domain.model.CreateGroupCommand;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupCycleException;
import com.apphouse.groups.domain.model.GroupHasChildrenException;
import com.apphouse.groups.domain.model.GroupHasUsersException;
import com.apphouse.groups.domain.model.GroupMoveOutOfScopeException;
import com.apphouse.groups.domain.model.GroupNameDuplicatedException;
import com.apphouse.groups.domain.model.GroupRootProtectedException;
import com.apphouse.groups.domain.model.GroupUserPage;
import com.apphouse.groups.domain.model.MoveGroupCommand;
import com.apphouse.groups.domain.model.UpdateGroupCommand;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.OptimisticLockingFailureException;

class GroupManagementServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Module GROUPS_MODULE =
            new Module(10L, "groups", "Groups", "Groups module", true, 0);
    private static final Module USERS_MODULE =
            new Module(11L, "users", "Users", "Users module", true, 0);
    private static final Group ROOT = group(1L, "Root", null);
    private static final Group SCOPE = group(2L, "Scope", 1L);
    private static final Group CHILD = group(3L, "Child", 2L);
    private static final Group GRANDCHILD = group(4L, "Grandchild", 3L);
    private static final Group LEAF = group(5L, "Leaf", 2L);
    private static final Group OUTSIDE = group(6L, "Outside", 1L);
    private static final List<Group> VISIBLE_SUBTREE =
            List.of(GRANDCHILD, SCOPE, LEAF, CHILD);

    private final GroupRepository groupRepository = mock(GroupRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserModuleRoleRepository userModuleRoleRepository =
            mock(UserModuleRoleRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final AuthorizationUseCase authorization = new AuthorizationService(
            userRepository, moduleRepository, userModuleRoleRepository, groupRepository);
    private final AuditLogRecorder auditLogRecorder = mock(AuditLogRecorder.class);
    private final GroupManagementService service = new GroupManagementService(
            groupRepository,
            userRepository,
            authorization,
            auditLogRecorder,
            CLOCK);

    private final User admin = user(100L, "admin@example.com", UserStatus.APPROVED, 2L);
    private final User reader = user(103L, "reader@example.com", UserStatus.APPROVED, 2L);
    private final User rootAdmin = user(104L, "root@example.com", UserStatus.APPROVED, 1L);

    @Test
    void createGroupUnderVisibleParentUsesClockAndVersionZero() {
        givenAdminScope();
        givenGroup(SCOPE);
        given(groupRepository.existsByParentIdAndName(2L, "New group")).willReturn(false);
        given(groupRepository.save(any(Group.class))).willAnswer(invocation -> {
            Group group = invocation.getArgument(0);
            return new Group(
                    50L, group.name(), group.description(), group.parentId(),
                    group.createdAt(), group.version());
        });

        Group created = service.createGroup(
                " Admin@Example.COM ",
                new CreateGroupCommand("New group", "desc", 2L));

        assertThat(created.id()).isEqualTo(50L);
        assertThat(created.name()).isEqualTo("New group");
        assertThat(created.description()).isEqualTo("desc");
        assertThat(created.parentId()).isEqualTo(2L);
        assertThat(created.createdAt()).isEqualTo(NOW);
        assertThat(created.version()).isZero();
        ArgumentCaptor<Group> captor = ArgumentCaptor.forClass(Group.class);
        verify(groupRepository).save(captor.capture());
        assertThat(captor.getValue().id()).isNull();
        assertThat(captor.getValue().version()).isZero();
        assertThat(captor.getValue().createdAt()).isEqualTo(NOW);
    }

    @Test
    void createGroupRejectsDuplicateSiblingName() {
        givenAdminScope();
        givenGroup(SCOPE);
        given(groupRepository.existsByParentIdAndName(2L, "Duplicate")).willReturn(true);

        assertThatThrownBy(() -> service.createGroup(
                        admin.email(), new CreateGroupCommand("Duplicate", null, 2L)))
                .isInstanceOf(GroupNameDuplicatedException.class);
        verify(groupRepository, never()).save(any());
    }

    @Test
    void createGroupRejectsMissingOrOutsideParentAsNotFound() {
        givenAdminScope();
        givenGroup(OUTSIDE);

        assertThatThrownBy(() -> service.createGroup(
                        admin.email(), new CreateGroupCommand("Orphan", null, 999L)))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.createGroup(
                        admin.email(), new CreateGroupCommand("Outside child", null, 6L)))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.createGroup(
                        admin.email(), new CreateGroupCommand("No parent", null, null)))
                .isInstanceOf(ScopeViolationException.class);
        verify(groupRepository, never()).existsByParentIdAndName(any(), any());
        verify(groupRepository, never()).save(any());
    }

    @Test
    void listGroupsReturnsVisibleSubtreeSortedByIdForReaderAndAdmin() {
        givenActor(reader, ModuleRole.READER, VISIBLE_SUBTREE);

        assertThat(service.listGroups(reader.email()))
                .extracting(Group::id)
                .containsExactly(2L, 3L, 4L, 5L);

        givenActor(admin, ModuleRole.ADMIN, VISIBLE_SUBTREE);

        assertThat(service.listGroups(admin.email()))
                .extracting(Group::id)
                .containsExactly(2L, 3L, 4L, 5L);
    }

    @Test
    void getVisibleSubtreeReturnsVisibleGroupsSortedById() {
        givenActor(reader, ModuleRole.READER, VISIBLE_SUBTREE);

        assertThat(service.getVisibleSubtree(reader.email()))
                .extracting(Group::id)
                .containsExactly(2L, 3L, 4L, 5L);
    }

    @Test
    void getVisibleSubtreeFallsBackToUsersModuleRole() {
        givenUsersOnlyActor(reader, ModuleRole.READER, VISIBLE_SUBTREE);

        assertThat(service.getVisibleSubtree(reader.email()))
                .extracting(Group::id)
                .containsExactly(2L, 3L, 4L, 5L);

        User usersAdmin = user(107L, "users-admin@example.com", UserStatus.APPROVED, 2L);
        givenUsersOnlyActor(usersAdmin, ModuleRole.ADMIN, VISIBLE_SUBTREE);

        assertThat(service.getVisibleSubtree(usersAdmin.email()))
                .extracting(Group::id)
                .containsExactly(2L, 3L, 4L, 5L);
    }

    @Test
    void getVisibleSubtreeRequiresGroupsOrUsersModuleAndOtherOperationsStayGroupsOnly() {
        givenNoModuleRoles(admin, VISIBLE_SUBTREE);

        assertThatThrownBy(() -> service.getVisibleSubtree(admin.email()))
                .isInstanceOf(ModuleInaccessibleException.class);

        User usersAdmin = user(108L, "users-only@example.com", UserStatus.APPROVED, 2L);
        givenUsersOnlyActor(usersAdmin, ModuleRole.ADMIN, VISIBLE_SUBTREE);
        givenGroup(SCOPE);

        assertThatThrownBy(() -> service.listGroups(usersAdmin.email()))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.createGroup(
                        usersAdmin.email(), new CreateGroupCommand("Denied", null, SCOPE.id())))
                .isInstanceOf(ModuleInaccessibleException.class);
        verify(groupRepository, never()).save(any());
    }

    @Test
    void getGroupReturnsVisibleGroup() {
        givenActor(reader, ModuleRole.READER, VISIBLE_SUBTREE);
        givenGroup(CHILD);

        Group group = service.getGroup(reader.email(), 3L);

        assertThat(group).isEqualTo(CHILD);
    }

    @Test
    void getGroupOutsideSubtreeOrMissingReturnsUnavailable() {
        givenActor(reader, ModuleRole.READER, VISIBLE_SUBTREE);
        givenGroup(OUTSIDE);

        assertThatThrownBy(() -> service.getGroup(reader.email(), 6L))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.getGroup(reader.email(), 999L))
                .isInstanceOf(ScopeViolationException.class);
    }

    @Test
    void noAccessRoleRowOrModuleReturnsUnavailable() {
        givenActor(admin, ModuleRole.NO_ACCESS, VISIBLE_SUBTREE);

        assertThatThrownBy(() -> service.listGroups(admin.email()))
                .isInstanceOf(ModuleInaccessibleException.class);

        givenActor(admin, null, VISIBLE_SUBTREE);

        assertThatThrownBy(() -> service.listGroups(admin.email()))
                .isInstanceOf(ModuleInaccessibleException.class);

        given(userRepository.findByEmail(admin.email())).willReturn(Optional.of(admin));
        given(moduleRepository.findByCode("groups")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.listGroups(admin.email()))
                .isInstanceOf(ModuleInaccessibleException.class);
    }

    @Test
    void readerCannotWrite() {
        givenActor(reader, ModuleRole.READER, VISIBLE_SUBTREE);
        givenGroup(SCOPE);
        givenGroup(CHILD);
        givenGroup(GRANDCHILD);

        assertThatThrownBy(() -> service.createGroup(
                        reader.email(), new CreateGroupCommand("New", null, 2L)))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.updateGroup(
                        reader.email(), 3L, new UpdateGroupCommand("New", null, 0)))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.deleteGroup(reader.email(), 4L))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.moveGroup(
                        reader.email(), 4L, new MoveGroupCommand(2L, 0)))
                .isInstanceOf(WriteOperationForbiddenException.class);
        verify(groupRepository, never()).save(any());
        verify(groupRepository, never()).deleteById(any());
        verify(groupRepository, never()).existsByParentIdAndName(any(), any());
    }

    @Test
    void unapprovedOrUnknownOrInvalidActorIsDenied() {
        User pending = user(101L, "pending@example.com", UserStatus.PENDING, 2L);
        given(userRepository.findByEmail(pending.email())).willReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.listGroups(pending.email()))
                .isInstanceOf(AuthenticationRequiredException.class);
        verifyNoInteractions(moduleRepository);

        given(userRepository.findByEmail("ghost@example.com")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.listGroups("ghost@example.com"))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.listGroups("not-an-email"))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.listGroups("  "))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.listGroups(null))
                .isInstanceOf(AuthenticationRequiredException.class);
    }

    @Test
    void approvedActorWithoutGroupOrMissingGroupHasEmptyScope() {
        User noGroup = user(102L, "nogroup@example.com", UserStatus.APPROVED, null);
        given(userRepository.findByEmail(noGroup.email())).willReturn(Optional.of(noGroup));
        given(moduleRepository.findByCode("groups")).willReturn(Optional.of(GROUPS_MODULE));
        given(userModuleRoleRepository.findByUserId(noGroup.id()))
                .willReturn(List.of(new UserModuleRole(
                        noGroup.id(), GROUPS_MODULE.id(), ModuleRole.ADMIN)));

        assertThatThrownBy(() -> service.listGroups(noGroup.email()))
                .isInstanceOf(ScopeViolationException.class);

        User missingGroup = user(105L, "missing@example.com", UserStatus.APPROVED, 77L);
        givenActor(missingGroup, ModuleRole.ADMIN, List.of());

        assertThatThrownBy(() -> service.listGroups(missingGroup.email()))
                .isInstanceOf(ScopeViolationException.class);

        User inconsistentGroup = user(106L, "inconsistent@example.com", UserStatus.APPROVED, 78L);
        givenActor(inconsistentGroup, ModuleRole.ADMIN, List.of(SCOPE));

        assertThatThrownBy(() -> service.listGroups(inconsistentGroup.email()))
                .isInstanceOf(ScopeViolationException.class);
    }

    @Test
    void updateGroupUpdatesNameAndDescriptionWithReceivedVersion() {
        givenAdminScope();
        givenGroup(CHILD);
        given(groupRepository.existsByParentIdAndNameAndIdNot(2L, "Renamed", 3L))
                .willReturn(false);
        given(groupRepository.save(any(Group.class))).willAnswer(invocation -> {
            Group group = invocation.getArgument(0);
            return new Group(
                    group.id(), group.name(), group.description(), group.parentId(),
                    group.createdAt(), group.version() + 1);
        });

        Group updated = service.updateGroup(
                admin.email(), 3L, new UpdateGroupCommand("Renamed", "new desc", 0));

        assertThat(updated.id()).isEqualTo(3L);
        assertThat(updated.name()).isEqualTo("Renamed");
        assertThat(updated.description()).isEqualTo("new desc");
        assertThat(updated.parentId()).isEqualTo(2L);
        assertThat(updated.createdAt()).isEqualTo(NOW);
        assertThat(updated.version()).isEqualTo(1);
        ArgumentCaptor<Group> captor = ArgumentCaptor.forClass(Group.class);
        verify(groupRepository).save(captor.capture());
        assertThat(captor.getValue().parentId()).isEqualTo(2L);
        assertThat(captor.getValue().createdAt()).isEqualTo(NOW);
        assertThat(captor.getValue().version()).isZero();
    }

    @Test
    void updateGroupRejectsDuplicateSiblingName() {
        givenAdminScope();
        givenGroup(CHILD);
        given(groupRepository.existsByParentIdAndNameAndIdNot(2L, "Duplicate", 3L))
                .willReturn(true);

        assertThatThrownBy(() -> service.updateGroup(
                        admin.email(), 3L, new UpdateGroupCommand("Duplicate", null, 0)))
                .isInstanceOf(GroupNameDuplicatedException.class);
        verify(groupRepository, never()).save(any());
    }

    @Test
    void rootGroupCanBeRenamedWhenVisible() {
        givenActor(rootAdmin, ModuleRole.ADMIN, List.of(ROOT, SCOPE, CHILD));
        givenGroup(ROOT);
        given(groupRepository.existsByParentIdAndNameAndIdNot(null, "Renamed root", 1L))
                .willReturn(false);
        given(groupRepository.save(any(Group.class))).willAnswer(invocation -> invocation.getArgument(0));

        Group updated = service.updateGroup(
                rootAdmin.email(), 1L, new UpdateGroupCommand("Renamed root", null, 4));

        assertThat(updated.id()).isEqualTo(1L);
        assertThat(updated.name()).isEqualTo("Renamed root");
        assertThat(updated.parentId()).isNull();
        assertThat(updated.version()).isEqualTo(4);
    }

    @Test
    void updateGroupOutsideSubtreeReturnsUnavailable() {
        givenAdminScope();
        givenGroup(OUTSIDE);

        assertThatThrownBy(() -> service.updateGroup(
                        admin.email(), 6L, new UpdateGroupCommand("Renamed", null, 0)))
                .isInstanceOf(ScopeViolationException.class);
        verify(groupRepository, never()).save(any());
    }

    @Test
    void moveGroupChangesParentAndAppliesReceivedVersion() {
        givenAdminScope();
        givenGroup(GRANDCHILD);
        givenGroup(SCOPE);
        given(groupRepository.findSubtreeIncludingSelf(4L)).willReturn(List.of(GRANDCHILD));
        given(groupRepository.existsByParentIdAndNameAndIdNot(2L, "Grandchild", 4L))
                .willReturn(false);
        given(groupRepository.save(any(Group.class))).willAnswer(invocation -> {
            Group group = invocation.getArgument(0);
            return new Group(
                    group.id(), group.name(), group.description(), group.parentId(),
                    group.createdAt(), group.version() + 1);
        });

        Group moved = service.moveGroup(
                admin.email(), 4L, new MoveGroupCommand(2L, 3));

        assertThat(moved.id()).isEqualTo(4L);
        assertThat(moved.parentId()).isEqualTo(2L);
        assertThat(moved.version()).isEqualTo(4);
        ArgumentCaptor<Group> captor = ArgumentCaptor.forClass(Group.class);
        verify(groupRepository).save(captor.capture());
        assertThat(captor.getValue().version()).isEqualTo(3);
        assertThat(captor.getValue().parentId()).isEqualTo(2L);
    }

    @Test
    void moveGroupToSameParentIsAllowedAsVersionUpdate() {
        givenAdminScope();
        givenGroup(CHILD);
        givenGroup(SCOPE);
        given(groupRepository.findSubtreeIncludingSelf(3L)).willReturn(List.of(CHILD));
        given(groupRepository.existsByParentIdAndNameAndIdNot(2L, "Child", 3L))
                .willReturn(false);
        given(groupRepository.save(any(Group.class))).willAnswer(invocation -> invocation.getArgument(0));

        Group moved = service.moveGroup(
                admin.email(), 3L, new MoveGroupCommand(2L, 0));

        assertThat(moved.parentId()).isEqualTo(2L);
        verify(groupRepository).existsByParentIdAndNameAndIdNot(2L, "Child", 3L);
        verify(groupRepository).save(any(Group.class));
    }

    @Test
    void moveRootGroupIsProtected() {
        givenActor(rootAdmin, ModuleRole.ADMIN, List.of(ROOT, SCOPE));
        givenGroup(ROOT);
        givenGroup(SCOPE);

        assertThatThrownBy(() -> service.moveGroup(
                        rootAdmin.email(), 1L, new MoveGroupCommand(2L, 0)))
                .isInstanceOf(GroupRootProtectedException.class);
        verify(groupRepository, never()).existsByParentIdAndNameAndIdNot(any(), any(), any());
        verify(groupRepository, never()).save(any());
    }

    @Test
    void moveGroupUnderItselfIsRejectedAsCycle() {
        givenAdminScope();
        givenGroup(CHILD);
        given(groupRepository.findSubtreeIncludingSelf(3L))
                .willReturn(List.of(CHILD, GRANDCHILD));

        assertThatThrownBy(() -> service.moveGroup(
                        admin.email(), 3L, new MoveGroupCommand(3L, 0)))
                .isInstanceOf(GroupCycleException.class);
        verify(groupRepository, never()).save(any());
    }

    @Test
    void moveGroupUnderDescendantIsRejectedAsCycle() {
        givenAdminScope();
        givenGroup(SCOPE);
        givenGroup(CHILD);
        given(groupRepository.findSubtreeIncludingSelf(2L))
                .willReturn(List.of(SCOPE, CHILD, GRANDCHILD, LEAF));

        assertThatThrownBy(() -> service.moveGroup(
                        admin.email(), 2L, new MoveGroupCommand(3L, 0)))
                .isInstanceOf(GroupCycleException.class);
        verify(groupRepository, never()).save(any());
    }

    @Test
    void moveGroupDestinationMissingReturnsNotFound() {
        givenAdminScope();
        givenGroup(CHILD);
        given(groupRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.moveGroup(
                        admin.email(), 3L, new MoveGroupCommand(999L, 0)))
                .isInstanceOf(ScopeViolationException.class);
        verify(groupRepository, never()).save(any());
    }

    @Test
    void moveGroupDestinationOutsideSubtreeReturnsOutOfScope() {
        givenAdminScope();
        givenGroup(CHILD);
        givenGroup(OUTSIDE);

        assertThatThrownBy(() -> service.moveGroup(
                        admin.email(), 3L, new MoveGroupCommand(6L, 0)))
                .isInstanceOf(GroupMoveOutOfScopeException.class);
        verify(groupRepository, never()).save(any());
    }

    @Test
    void moveGroupRejectsNullDestination() {
        givenAdminScope();
        givenGroup(CHILD);

        assertThatThrownBy(() -> service.moveGroup(
                        admin.email(), 3L, new MoveGroupCommand(null, 0)))
                .isInstanceOf(ScopeViolationException.class);
        verify(groupRepository, never()).save(any());
    }

    @Test
    void moveGroupRejectsDuplicateNameAtDestination() {
        givenAdminScope();
        givenGroup(GRANDCHILD);
        givenGroup(SCOPE);
        given(groupRepository.findSubtreeIncludingSelf(4L)).willReturn(List.of(GRANDCHILD));
        given(groupRepository.existsByParentIdAndNameAndIdNot(2L, "Grandchild", 4L))
                .willReturn(true);

        assertThatThrownBy(() -> service.moveGroup(
                        admin.email(), 4L, new MoveGroupCommand(2L, 0)))
                .isInstanceOf(GroupNameDuplicatedException.class);
        verify(groupRepository, never()).save(any());
    }

    @Test
    void moveGroupPropagatesOptimisticLockConflictToCaller() {
        givenAdminScope();
        givenGroup(CHILD);
        givenGroup(SCOPE);
        given(groupRepository.findSubtreeIncludingSelf(3L)).willReturn(List.of(CHILD));
        given(groupRepository.existsByParentIdAndNameAndIdNot(2L, "Child", 3L))
                .willReturn(false);
        given(groupRepository.save(any(Group.class)))
                .willThrow(new OptimisticLockingFailureException("stale"));

        assertThatThrownBy(() -> service.moveGroup(
                        admin.email(), 3L, new MoveGroupCommand(2L, 5)))
                .isInstanceOf(OptimisticLockingFailureException.class);
        ArgumentCaptor<Group> captor = ArgumentCaptor.forClass(Group.class);
        verify(groupRepository).save(captor.capture());
        assertThat(captor.getValue().version()).isEqualTo(5);
    }

    @Test
    void deleteGroupRemovesEmptyLeaf() {
        givenAdminScope();
        givenGroup(LEAF);
        given(groupRepository.existsByParentId(5L)).willReturn(false);
        given(userRepository.existsByGroupId(5L)).willReturn(false);

        service.deleteGroup(admin.email(), 5L);

        verify(groupRepository).deleteById(5L);
    }

    @Test
    void deleteRootGroupIsProtected() {
        givenActor(rootAdmin, ModuleRole.ADMIN, List.of(ROOT, SCOPE));
        givenGroup(ROOT);

        assertThatThrownBy(() -> service.deleteGroup(rootAdmin.email(), 1L))
                .isInstanceOf(GroupRootProtectedException.class);
        verify(groupRepository, never()).deleteById(any());
    }

    @Test
    void deleteGroupWithChildrenIsRejected() {
        givenAdminScope();
        givenGroup(CHILD);
        given(groupRepository.existsByParentId(3L)).willReturn(true);

        assertThatThrownBy(() -> service.deleteGroup(admin.email(), 3L))
                .isInstanceOf(GroupHasChildrenException.class);
        verify(userRepository, never()).existsByGroupId(any());
        verify(groupRepository, never()).deleteById(any());
    }

    @Test
    void deleteGroupWithUsersIsRejected() {
        givenAdminScope();
        givenGroup(LEAF);
        given(groupRepository.existsByParentId(5L)).willReturn(false);
        given(userRepository.existsByGroupId(5L)).willReturn(true);

        assertThatThrownBy(() -> service.deleteGroup(admin.email(), 5L))
                .isInstanceOf(GroupHasUsersException.class);
        verify(groupRepository, never()).deleteById(any());
    }

    @Test
    void deleteGroupOutsideSubtreeReturnsUnavailable() {
        givenAdminScope();
        givenGroup(OUTSIDE);

        assertThatThrownBy(() -> service.deleteGroup(admin.email(), 6L))
                .isInstanceOf(ScopeViolationException.class);
        verify(groupRepository, never()).deleteById(any());
    }

    @Test
    void listGroupUsersReturnsMappedPageWithPaginationMetadata() {
        givenActor(reader, ModuleRole.READER, VISIBLE_SUBTREE);
        givenGroup(CHILD);
        User first = user(200L, "first@example.com", UserStatus.APPROVED, 3L, "First", "User");
        User second = user(201L, "second@example.com", UserStatus.PENDING, 3L, "Second", "User");
        given(userRepository.findByGroupId(3L, 0, 2)).willReturn(List.of(first, second));
        given(userRepository.countByGroupId(3L)).willReturn(3L);

        GroupUserPage page = service.listGroupUsers(reader.email(), 3L, 0, 2);

        assertThat(page.content()).hasSize(2);
        assertThat(page.content().getFirst().id()).isEqualTo(200L);
        assertThat(page.content().getFirst().email()).isEqualTo("first@example.com");
        assertThat(page.content().getFirst().firstName()).isEqualTo("First");
        assertThat(page.content().getFirst().lastName()).isEqualTo("User");
        assertThat(page.content().getFirst().status()).isEqualTo("APPROVED");
        assertThat(page.content().get(1).status()).isEqualTo("PENDING");
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(3L);
        assertThat(page.totalPages()).isEqualTo(2);
    }

    @Test
    void listGroupUsersWithNoUsersReturnsZeroPages() {
        givenAdminScope();
        givenGroup(CHILD);
        given(userRepository.findByGroupId(3L, 5, 20)).willReturn(List.of());
        given(userRepository.countByGroupId(3L)).willReturn(0L);

        GroupUserPage page = service.listGroupUsers(admin.email(), 3L, 5, 20);

        assertThat(page.content()).isEmpty();
        assertThat(page.page()).isEqualTo(5);
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.totalElements()).isZero();
        assertThat(page.totalPages()).isZero();
    }

    @Test
    void listGroupUsersValidatesPaginationBounds() {
        givenAdminScope();
        givenGroup(CHILD);

        assertThatThrownBy(() -> service.listGroupUsers(admin.email(), 3L, -1, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listGroupUsers(admin.email(), 3L, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listGroupUsers(admin.email(), 3L, 0, 101))
                .isInstanceOf(IllegalArgumentException.class);
        verify(userRepository, never()).findByGroupId(any(), any(Integer.class), any(Integer.class));
    }

    @Test
    void listGroupUsersChecksVisibilityBeforePaginationValidation() {
        givenAdminScope();
        givenGroup(OUTSIDE);

        assertThatThrownBy(() -> service.listGroupUsers(admin.email(), 6L, -1, 0))
                .isInstanceOf(ScopeViolationException.class);
    }

    @Test
    void recordsAuditEventForGroupCreation() {
        givenAdminScope();
        givenGroup(SCOPE);
        given(groupRepository.existsByParentIdAndName(2L, "Audited")).willReturn(false);
        given(groupRepository.save(any(Group.class))).willAnswer(invocation -> {
            Group group = invocation.getArgument(0);
            return new Group(
                    91L, group.name(), group.description(), group.parentId(),
                    group.createdAt(), group.version());
        });

        service.createGroup(admin.email(),
                new CreateGroupCommand("Audited", "desc", SCOPE.id()));

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditLogRecorder).record(captor.capture());
        AuditEvent event = captor.getValue();
        assertThat(event.actorId()).isEqualTo(admin.id());
        assertThat(event.action()).isEqualTo(AuditActions.GROUP_CREATED);
        assertThat(event.entityType()).isEqualTo(AuditEntityTypes.GROUP);
        assertThat(event.entityId()).isEqualTo(91L);
        assertThat(event.groupId()).isEqualTo(SCOPE.id());
        assertThat(event.previousValue()).isNull();
        assertThat(event.newValue())
                .containsEntry("name", "Audited")
                .containsEntry("description", "desc")
                .containsEntry("parentId", SCOPE.id());
    }

    @Test
    void auditRecorderFailureDoesNotAlterGroupOperation() {
        givenAdminScope();
        givenGroup(SCOPE);
        given(groupRepository.existsByParentIdAndName(2L, "Resilient")).willReturn(false);
        given(groupRepository.save(any(Group.class))).willAnswer(invocation -> {
            Group group = invocation.getArgument(0);
            return new Group(
                    92L, group.name(), group.description(), group.parentId(),
                    group.createdAt(), group.version());
        });
        org.mockito.Mockito.doThrow(new RuntimeException("audit down"))
                .when(auditLogRecorder).record(any());

        Group created = service.createGroup(admin.email(),
                new CreateGroupCommand("Resilient", null, SCOPE.id()));

        assertThat(created.id()).isEqualTo(92L);
        verify(auditLogRecorder).record(any());
    }

    private void givenAdminScope() {
        givenActor(admin, ModuleRole.ADMIN, VISIBLE_SUBTREE);
    }

    private void givenActor(User actor, ModuleRole role, List<Group> visibleGroups) {
        given(userRepository.findByEmail(actor.email())).willReturn(Optional.of(actor));
        given(moduleRepository.findByCode("groups")).willReturn(Optional.of(GROUPS_MODULE));
        List<UserModuleRole> roles = role == null
                ? List.of()
                : List.of(new UserModuleRole(actor.id(), GROUPS_MODULE.id(), role));
        given(userModuleRoleRepository.findByUserId(actor.id())).willReturn(roles);
        if (actor.groupId() != null) {
            given(groupRepository.findSubtreeIncludingSelf(actor.groupId()))
                    .willReturn(visibleGroups);
        }
    }

    private void givenUsersOnlyActor(
            User actor, ModuleRole role, List<Group> visibleGroups) {
        given(userRepository.findByEmail(actor.email())).willReturn(Optional.of(actor));
        given(moduleRepository.findByCode("groups")).willReturn(Optional.of(GROUPS_MODULE));
        given(moduleRepository.findByCode("users")).willReturn(Optional.of(USERS_MODULE));
        given(userModuleRoleRepository.findByUserId(actor.id()))
                .willReturn(List.of(new UserModuleRole(
                        actor.id(), USERS_MODULE.id(), role)));
        if (actor.groupId() != null) {
            given(groupRepository.findSubtreeIncludingSelf(actor.groupId()))
                    .willReturn(visibleGroups);
        }
    }

    private void givenNoModuleRoles(User actor, List<Group> visibleGroups) {
        given(userRepository.findByEmail(actor.email())).willReturn(Optional.of(actor));
        given(moduleRepository.findByCode("groups")).willReturn(Optional.of(GROUPS_MODULE));
        given(moduleRepository.findByCode("users")).willReturn(Optional.of(USERS_MODULE));
        given(userModuleRoleRepository.findByUserId(actor.id())).willReturn(List.of());
        if (actor.groupId() != null) {
            given(groupRepository.findSubtreeIncludingSelf(actor.groupId()))
                    .willReturn(visibleGroups);
        }
    }

    private void givenGroup(Group group) {
        given(groupRepository.findById(group.id())).willReturn(Optional.of(group));
    }

    private static Group group(Long id, String name, Long parentId) {
        return new Group(id, name, "desc " + name, parentId, NOW, 0);
    }

    private static User user(
            Long id, String email, UserStatus status, Long groupId) {
        return user(id, email, status, groupId, "Test", "User");
    }

    private static User user(
            Long id, String email, UserStatus status, Long groupId,
            String firstName, String lastName) {
        return new User(
                id,
                email,
                firstName,
                lastName,
                status,
                groupId,
                NOW,
                status == UserStatus.APPROVED ? NOW : null,
                null,
                0);
    }
}
