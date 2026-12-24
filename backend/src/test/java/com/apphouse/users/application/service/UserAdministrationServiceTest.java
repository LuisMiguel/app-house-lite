package com.apphouse.users.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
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
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserNotificationPort;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.OptimisticLockingFailureException;

class UserAdministrationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Module USERS_MODULE =
            new Module(10L, "users", "Users", "Users module", true, 0);
    private static final Module GROUPS_MODULE =
            new Module(11L, "groups", "Groups", "Groups module", true, 1);
    private static final Module MODULES_MODULE =
            new Module(12L, "modules", "Modules", "Modules module", true, 2);
    private static final Module INACTIVE_MODULE =
            new Module(13L, "reports", "Reports", "Reports module", false, 3);
    private static final Group ROOT = group(1L, "Root", null);
    private static final Group SCOPE = group(2L, "Scope", 1L);
    private static final Group CHILD = group(3L, "Child", 2L);
    private static final Group OUTSIDE = group(4L, "Outside", 1L);
    private static final User ADMIN = user(100L, "admin@example.com", UserStatus.APPROVED, SCOPE.id());
    private static final User READER =
            user(101L, "reader@example.com", UserStatus.APPROVED, SCOPE.id());
    private static final User TARGET =
            user(200L, "target@example.com", UserStatus.APPROVED, CHILD.id());

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserModuleRoleRepository roleRepository = mock(UserModuleRoleRepository.class);
    private final GroupRepository groupRepository = mock(GroupRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final UserNotificationPort notificationPort = mock(UserNotificationPort.class);
    private final UserAccessResolver accessResolver = mock(UserAccessResolver.class);
    private final UserAdministrationService service = new UserAdministrationService(
            userRepository,
            roleRepository,
            groupRepository,
            moduleRepository,
            notificationPort,
            accessResolver,
            CLOCK);

    @BeforeEach
    void setUp() {
        given(moduleRepository.findAll()).willReturn(List.of(
                USERS_MODULE, GROUPS_MODULE, MODULES_MODULE, INACTIVE_MODULE));
        given(userRepository.save(any(User.class))).willAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            return new User(
                    saved.id(),
                    saved.email(),
                    saved.firstName(),
                    saved.lastName(),
                    saved.status(),
                    saved.groupId(),
                    saved.createdAt(),
                    saved.approvedAt(),
                    saved.lastAccessAt(),
                    saved.version() + 1);
        });
        given(moduleRepository.findByCode("users")).willReturn(Optional.of(USERS_MODULE));
        given(moduleRepository.findByCode("groups")).willReturn(Optional.of(GROUPS_MODULE));
        given(moduleRepository.findByCode("modules")).willReturn(Optional.of(MODULES_MODULE));
        given(moduleRepository.findByCode("reports")).willReturn(Optional.of(INACTIVE_MODULE));
        given(moduleRepository.findByCode("unknown")).willReturn(Optional.empty());
    }

    @Test
    void listUsersValidatesPaginationBeforeAccess() {
        assertThatThrownBy(() -> service.listUsers(
                        ADMIN.email(), null, null, -1, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listUsers(
                        ADMIN.email(), null, null, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listUsers(
                        ADMIN.email(), null, null, 0, 101))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(accessResolver, userRepository);
    }

    @Test
    void listUsersFiltersByStatusAndVisibleGroupAndPaginates() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveRead(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleGroup(context, CHILD.id())).willReturn(CHILD);
        UserQuery expected = new UserQuery(
                UserStatus.APPROVED, Set.of(ROOT.id(), SCOPE.id(), CHILD.id()), false, CHILD.id());
        given(userRepository.findVisible(expected, 1, 2)).willReturn(List.of(TARGET));
        given(userRepository.countVisible(expected)).willReturn(3L);

        UserPage page = service.listUsers(
                ADMIN.email(), UserStatus.APPROVED, CHILD.id(), 1, 2);

        assertThat(page.content()).containsExactly(TARGET);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(3L);
        assertThat(page.totalPages()).isEqualTo(2);
    }

    @Test
    void listUsersWithoutGroupFilterDoesNotRequireVisibleGroupAndComputesEmptyPage() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.READER, true);
        given(accessResolver.resolveRead(ADMIN.email())).willReturn(context);
        UserQuery expected = new UserQuery(
                null, Set.of(ROOT.id(), SCOPE.id(), CHILD.id()), true, null);
        given(userRepository.findVisible(expected, 0, 20)).willReturn(List.of());
        given(userRepository.countVisible(expected)).willReturn(0L);

        UserPage page = service.listUsers(ADMIN.email(), null, null, 0, 20);

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
        assertThat(page.totalPages()).isZero();
        verify(accessResolver, never()).requireVisibleGroup(any(), any());
    }

    @Test
    void getUserReturnsDetailWithActiveModulesSortedAndRoles() {
        UserAccessResolver.AccessContext context = context(READER, ModuleRole.READER, false);
        given(accessResolver.resolveRead(READER.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        given(roleRepository.findByUserId(TARGET.id())).willReturn(List.of(
                new UserModuleRole(TARGET.id(), USERS_MODULE.id(), ModuleRole.ADMIN),
                new UserModuleRole(TARGET.id(), GROUPS_MODULE.id(), ModuleRole.READER),
                new UserModuleRole(TARGET.id(), MODULES_MODULE.id(), ModuleRole.NO_ACCESS),
                new UserModuleRole(TARGET.id(), INACTIVE_MODULE.id(), ModuleRole.ADMIN)));

        UserDetail detail = service.getUser(READER.email(), TARGET.id());

        assertThat(detail.user()).isEqualTo(TARGET);
        assertThat(detail.modules()).containsExactly(
                new UserModuleEntry("groups", "Groups", ModuleRole.READER),
                new UserModuleEntry("modules", "Modules", ModuleRole.NO_ACCESS),
                new UserModuleEntry("users", "Users", ModuleRole.ADMIN));
    }

    @Test
    void getUserForPendingOrRejectedReturnsAllNoAccessWithoutReadingRoles() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveRead(ADMIN.email())).willReturn(context);
        User pending = user(300L, "pending@example.com", UserStatus.PENDING, null);
        User rejected = user(301L, "rejected@example.com", UserStatus.REJECTED, null);
        given(accessResolver.requireVisibleUser(context, pending.id())).willReturn(pending);
        given(accessResolver.requireVisibleUser(context, rejected.id())).willReturn(rejected);

        UserDetail pendingDetail = service.getUser(ADMIN.email(), pending.id());
        UserDetail rejectedDetail = service.getUser(ADMIN.email(), rejected.id());

        assertThat(pendingDetail.modules()).allMatch(
                entry -> entry.role() == ModuleRole.NO_ACCESS);
        assertThat(rejectedDetail.modules()).allMatch(
                entry -> entry.role() == ModuleRole.NO_ACCESS);
        assertThat(pendingDetail.modules()).hasSize(3);
        verify(roleRepository, never()).findByUserId(pending.id());
        verify(roleRepository, never()).findByUserId(rejected.id());
    }

    @Test
    void pendingCountCountsPendingUsersVisibleForActor() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.READER, true);
        given(accessResolver.resolveRead(ADMIN.email())).willReturn(context);
        UserQuery expected = new UserQuery(
                UserStatus.PENDING, Set.of(ROOT.id(), SCOPE.id(), CHILD.id()), true, null);
        given(userRepository.countVisible(expected)).willReturn(4L);

        assertThat(service.pendingCount(ADMIN.email())).isEqualTo(4L);
    }

    @Test
    void updateUserPatchesOnlyProvidedFieldsWithExpectedVersion() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);

        UserDetail firstOnly = service.updateUser(
                ADMIN.email(), TARGET.id(), new UpdateUserCommand("Janet", null, 0));
        UserDetail lastOnly = service.updateUser(
                ADMIN.email(), TARGET.id(), new UpdateUserCommand(null, "Smith", 0));

        assertThat(firstOnly.user().firstName()).isEqualTo("Janet");
        assertThat(firstOnly.user().lastName()).isEqualTo("Original");
        assertThat(firstOnly.user().version()).isEqualTo(1);
        assertThat(lastOnly.user().firstName()).isEqualTo("Original");
        assertThat(lastOnly.user().lastName()).isEqualTo("Smith");
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(User::version).containsExactly(0, 0);
    }

    @Test
    void updateUserValidatesCommandFields() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        List<UpdateUserCommand> invalid = List.of(
                new UpdateUserCommand("A", "B", null),
                new UpdateUserCommand("A", "B", -1),
                new UpdateUserCommand(null, null, 0),
                new UpdateUserCommand(" ", "B", 0),
                new UpdateUserCommand("A", " ", 0),
                new UpdateUserCommand("x".repeat(121), "B", 0),
                new UpdateUserCommand("A", "x".repeat(201), 0));

        for (UpdateUserCommand command : invalid) {
            assertThatThrownBy(() -> service.updateUser(
                            ADMIN.email(), TARGET.id(), command))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> service.updateUser(ADMIN.email(), TARGET.id(), null))
                .isInstanceOf(IllegalArgumentException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateUserPropagatesOptimisticLockConflict() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        given(userRepository.save(any(User.class)))
                .willThrow(new OptimisticLockingFailureException("stale"));

        assertThatThrownBy(() -> service.updateUser(
                        ADMIN.email(), TARGET.id(), new UpdateUserCommand("Janet", null, 0)))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void changeGroupChangesApprovedAndDisabledUsersWithinVisibleGroup() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        given(accessResolver.requireVisibleGroup(context, SCOPE.id())).willReturn(SCOPE);
        User disabled = user(205L, "disabled@example.com", UserStatus.DISABLED, CHILD.id());
        given(accessResolver.requireVisibleUser(context, disabled.id())).willReturn(disabled);

        UserDetail changed = service.changeGroup(
                ADMIN.email(), TARGET.id(), SCOPE.id(), 0);
        UserDetail changedDisabled = service.changeGroup(
                ADMIN.email(), disabled.id(), SCOPE.id(), 0);

        assertThat(changed.user().groupId()).isEqualTo(SCOPE.id());
        assertThat(changed.user().version()).isEqualTo(1);
        assertThat(changedDisabled.user().status()).isEqualTo(UserStatus.DISABLED);
        assertThat(changedDisabled.user().groupId()).isEqualTo(SCOPE.id());
    }

    @Test
    void changeGroupRejectsStateVersionGroupAndVisibilityErrors() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        User pending = user(300L, "pending@example.com", UserStatus.PENDING, null);
        given(accessResolver.requireVisibleUser(context, pending.id())).willReturn(pending);
        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        given(accessResolver.requireVisibleGroup(context, OUTSIDE.id()))
                .willThrow(new UserAccessUnavailableException("outside"));

        assertThatThrownBy(() -> service.changeGroup(
                        ADMIN.email(), pending.id(), ROOT.id(), 0))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> service.changeGroup(
                        ADMIN.email(), TARGET.id(), null, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.changeGroup(
                        ADMIN.email(), TARGET.id(), SCOPE.id(), -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.changeGroup(
                        ADMIN.email(), TARGET.id(), OUTSIDE.id(), 0))
                .isInstanceOf(UserAccessUnavailableException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void changeModuleRoleUpsertsNonNoAccessAndDeletesNoAccess() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        given(roleRepository.findByUserId(ADMIN.id())).willReturn(List.of(
                new UserModuleRole(ADMIN.id(), USERS_MODULE.id(), ModuleRole.ADMIN),
                new UserModuleRole(ADMIN.id(), GROUPS_MODULE.id(), ModuleRole.ADMIN)));
        given(roleRepository.findByUserId(TARGET.id())).willReturn(List.of());

        UserDetail updated = service.changeModuleRole(
                ADMIN.email(), TARGET.id(), "groups", ModuleRole.READER);
        UserDetail removed = service.changeModuleRole(
                ADMIN.email(), TARGET.id(), "groups", ModuleRole.NO_ACCESS);

        assertThat(updated.modules()).extracting(UserModuleEntry::role)
                .containsOnly(ModuleRole.NO_ACCESS);
        assertThat(removed.user()).isEqualTo(TARGET);
        verify(roleRepository).upsert(
                new UserModuleRole(TARGET.id(), GROUPS_MODULE.id(), ModuleRole.READER));
        verify(roleRepository).deleteByUserIdAndModuleId(TARGET.id(), GROUPS_MODULE.id());
    }

    @Test
    void changeModuleRoleValidatesRoleModuleStateAndTopeAndProtections() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);

        assertThatThrownBy(() -> service.changeModuleRole(
                        ADMIN.email(), TARGET.id(), "groups", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.changeModuleRole(
                        ADMIN.email(), TARGET.id(), "unknown", ModuleRole.READER))
                .isInstanceOf(UserAccessUnavailableException.class);
        assertThatThrownBy(() -> service.changeModuleRole(
                        ADMIN.email(), TARGET.id(), "reports", ModuleRole.READER))
                .isInstanceOf(UserAccessUnavailableException.class);

        UserAccessResolver.AccessContext rootContext = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(rootContext);
        User pending = user(300L, "pending@example.com", UserStatus.PENDING, null);
        given(accessResolver.requireVisibleUser(rootContext, pending.id())).willReturn(pending);
        assertThatThrownBy(() -> service.changeModuleRole(
                        ADMIN.email(), pending.id(), "users", ModuleRole.READER))
                .isInstanceOf(InvalidStateTransitionException.class);

        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(roleRepository.findByUserId(ADMIN.id())).willReturn(List.of(
                new UserModuleRole(ADMIN.id(), USERS_MODULE.id(), ModuleRole.ADMIN),
                new UserModuleRole(ADMIN.id(), GROUPS_MODULE.id(), ModuleRole.READER)));
        given(roleRepository.findByUserId(TARGET.id())).willReturn(List.of(
                new UserModuleRole(TARGET.id(), GROUPS_MODULE.id(), ModuleRole.ADMIN)));

        assertThatThrownBy(() -> service.changeModuleRole(
                        ADMIN.email(), TARGET.id(), "groups", ModuleRole.READER))
                .isInstanceOf(RoleExceedsOwnException.class);
        assertThatThrownBy(() -> service.changeModuleRole(
                        ADMIN.email(), TARGET.id(), "modules", ModuleRole.ADMIN))
                .isInstanceOf(RoleExceedsOwnException.class);
    }

    @Test
    void changeModuleRoleProtectsOwnUsersRoleAndLastAdmin() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, ADMIN.id())).willReturn(ADMIN);
        given(roleRepository.findByUserId(ADMIN.id())).willReturn(List.of(
                new UserModuleRole(ADMIN.id(), USERS_MODULE.id(), ModuleRole.ADMIN)));

        assertThatThrownBy(() -> service.changeModuleRole(
                        ADMIN.email(), ADMIN.id(), "users", ModuleRole.READER))
                .isInstanceOf(SelfRoleReductionForbiddenException.class);

        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        given(roleRepository.findByUserId(ADMIN.id())).willReturn(List.of(
                new UserModuleRole(ADMIN.id(), USERS_MODULE.id(), ModuleRole.ADMIN)));
        given(roleRepository.findByUserId(TARGET.id())).willReturn(List.of(
                new UserModuleRole(TARGET.id(), USERS_MODULE.id(), ModuleRole.ADMIN)));
        given(roleRepository.existsApprovedAdminForModuleExcluding("users", TARGET.id()))
                .willReturn(false);

        assertThatThrownBy(() -> service.changeModuleRole(
                        ADMIN.email(), TARGET.id(), "users", ModuleRole.READER))
                .isInstanceOf(LastAdminProtectedException.class);
        verify(roleRepository, never()).upsert(any());
        verify(roleRepository, never()).deleteByUserIdAndModuleId(any(), any());
    }

    @Test
    void approveUserAssignsGroupAndRolesAndNotifies() {
        User pending = user(200L, "target@example.com", UserStatus.PENDING, null);
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, pending.id())).willReturn(pending);
        given(accessResolver.requireVisibleGroup(context, CHILD.id())).willReturn(CHILD);
        given(roleRepository.findByUserId(ADMIN.id())).willReturn(List.of(
                new UserModuleRole(ADMIN.id(), USERS_MODULE.id(), ModuleRole.ADMIN),
                new UserModuleRole(ADMIN.id(), GROUPS_MODULE.id(), ModuleRole.ADMIN)));
        given(roleRepository.findByUserId(pending.id())).willReturn(List.of());
        Map<String, ModuleRole> modules = new LinkedHashMap<>();
        modules.put("users", ModuleRole.ADMIN);
        modules.put("groups", ModuleRole.READER);
        modules.put("modules", ModuleRole.NO_ACCESS);

        UserDetail detail = service.approveUser(
                ADMIN.email(), pending.id(), CHILD.id(), modules);

        assertThat(detail.user().status()).isEqualTo(UserStatus.APPROVED);
        assertThat(detail.user().groupId()).isEqualTo(CHILD.id());
        assertThat(detail.user().approvedAt()).isEqualTo(NOW);
        assertThat(detail.user().version()).isEqualTo(1);
        assertThat(detail.modules()).allMatch(entry -> entry.role() == ModuleRole.NO_ACCESS);
        verify(roleRepository).deleteByUserId(pending.id());
        verify(roleRepository).upsert(
                new UserModuleRole(pending.id(), USERS_MODULE.id(), ModuleRole.ADMIN));
        verify(roleRepository).upsert(
                new UserModuleRole(pending.id(), GROUPS_MODULE.id(), ModuleRole.READER));
        verify(roleRepository, times(2)).upsert(any());
        verify(notificationPort).sendApprovalNotice(
                argThatUser(user -> user.status() == UserStatus.APPROVED
                        && user.approvedAt().equals(NOW)));
    }

    @Test
    void approveUserWithoutModulesClearsRolesAndNotifies() {
        User pending = user(201L, "target2@example.com", UserStatus.PENDING, null);
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, pending.id())).willReturn(pending);
        given(accessResolver.requireVisibleGroup(context, CHILD.id())).willReturn(CHILD);
        given(roleRepository.findByUserId(pending.id())).willReturn(List.of());

        UserDetail detail = service.approveUser(
                ADMIN.email(), pending.id(), CHILD.id(), null);

        assertThat(detail.user().status()).isEqualTo(UserStatus.APPROVED);
        verify(roleRepository).deleteByUserId(pending.id());
        verify(roleRepository, never()).upsert(any());
        verify(notificationPort).sendApprovalNotice(any(User.class));
    }

    @Test
    void approveUserRejectsInvalidGroupStateModulesAndTope() {
        User pending = user(202L, "target3@example.com", UserStatus.PENDING, null);
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, pending.id())).willReturn(pending);

        assertThatThrownBy(() -> service.approveUser(
                        ADMIN.email(), pending.id(), null, null))
                .isInstanceOf(IllegalArgumentException.class);
        given(accessResolver.requireVisibleGroup(context, CHILD.id()))
                .willThrow(new UserAccessUnavailableException("Group not visible"));
        assertThatThrownBy(() -> service.approveUser(
                        ADMIN.email(), pending.id(), CHILD.id(), null))
                .isInstanceOf(UserAccessUnavailableException.class);

        org.mockito.Mockito.doReturn(CHILD).when(accessResolver)
                .requireVisibleGroup(context, CHILD.id());
        Map<String, ModuleRole> nullValue = new HashMap<>();
        nullValue.put("users", null);
        assertThatThrownBy(() -> service.approveUser(
                        ADMIN.email(), pending.id(), CHILD.id(), nullValue))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.approveUser(
                        ADMIN.email(), pending.id(), CHILD.id(),
                        Map.of("unknown", ModuleRole.READER)))
                .isInstanceOf(UserAccessUnavailableException.class);
        assertThatThrownBy(() -> service.approveUser(
                        ADMIN.email(), pending.id(), CHILD.id(),
                        Map.of("reports", ModuleRole.READER)))
                .isInstanceOf(UserAccessUnavailableException.class);

        given(roleRepository.findByUserId(ADMIN.id())).willReturn(List.of(
                new UserModuleRole(ADMIN.id(), USERS_MODULE.id(), ModuleRole.READER)));
        assertThatThrownBy(() -> service.approveUser(
                        ADMIN.email(), pending.id(), CHILD.id(),
                        Map.of("users", ModuleRole.ADMIN)))
                .isInstanceOf(RoleExceedsOwnException.class);

        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        assertThatThrownBy(() -> service.approveUser(
                        ADMIN.email(), TARGET.id(), CHILD.id(), null))
                .isInstanceOf(InvalidStateTransitionException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void approveUserSwallowsNotificationFailure() {
        User pending = user(203L, "target4@example.com", UserStatus.PENDING, null);
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, pending.id())).willReturn(pending);
        given(accessResolver.requireVisibleGroup(context, CHILD.id())).willReturn(CHILD);
        given(roleRepository.findByUserId(pending.id())).willReturn(List.of());
        org.mockito.Mockito.doThrow(new RuntimeException("smtp down"))
                .when(notificationPort).sendApprovalNotice(any(User.class));

        UserDetail detail = service.approveUser(
                ADMIN.email(), pending.id(), CHILD.id(), null);

        assertThat(detail.user().status()).isEqualTo(UserStatus.APPROVED);
        verify(userRepository).save(any(User.class));
    }

    @Test
    void rejectUserClearsGroupAndRolesAndRejectsOtherStates() {
        User pending = user(204L, "pending2@example.com", UserStatus.PENDING, null);
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, pending.id())).willReturn(pending);
        given(roleRepository.findByUserId(pending.id())).willReturn(List.of());

        UserDetail rejected = service.rejectUser(ADMIN.email(), pending.id());

        assertThat(rejected.user().status()).isEqualTo(UserStatus.REJECTED);
        assertThat(rejected.user().groupId()).isNull();
        assertThat(rejected.user().approvedAt()).isNull();
        verify(roleRepository).deleteByUserId(pending.id());
        verifyNoInteractions(notificationPort);

        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        assertThatThrownBy(() -> service.rejectUser(ADMIN.email(), TARGET.id()))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void reopenUserClearsRolesAndNotifiesRootAdmins() {
        User rejected = user(206L, "rejected@example.com", UserStatus.REJECTED, null);
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, rejected.id())).willReturn(rejected);
        given(groupRepository.findRoot()).willReturn(Optional.of(ROOT));
        given(userRepository.findApprovedAdminsForModuleInGroup("users", ROOT.id()))
                .willReturn(List.of(ADMIN));
        given(roleRepository.findByUserId(rejected.id())).willReturn(List.of());

        UserDetail reopened = service.reopenUser(ADMIN.email(), rejected.id());

        assertThat(reopened.user().status()).isEqualTo(UserStatus.PENDING);
        assertThat(reopened.user().groupId()).isNull();
        assertThat(reopened.user().approvedAt()).isNull();
        verify(roleRepository).deleteByUserId(rejected.id());
        verify(notificationPort).sendPendingUserNotice(
                argThatUser(user -> user.status() == UserStatus.PENDING),
                eq(List.of(ADMIN)));

        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        assertThatThrownBy(() -> service.reopenUser(ADMIN.email(), TARGET.id()))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void reopenUserSkipsNoticeWithoutRootOrAdmins() {
        User rejected = user(207L, "rejected2@example.com", UserStatus.REJECTED, null);
        User rejected2 = user(208L, "rejected3@example.com", UserStatus.REJECTED, null);
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, rejected.id())).willReturn(rejected);
        given(accessResolver.requireVisibleUser(context, rejected2.id())).willReturn(rejected2);
        given(roleRepository.findByUserId(any())).willReturn(List.of());
        given(groupRepository.findRoot())
                .willReturn(Optional.empty())
                .willReturn(Optional.of(ROOT));
        given(userRepository.findApprovedAdminsForModuleInGroup("users", ROOT.id()))
                .willReturn(List.of());

        service.reopenUser(ADMIN.email(), rejected.id());
        service.reopenUser(ADMIN.email(), rejected2.id());

        verifyNoInteractions(notificationPort);
    }

    @Test
    void reopenUserSwallowsResolutionAndNotificationFailures() {
        User rejected = user(209L, "rejected4@example.com", UserStatus.REJECTED, null);
        User rejected2 = user(210L, "rejected5@example.com", UserStatus.REJECTED, null);
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, rejected.id())).willReturn(rejected);
        given(accessResolver.requireVisibleUser(context, rejected2.id())).willReturn(rejected2);
        given(roleRepository.findByUserId(any())).willReturn(List.of());
        given(groupRepository.findRoot())
                .willThrow(new RuntimeException("db down"))
                .willReturn(Optional.of(ROOT));
        given(userRepository.findApprovedAdminsForModuleInGroup("users", ROOT.id()))
                .willReturn(List.of(ADMIN));
        org.mockito.Mockito.doThrow(new RuntimeException("smtp down"))
                .when(notificationPort).sendPendingUserNotice(any(), any());

        assertThat(service.reopenUser(ADMIN.email(), rejected.id()).user().status())
                .isEqualTo(UserStatus.PENDING);
        assertThat(service.reopenUser(ADMIN.email(), rejected2.id()).user().status())
                .isEqualTo(UserStatus.PENDING);
    }

    @Test
    void disableUserDisablesNonSelfAndProtectsSelfAndLastAdmin() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        given(roleRepository.findByUserId(TARGET.id())).willReturn(List.of());

        UserDetail disabled = service.disableUser(ADMIN.email(), TARGET.id());

        assertThat(disabled.user().status()).isEqualTo(UserStatus.DISABLED);
        assertThat(disabled.user().groupId()).isEqualTo(TARGET.groupId());
        assertThat(disabled.user().approvedAt()).isEqualTo(TARGET.approvedAt());

        given(accessResolver.requireVisibleUser(context, ADMIN.id())).willReturn(ADMIN);
        given(roleRepository.findByUserId(ADMIN.id())).willReturn(List.of(
                new UserModuleRole(ADMIN.id(), USERS_MODULE.id(), ModuleRole.ADMIN)));
        assertThatThrownBy(() -> service.disableUser(ADMIN.email(), ADMIN.id()))
                .isInstanceOf(SelfDisableForbiddenException.class);

        User otherAdmin = user(211L, "other-admin@example.com",
                UserStatus.APPROVED, SCOPE.id());
        given(accessResolver.requireVisibleUser(context, otherAdmin.id()))
                .willReturn(otherAdmin);
        given(roleRepository.findByUserId(otherAdmin.id())).willReturn(List.of(
                new UserModuleRole(otherAdmin.id(), USERS_MODULE.id(), ModuleRole.ADMIN)));
        given(roleRepository.existsApprovedAdminForModuleExcluding("users", otherAdmin.id()))
                .willReturn(false);
        assertThatThrownBy(() -> service.disableUser(ADMIN.email(), otherAdmin.id()))
                .isInstanceOf(LastAdminProtectedException.class);

        User pending = user(212L, "pending@example.com", UserStatus.PENDING, null);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(
                context(ADMIN, ModuleRole.ADMIN, true));
        given(accessResolver.requireVisibleUser(any(), eq(pending.id())))
                .willReturn(pending);
        assertThatThrownBy(() -> service.disableUser(ADMIN.email(), pending.id()))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void enableUserEnablesDisabledAndRejectsOtherStates() {
        User disabled = user(213L, "disabled@example.com", UserStatus.DISABLED, CHILD.id());
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveWrite(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, disabled.id())).willReturn(disabled);
        given(roleRepository.findByUserId(disabled.id())).willReturn(List.of());

        UserDetail enabled = service.enableUser(ADMIN.email(), disabled.id());

        assertThat(enabled.user().status()).isEqualTo(UserStatus.APPROVED);
        assertThat(enabled.user().groupId()).isEqualTo(CHILD.id());
        assertThat(enabled.user().approvedAt()).isEqualTo(disabled.approvedAt());

        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        assertThatThrownBy(() -> service.enableUser(ADMIN.email(), TARGET.id()))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void detailNormalizesNullModulesAndRejectsNullUser() {
        UserAccessResolver.AccessContext context = context(ADMIN, ModuleRole.ADMIN, false);
        given(accessResolver.resolveRead(ADMIN.email())).willReturn(context);
        given(accessResolver.requireVisibleUser(context, TARGET.id())).willReturn(TARGET);
        given(roleRepository.findByUserId(TARGET.id())).willReturn(List.of());

        UserDetail detail = service.getUser(ADMIN.email(), TARGET.id());

        assertThat(detail.modules()).hasSize(3);

        UserAccessResolver.AccessContext rootContext = context(ADMIN, ModuleRole.ADMIN, true);
        given(accessResolver.resolveRead(ADMIN.email())).willReturn(rootContext);
        User pending = user(214L, "pending-detail@example.com", UserStatus.PENDING, null);
        given(accessResolver.requireVisibleUser(rootContext, pending.id())).willReturn(pending);
        assertThat(service.getUser(ADMIN.email(), pending.id()).modules()).hasSize(3);
    }

    private static User argThatUser(java.util.function.Predicate<User> predicate) {
        return org.mockito.ArgumentMatchers.<User>argThat(user -> predicate.test(user));
    }

    private static UserAccessResolver.AccessContext context(
            User actor, ModuleRole role, boolean includesRoot) {
        return new UserAccessResolver.AccessContext(
                actor,
                role,
                List.of(ROOT, SCOPE, CHILD),
                Set.of(ROOT.id(), SCOPE.id(), CHILD.id()),
                includesRoot);
    }

    private static Group group(Long id, String name, Long parentId) {
        return new Group(id, name, "desc " + name, parentId, NOW, 0);
    }

    private static User user(Long id, String email, UserStatus status, Long groupId) {
        return new User(id, email, "Original", "Original", status, groupId, NOW,
                status == UserStatus.APPROVED || status == UserStatus.DISABLED ? NOW : null,
                null, 0);
    }
}
