package com.apphouse.users.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserAccessDeniedException;
import com.apphouse.users.domain.model.UserAccessUnavailableException;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserNotFoundException;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UserAccessResolverTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final Module USERS_MODULE =
            new Module(10L, "users", "Users", "Users module", true, 0);
    private static final Group ROOT = group(1L, "Root", null);
    private static final Group SCOPE = group(2L, "Scope", 1L);
    private static final Group CHILD = group(3L, "Child", 2L);
    private static final Group OUTSIDE = group(4L, "Outside", 1L);
    private static final List<Group> SCOPE_SUBTREE = List.of(SCOPE, CHILD);
    private static final List<Group> ROOT_SUBTREE = List.of(ROOT, SCOPE, CHILD, OUTSIDE);

    private static final User ADMIN = user(
            100L, "admin@example.com", UserStatus.APPROVED, SCOPE.id());
    private static final User READER = user(
            101L, "reader@example.com", UserStatus.APPROVED, SCOPE.id());
    private static final User NO_ACCESS = user(
            102L, "noaccess@example.com", UserStatus.APPROVED, SCOPE.id());
    private static final User NO_ROLE = user(
            103L, "norole@example.com", UserStatus.APPROVED, SCOPE.id());
    private static final User PENDING = user(
            104L, "pending@example.com", UserStatus.PENDING, SCOPE.id());
    private static final User NO_GROUP = user(
            105L, "nogroup@example.com", UserStatus.APPROVED, null);
    private static final User ROOT_ADMIN = user(
            106L, "root@example.com", UserStatus.APPROVED, ROOT.id());

    private final GroupRepository groupRepository = mock(GroupRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserModuleRoleRepository roleRepository = mock(UserModuleRoleRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final UserAccessResolver resolver = new UserAccessResolver(
            groupRepository, userRepository, roleRepository, moduleRepository);

    @Test
    void resolveReadAllowsReaderAndAdminAndResolvesSubtree() {
        givenActor(ADMIN, ModuleRole.ADMIN, SCOPE_SUBTREE);
        givenActor(READER, ModuleRole.READER, SCOPE_SUBTREE);

        UserAccessResolver.AccessContext adminContext = resolver.resolveRead(" Admin@Example.COM ");
        UserAccessResolver.AccessContext readerContext = resolver.resolveRead("reader@example.com");

        assertThat(adminContext.actor().id()).isEqualTo(ADMIN.id());
        assertThat(adminContext.role()).isEqualTo(ModuleRole.ADMIN);
        assertThat(adminContext.visibleIds()).containsExactlyInAnyOrder(SCOPE.id(), CHILD.id());
        assertThat(adminContext.visibleGroups()).containsExactly(SCOPE, CHILD);
        assertThat(adminContext.includesRoot()).isFalse();
        assertThat(readerContext.role()).isEqualTo(ModuleRole.READER);
        assertThat(readerContext.includesRoot()).isFalse();
    }

    @Test
    void resolveReadForRootActorIncludesUsersWithoutGroup() {
        givenActor(ROOT_ADMIN, ModuleRole.ADMIN, ROOT_SUBTREE);

        UserAccessResolver.AccessContext context = resolver.resolveRead(ROOT_ADMIN.email());

        assertThat(context.includesRoot()).isTrue();
        assertThat(context.visibleIds())
                .containsExactlyInAnyOrder(ROOT.id(), SCOPE.id(), CHILD.id(), OUTSIDE.id());
    }

    @Test
    void resolveRejectsBlankInvalidUnknownAndNotApprovedActors() {
        assertThatThrownBy(() -> resolver.resolveRead(null))
                .isInstanceOf(UserAccessDeniedException.class);
        assertThatThrownBy(() -> resolver.resolveRead("  "))
                .isInstanceOf(UserAccessDeniedException.class);
        assertThatThrownBy(() -> resolver.resolveRead("not-an-email"))
                .isInstanceOf(UserAccessDeniedException.class);
        given(userRepository.findByEmail("missing@example.com")).willReturn(Optional.empty());
        assertThatThrownBy(() -> resolver.resolveRead("missing@example.com"))
                .isInstanceOf(UserAccessDeniedException.class);
        givenActor(PENDING, ModuleRole.ADMIN, SCOPE_SUBTREE);
        assertThatThrownBy(() -> resolver.resolveRead(PENDING.email()))
                .isInstanceOf(UserAccessDeniedException.class);
        verify(moduleRepository, never()).findByCode("users");
        verifyNoInteractions(groupRepository);
    }

    @Test
    void resolveRejectsMissingModuleAndMissingOrNoAccessRole() {
        givenActor(NO_ACCESS, ModuleRole.NO_ACCESS, SCOPE_SUBTREE);
        assertThatThrownBy(() -> resolver.resolveRead(NO_ACCESS.email()))
                .isInstanceOf(UserAccessUnavailableException.class);

        givenActor(NO_ROLE, null, SCOPE_SUBTREE);
        assertThatThrownBy(() -> resolver.resolveRead(NO_ROLE.email()))
                .isInstanceOf(UserAccessUnavailableException.class);

        User other = user(107L, "other@example.com", UserStatus.APPROVED, SCOPE.id());
        given(userRepository.findByEmail(other.email())).willReturn(Optional.of(other));
        given(moduleRepository.findByCode("users")).willReturn(Optional.empty());
        assertThatThrownBy(() -> resolver.resolveRead(other.email()))
                .isInstanceOf(UserAccessUnavailableException.class);
        verify(roleRepository, never()).findByUserId(other.id());
    }

    @Test
    void resolveWriteRequiresAdmin() {
        givenActor(ADMIN, ModuleRole.ADMIN, SCOPE_SUBTREE);
        givenActor(READER, ModuleRole.READER, SCOPE_SUBTREE);

        assertThat(resolver.resolveWrite(ADMIN.email()).role()).isEqualTo(ModuleRole.ADMIN);
        assertThatThrownBy(() -> resolver.resolveWrite(READER.email()))
                .isInstanceOf(UserAccessDeniedException.class);
    }

    @Test
    void resolveRejectsActorWithoutGroupOrWithUnusableSubtree() {
        givenActor(NO_GROUP, ModuleRole.ADMIN, List.of());
        assertThatThrownBy(() -> resolver.resolveRead(NO_GROUP.email()))
                .isInstanceOf(UserAccessUnavailableException.class);
        verify(groupRepository, never()).findSubtreeIncludingSelf(null);

        givenActor(ADMIN, ModuleRole.ADMIN, List.of());
        assertThatThrownBy(() -> resolver.resolveRead(ADMIN.email()))
                .isInstanceOf(UserAccessUnavailableException.class);

        givenActor(ADMIN, ModuleRole.ADMIN, List.of(CHILD));
        assertThatThrownBy(() -> resolver.resolveRead(ADMIN.email()))
                .isInstanceOf(UserAccessUnavailableException.class);
    }

    @Test
    void requireVisibleGroupChecksExistenceAndSubtree() {
        givenActor(ADMIN, ModuleRole.ADMIN, SCOPE_SUBTREE);
        given(groupRepository.findById(SCOPE.id())).willReturn(Optional.of(SCOPE));
        given(groupRepository.findById(CHILD.id())).willReturn(Optional.of(CHILD));
        given(groupRepository.findById(OUTSIDE.id())).willReturn(Optional.of(OUTSIDE));
        given(groupRepository.findById(999L)).willReturn(Optional.empty());
        UserAccessResolver.AccessContext context = resolver.resolveRead(ADMIN.email());

        assertThat(resolver.requireVisibleGroup(context, SCOPE.id())).isEqualTo(SCOPE);
        assertThat(resolver.requireVisibleGroup(context, CHILD.id())).isEqualTo(CHILD);
        assertThatThrownBy(() -> resolver.requireVisibleGroup(context, OUTSIDE.id()))
                .isInstanceOf(UserAccessUnavailableException.class);
        assertThatThrownBy(() -> resolver.requireVisibleGroup(context, 999L))
                .isInstanceOf(UserAccessUnavailableException.class);
        assertThatThrownBy(() -> resolver.requireVisibleGroup(context, null))
                .isInstanceOf(UserAccessUnavailableException.class);
    }

    @Test
    void requireVisibleUserChecksExistenceGroupAndRootScopeForUsersWithoutGroup() {
        User inChild = user(200L, "child@example.com", UserStatus.APPROVED, CHILD.id());
        User outside = user(201L, "outside@example.com", UserStatus.APPROVED, OUTSIDE.id());
        User withoutGroup = user(202L, "nogroup-target@example.com", UserStatus.PENDING, null);
        given(userRepository.findById(inChild.id())).willReturn(Optional.of(inChild));
        given(userRepository.findById(outside.id())).willReturn(Optional.of(outside));
        given(userRepository.findById(withoutGroup.id())).willReturn(Optional.of(withoutGroup));
        given(userRepository.findById(999L)).willReturn(Optional.empty());
        givenActor(ADMIN, ModuleRole.ADMIN, SCOPE_SUBTREE);
        givenActor(ROOT_ADMIN, ModuleRole.ADMIN, ROOT_SUBTREE);
        UserAccessResolver.AccessContext scopeContext = resolver.resolveRead(ADMIN.email());
        UserAccessResolver.AccessContext rootContext = resolver.resolveRead(ROOT_ADMIN.email());

        assertThat(resolver.requireVisibleUser(scopeContext, inChild.id())).isEqualTo(inChild);
        assertThatThrownBy(() -> resolver.requireVisibleUser(scopeContext, outside.id()))
                .isInstanceOf(UserAccessUnavailableException.class);
        assertThatThrownBy(() -> resolver.requireVisibleUser(scopeContext, withoutGroup.id()))
                .isInstanceOf(UserAccessUnavailableException.class);
        assertThat(resolver.requireVisibleUser(rootContext, withoutGroup.id()))
                .isEqualTo(withoutGroup);
        assertThatThrownBy(() -> resolver.requireVisibleUser(scopeContext, 999L))
                .isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> resolver.requireVisibleUser(scopeContext, null))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void accessContextNormalizesNullCollections() {
        UserAccessResolver.AccessContext context = new UserAccessResolver.AccessContext(
                ADMIN, ModuleRole.ADMIN, null, null, false);

        assertThat(context.visibleGroups()).isEmpty();
        assertThat(context.visibleIds()).isEmpty();
    }

    private void givenActor(User actor, ModuleRole role, List<Group> subtree) {
        given(userRepository.findByEmail(actor.email())).willReturn(Optional.of(actor));
        given(moduleRepository.findByCode("users")).willReturn(Optional.of(USERS_MODULE));
        given(groupRepository.findRoot()).willReturn(Optional.of(ROOT));
        if (role == null) {
            given(roleRepository.findByUserId(actor.id())).willReturn(List.of());
        } else {
            given(roleRepository.findByUserId(actor.id())).willReturn(List.of(
                    new UserModuleRole(actor.id(), USERS_MODULE.id(), role)));
        }
        if (actor.groupId() != null) {
            given(groupRepository.findSubtreeIncludingSelf(actor.groupId())).willReturn(subtree);
        }
    }

    private static Group group(Long id, String name, Long parentId) {
        return new Group(id, name, "desc " + name, parentId, NOW, 0);
    }

    private static User user(Long id, String email, UserStatus status, Long groupId) {
        return new User(id, email, "Test", "User", status, groupId, NOW,
                status == UserStatus.APPROVED ? NOW : null, null, 0);
    }
}
