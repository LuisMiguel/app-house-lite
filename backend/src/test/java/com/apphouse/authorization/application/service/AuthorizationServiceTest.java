package com.apphouse.authorization.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ModulePolicy;
import com.apphouse.authorization.domain.model.ScopeType;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthorizationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    private static final Module USERS = new Module(10L, "users", "Users", "Users", true, 0);
    private static final Module GROUPS = new Module(11L, "groups", "Groups", "Groups", true, 1);
    private static final Module MODULES =
            new Module(12L, "modules", "Modules", "Modules", true, 2);
    private static final Module ACCESS_LOGS =
            new Module(13L, "access-logs", "Access logs", "Logs", true, 3);
    private static final Module INACTIVE =
            new Module(14L, "inactive", "Inactive", "Inactive", false, 4);

    private static final Group ROOT = group(1L, "root", null);
    private static final Group TEAM = group(2L, "team", 1L);
    private static final Group CHILD = group(3L, "child", 2L);
    private static final Group GRANDCHILD = group(4L, "grandchild", 3L);
    private static final Group SIBLING = group(5L, "sibling", 1L);

    private static final User TEAM_ADMIN =
            user(100L, "team.admin@example.com", UserStatus.APPROVED, TEAM.id());
    private static final User TEAM_READER =
            user(101L, "team.reader@example.com", UserStatus.APPROVED, TEAM.id());
    private static final User TEAM_NO_ACCESS =
            user(102L, "team.noaccess@example.com", UserStatus.APPROVED, TEAM.id());
    private static final User TEAM_NO_ROLE =
            user(103L, "team.norole@example.com", UserStatus.APPROVED, TEAM.id());
    private static final User CHILD_ADMIN =
            user(104L, "child.admin@example.com", UserStatus.APPROVED, CHILD.id());
    private static final User ROOT_ADMIN =
            user(105L, "root.admin@example.com", UserStatus.APPROVED, ROOT.id());
    private static final User NO_GROUP_ADMIN =
            user(106L, "nogroup.admin@example.com", UserStatus.APPROVED, null);
    private static final User MISSING_GROUP_ADMIN =
            user(107L, "missing.admin@example.com", UserStatus.APPROVED, 999L);

    private final UserRepository userRepository = mock(UserRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final UserModuleRoleRepository roleRepository =
            mock(UserModuleRoleRepository.class);
    private final GroupRepository groupRepository = mock(GroupRepository.class);
    private final Map<Long, Module> modules = new LinkedHashMap<>();
    private final Map<Long, Group> groups = new LinkedHashMap<>();
    private final Map<Long, List<Group>> subtrees = new LinkedHashMap<>();
    private final List<UserModuleRole> persistedRoles = new ArrayList<>();
    private final AuthorizationService service = new AuthorizationService(
            userRepository, moduleRepository, roleRepository, groupRepository);

    @BeforeEach
    void setUp() {
        modules.put(USERS.id(), USERS);
        modules.put(GROUPS.id(), GROUPS);
        modules.put(MODULES.id(), MODULES);
        modules.put(ACCESS_LOGS.id(), ACCESS_LOGS);
        modules.put(INACTIVE.id(), INACTIVE);
        given(moduleRepository.findByCode(any()))
                .willAnswer(invocation -> modules.values().stream()
                        .filter(module -> module.code().equals(invocation.getArgument(0)))
                        .findFirst());

        groups.put(ROOT.id(), ROOT);
        groups.put(TEAM.id(), TEAM);
        groups.put(CHILD.id(), CHILD);
        groups.put(GRANDCHILD.id(), GRANDCHILD);
        groups.put(SIBLING.id(), SIBLING);
        subtrees.put(ROOT.id(), List.of(ROOT, TEAM, CHILD, GRANDCHILD, SIBLING));
        subtrees.put(TEAM.id(), List.of(TEAM, CHILD, GRANDCHILD));
        subtrees.put(CHILD.id(), List.of(CHILD, GRANDCHILD));
        subtrees.put(GRANDCHILD.id(), List.of(GRANDCHILD));
        subtrees.put(SIBLING.id(), List.of(SIBLING));

        given(groupRepository.findRoot()).willReturn(Optional.of(ROOT));
        given(groupRepository.findById(any()))
                .willAnswer(invocation -> Optional.ofNullable(groups.get(invocation.getArgument(0))));
        given(groupRepository.findSubtreeIncludingSelf(any()))
                .willAnswer(invocation -> subtrees.getOrDefault(
                        invocation.getArgument(0), List.of()));

        givenActor(TEAM_ADMIN, Map.of(USERS.id(), ModuleRole.ADMIN));
        givenActor(TEAM_READER, Map.of(USERS.id(), ModuleRole.READER));
        givenActor(TEAM_NO_ACCESS, Map.of(USERS.id(), ModuleRole.NO_ACCESS));
        givenActor(TEAM_NO_ROLE, Map.of());
        givenActor(CHILD_ADMIN, Map.of(USERS.id(), ModuleRole.ADMIN));
        givenActor(ROOT_ADMIN, Map.of(USERS.id(), ModuleRole.ADMIN));
        givenActor(NO_GROUP_ADMIN, Map.of(USERS.id(), ModuleRole.ADMIN));
        givenActor(MISSING_GROUP_ADMIN, Map.of(USERS.id(), ModuleRole.ADMIN));
        givenRole(ROOT_ADMIN, MODULES.id(), ModuleRole.ADMIN);
    }

    @Test
    void authenticateRejectsInvalidMissingAndNonApprovedUsers() {
        given(userRepository.findByEmail("missing@example.com")).willReturn(Optional.empty());
        for (UserStatus status : List.of(
                UserStatus.PENDING, UserStatus.REJECTED, UserStatus.DISABLED)) {
            User actor = user(200L + status.ordinal(), status.name().toLowerCase()
                    + "@example.com", status, TEAM.id());
            given(userRepository.findByEmail(actor.email())).willReturn(Optional.of(actor));
        }

        assertThatThrownBy(() -> service.authenticate(null))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.authenticate("  "))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.authenticate("not-an-email"))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.authenticate("missing@example.com"))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.authenticate("pending@example.com"))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.authenticate("rejected@example.com"))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.authenticate("disabled@example.com"))
                .isInstanceOf(AuthenticationRequiredException.class);
        verifyNoInteractions(moduleRepository);
    }

    @Test
    void authenticateReturnsApprovedActorWithEmptyGlobalScopeAndNormalizesEmail() {
        AuthorizationContext context = service.authenticate(" Team.Reader@Example.COM ");

        assertThat(context.actor()).isEqualTo(TEAM_READER);
        assertThat(context.role()).isEqualTo(ModuleRole.NO_ACCESS);
        assertThat(context.scopeType()).isEqualTo(ScopeType.GLOBAL);
        assertThat(context.scope()).isEqualTo(AccessScope.empty());
        assertThat(context.scope().visibleGroupIds()).isEmpty();
        assertThat(context.scope().includesRoot()).isFalse();
    }

    @Test
    void authorizeModuleRejectsMissingInactiveNoAccessAndMissingRoleRow() {
        assertThatThrownBy(() -> service.authorizeModule(TEAM_READER.email(), "unknown"))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.authorizeModule(TEAM_READER.email(), INACTIVE.code()))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.authorizeModule(TEAM_NO_ACCESS.email(), USERS.code()))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.authorizeModule(TEAM_NO_ROLE.email(), USERS.code()))
                .isInstanceOf(ModuleInaccessibleException.class);

        given(userRepository.findByEmail(TEAM_READER.email()))
                .willReturn(Optional.of(TEAM_READER));
        assertThatThrownBy(() -> service.authorizeModule("missing@example.com", USERS.code()))
                .isInstanceOf(AuthenticationRequiredException.class);
    }

    @Test
    void policyIsGlobalOnlyForModulesAndSubtreeForUsersGroupsAndAccessLogs() {
        ModulePolicy policy = new ModulePolicy();

        assertThat(policy.scopeTypeFor("modules")).isEqualTo(ScopeType.GLOBAL);
        assertThat(policy.scopeTypeFor("users")).isEqualTo(ScopeType.GROUP_SUBTREE);
        assertThat(policy.scopeTypeFor("groups")).isEqualTo(ScopeType.GROUP_SUBTREE);
        assertThat(policy.scopeTypeFor("access-logs")).isEqualTo(ScopeType.GROUP_SUBTREE);
        assertThat(policy.scopeTypeFor("future-module")).isEqualTo(ScopeType.GROUP_SUBTREE);
        assertThat(policy.allows(
                com.apphouse.authorization.domain.model.ModuleOperation.READ, ModuleRole.READER))
                .isTrue();
        assertThat(policy.allows(
                com.apphouse.authorization.domain.model.ModuleOperation.READ, ModuleRole.ADMIN))
                .isTrue();
        assertThat(policy.allows(
                com.apphouse.authorization.domain.model.ModuleOperation.WRITE, ModuleRole.READER))
                .isFalse();
        assertThat(policy.allows(
                com.apphouse.authorization.domain.model.ModuleOperation.WRITE, ModuleRole.ADMIN))
                .isTrue();
        assertThat(policy.allows(
                com.apphouse.authorization.domain.model.ModuleOperation.READ, null)).isFalse();
        assertThat(policy.allows(null, ModuleRole.ADMIN)).isFalse();

        givenRole(ROOT_ADMIN, MODULES.id(), ModuleRole.READER);
        AuthorizationContext modulesContext =
                service.authorizeModule(ROOT_ADMIN.email(), MODULES.code());
        assertThat(modulesContext.scopeType()).isEqualTo(ScopeType.GLOBAL);
        assertThat(modulesContext.scope()).isEqualTo(AccessScope.empty());
        assertThat(modulesContext.role()).isEqualTo(ModuleRole.READER);

        AuthorizationContext usersContext =
                service.authorizeModule(TEAM_READER.email(), USERS.code());
        assertThat(usersContext.scopeType()).isEqualTo(ScopeType.GROUP_SUBTREE);
        assertThat(usersContext.scope().visibleGroupIds())
                .containsExactlyInAnyOrder(TEAM.id(), CHILD.id(), GRANDCHILD.id());

        givenRole(TEAM_ADMIN, ACCESS_LOGS.id(), ModuleRole.ADMIN);
        AuthorizationContext logsContext =
                service.authorizeModule(TEAM_ADMIN.email(), ACCESS_LOGS.code());
        assertThat(logsContext.scopeType()).isEqualTo(ScopeType.GROUP_SUBTREE);
        assertThat(logsContext.role()).isEqualTo(ModuleRole.ADMIN);
        assertThat(logsContext.scope().visibleGroupIds())
                .containsExactlyInAnyOrder(TEAM.id(), CHILD.id(), GRANDCHILD.id());
    }

    @Test
    void resolvesThreeLevelTreeAndRootInclusionFromEveryActorGroup() {
        AuthorizationContext team = service.authorizeModule(TEAM_READER.email(), USERS.code());
        assertThat(team.scope().visibleGroupIds())
                .containsExactlyInAnyOrder(TEAM.id(), CHILD.id(), GRANDCHILD.id());
        assertThat(team.scope().includesRoot()).isFalse();
        assertThat(team.scope().containsGroup(ROOT.id())).isFalse();
        assertThat(team.scope().containsGroup(SIBLING.id())).isFalse();

        AuthorizationContext child = service.authorizeModule(CHILD_ADMIN.email(), USERS.code());
        assertThat(child.scope().visibleGroupIds())
                .containsExactlyInAnyOrder(CHILD.id(), GRANDCHILD.id());
        assertThat(child.scope().includesRoot()).isFalse();

        AuthorizationContext root = service.authorizeModule(ROOT_ADMIN.email(), USERS.code());
        assertThat(root.scope().visibleGroupIds()).containsExactlyInAnyOrder(
                ROOT.id(), TEAM.id(), CHILD.id(), GRANDCHILD.id(), SIBLING.id());
        assertThat(root.scope().includesRoot()).isTrue();

        AuthorizationContext noGroup = service.authorizeModule(NO_GROUP_ADMIN.email(), USERS.code());
        assertThat(noGroup.scope()).isEqualTo(AccessScope.empty());

        AuthorizationContext missingGroup =
                service.authorizeModule(MISSING_GROUP_ADMIN.email(), USERS.code());
        assertThat(missingGroup.scope()).isEqualTo(AccessScope.empty());
    }

    @Test
    void readerCanReadButCannotWriteWhileAdminCanWrite() {
        AuthorizationContext reader = service.authorizeModule(TEAM_READER.email(), USERS.code());
        service.requireScopeAvailable(reader);
        assertThatThrownBy(() -> service.requireWrite(reader))
                .isInstanceOf(WriteOperationForbiddenException.class);

        AuthorizationContext admin = service.authorizeModule(TEAM_ADMIN.email(), USERS.code());
        service.requireScopeAvailable(admin);
        service.requireWrite(admin);
    }

    @Test
    void scopeChecksHideOutsideAndMissingGroupsAndElementsBeforeWrite() {
        AuthorizationContext reader = service.authorizeModule(TEAM_READER.email(), USERS.code());

        assertThatThrownBy(() -> service.requireGroupInScope(reader, null))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.requireGroupInScope(reader, SIBLING.id()))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.requireGroupInScope(reader, 999L))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.requireElementInScope(reader, ROOT.id()))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.requireElementInScope(reader, null))
                .isInstanceOf(ScopeViolationException.class);
        service.requireGroupInScope(reader, CHILD.id());
        service.requireElementInScope(reader, CHILD.id());

        AuthorizationContext rootReader = new AuthorizationContext(
                ROOT_ADMIN, ModuleRole.READER, ScopeType.GROUP_SUBTREE,
                new AccessScope(Set.of(ROOT.id(), TEAM.id()), true));
        service.requireGroupInScope(rootReader, ROOT.id());
        service.requireElementInScope(rootReader, null);

        AuthorizationContext noScope = new AuthorizationContext(
                NO_GROUP_ADMIN, ModuleRole.ADMIN, ScopeType.GROUP_SUBTREE, AccessScope.empty());
        assertThatThrownBy(() -> service.requireScopeAvailable(noScope))
                .isInstanceOf(ScopeViolationException.class);
        AuthorizationContext global = service.authorizeModule(ROOT_ADMIN.email(), MODULES.code());
        service.requireScopeAvailable(global);
    }

    @Test
    void requireScopeAvailableRejectsEmptyOrInconsistentScope() {
        AuthorizationContext emptySubtree = new AuthorizationContext(
                TEAM_ADMIN, ModuleRole.ADMIN, ScopeType.GROUP_SUBTREE,
                new AccessScope(Set.of(CHILD.id()), false));
        assertThatThrownBy(() -> service.requireScopeAvailable(emptySubtree))
                .isInstanceOf(ScopeViolationException.class);

        AuthorizationContext empty = new AuthorizationContext(
                TEAM_ADMIN, ModuleRole.ADMIN, ScopeType.GROUP_SUBTREE, AccessScope.empty());
        assertThatThrownBy(() -> service.requireScopeAvailable(empty))
                .isInstanceOf(ScopeViolationException.class);

        AuthorizationContext globalNoGroup = new AuthorizationContext(
                NO_GROUP_ADMIN, ModuleRole.ADMIN, ScopeType.GLOBAL, AccessScope.empty());
        service.requireScopeAvailable(globalNoGroup);
    }

    @Test
    void roleOnReturnsEffectiveRoleAndNoAccessWhenUndefined() {
        childRepositoryRole(CHILD_ADMIN, GROUPS.id(), ModuleRole.READER);

        assertThat(service.roleOn(CHILD_ADMIN.id(), GROUPS.code()))
                .isEqualTo(ModuleRole.READER);
        assertThat(service.roleOn(CHILD_ADMIN.id(), ACCESS_LOGS.code()))
                .isEqualTo(ModuleRole.NO_ACCESS);
        assertThat(service.roleOn(CHILD_ADMIN.id(), "unknown"))
                .isEqualTo(ModuleRole.NO_ACCESS);
        assertThat(service.roleOn(null, GROUPS.code())).isEqualTo(ModuleRole.NO_ACCESS);
        assertThat(service.roleOn(CHILD_ADMIN.id(), null)).isEqualTo(ModuleRole.NO_ACCESS);
    }

    @Test
    void readsStateOnEveryCallWithoutCache() {
        givenRole(TEAM_READER, USERS.id(), ModuleRole.READER);
        AuthorizationContext first = service.authorizeModule(TEAM_READER.email(), USERS.code());
        assertThat(first.role()).isEqualTo(ModuleRole.READER);
        assertThat(first.scope().visibleGroupIds())
                .containsExactlyInAnyOrder(TEAM.id(), CHILD.id(), GRANDCHILD.id());

        givenRole(TEAM_READER, USERS.id(), ModuleRole.ADMIN);
        AuthorizationContext promoted =
                service.authorizeModule(TEAM_READER.email(), USERS.code());
        assertThat(promoted.role()).isEqualTo(ModuleRole.ADMIN);

        User moved = user(TEAM_READER.id(), TEAM_READER.email(), UserStatus.APPROVED, CHILD.id());
        given(userRepository.findByEmail(TEAM_READER.email())).willReturn(Optional.of(moved));
        AuthorizationContext movedContext =
                service.authorizeModule(TEAM_READER.email(), USERS.code());
        assertThat(movedContext.scope().visibleGroupIds())
                .containsExactlyInAnyOrder(CHILD.id(), GRANDCHILD.id());

        User disabled = user(TEAM_READER.id(), TEAM_READER.email(), UserStatus.DISABLED, CHILD.id());
        given(userRepository.findByEmail(TEAM_READER.email())).willReturn(Optional.of(disabled));
        assertThatThrownBy(() -> service.authorizeModule(TEAM_READER.email(), USERS.code()))
                .isInstanceOf(AuthenticationRequiredException.class);

        verify(userRepository, org.mockito.Mockito.atLeast(4))
                .findByEmail(TEAM_READER.email());
    }

    private void givenActor(User actor, Map<Long, ModuleRole> roles) {
        given(userRepository.findByEmail(actor.email())).willReturn(Optional.of(actor));
        persistedRoles.removeIf(role -> role.userId().equals(actor.id()));
        roles.forEach((moduleId, role) ->
                persistedRoles.add(new UserModuleRole(actor.id(), moduleId, role)));
        given(roleRepository.findByUserId(actor.id())).willAnswer(invocation ->
                persistedRoles.stream()
                        .filter(role -> role.userId().equals(invocation.getArgument(0)))
                        .toList());
    }

    private void givenRole(User actor, Long moduleId, ModuleRole role) {
        persistedRoles.removeIf(existing ->
                existing.userId().equals(actor.id()) && existing.moduleId().equals(moduleId));
        persistedRoles.add(new UserModuleRole(actor.id(), moduleId, role));
    }

    private void childRepositoryRole(User actor, Long moduleId, ModuleRole role) {
        givenRole(actor, moduleId, role);
    }

    private static Group group(Long id, String name, Long parentId) {
        return new Group(id, name, "desc " + name, parentId, NOW, 0);
    }

    private static User user(Long id, String email, UserStatus status, Long groupId) {
        return new User(id, email, "Ada", "Lovelace", status, groupId, NOW,
                status == UserStatus.APPROVED ? NOW : null, null, 0);
    }
}
