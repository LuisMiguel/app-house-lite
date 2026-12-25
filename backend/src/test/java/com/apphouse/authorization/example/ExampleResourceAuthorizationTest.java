package com.apphouse.authorization.example;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.apphouse.authorization.application.service.AuthorizationService;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.DeclaredModule;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ExampleResourceAuthorizationTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final String GROUPS_MODULE = DeclaredModule.GROUPS.code();
    private static final String LOGS_MODULE = DeclaredModule.ACCESS_LOGS.code();
    private static final String INACTIVE_MODULE = "inactive";

    private static final Group ROOT = group(1L, "root", null);
    private static final Group TEAM = group(2L, "team", 1L);
    private static final Group CHILD = group(3L, "child", 2L);
    private static final Group GRANDCHILD = group(4L, "grandchild", 3L);
    private static final Group SIBLING = group(5L, "sibling", 1L);

    private final UserRepository userRepository = mock(UserRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final UserModuleRoleRepository roleRepository =
            mock(UserModuleRoleRepository.class);
    private final GroupRepository groupRepository = mock(GroupRepository.class);
    private final List<UserModuleRole> roles = new ArrayList<>();
    private final InMemoryExampleResourceRepository repository =
            new InMemoryExampleResourceRepository();
    private final AuthorizationService authorization = new AuthorizationService(
            userRepository, moduleRepository, roleRepository, groupRepository);
    private final ExampleResourceService service =
            new ExampleResourceService(authorization, repository);

    private User dualReader;
    private User writer;
    private User childReader;
    private User noRole;
    private User noAccess;
    private User rootAdmin;
    private User noGroupAdmin;
    private User pending;
    private ExampleResource teamResource;
    private ExampleResource childResource;
    private ExampleResource grandchildResource;
    private ExampleResource siblingResource;
    private ExampleResource rootlessResource;
    private ExampleResource logResource;

    @BeforeEach
    void setUp() {
        Map<Long, Module> modules = new LinkedHashMap<>();
        modules.put(1L, new Module(1L, GROUPS_MODULE, "Groups", "Groups", true, 0));
        modules.put(2L, new Module(2L, LOGS_MODULE, "Access logs", "Logs", true, 1));
        modules.put(3L, new Module(3L, INACTIVE_MODULE, "Inactive", "Inactive", false, 2));
        given(moduleRepository.findByCode(any()))
                .willAnswer(invocation -> modules.values().stream()
                        .filter(module -> module.code().equals(invocation.getArgument(0)))
                        .findFirst());

        Map<Long, Group> groups = new LinkedHashMap<>();
        groups.put(ROOT.id(), ROOT);
        groups.put(TEAM.id(), TEAM);
        groups.put(CHILD.id(), CHILD);
        groups.put(GRANDCHILD.id(), GRANDCHILD);
        groups.put(SIBLING.id(), SIBLING);
        given(groupRepository.findRoot()).willReturn(Optional.of(ROOT));
        given(groupRepository.findById(any()))
                .willAnswer(invocation -> Optional.ofNullable(groups.get(invocation.getArgument(0))));
        Map<Long, List<Group>> subtrees = Map.of(
                ROOT.id(), List.of(ROOT, TEAM, CHILD, GRANDCHILD, SIBLING),
                TEAM.id(), List.of(TEAM, CHILD, GRANDCHILD),
                CHILD.id(), List.of(CHILD, GRANDCHILD),
                GRANDCHILD.id(), List.of(GRANDCHILD),
                SIBLING.id(), List.of(SIBLING));
        given(groupRepository.findSubtreeIncludingSelf(any()))
                .willAnswer(invocation -> subtrees.getOrDefault(
                        invocation.getArgument(0), List.of()));

        dualReader = register(10L, "dual@example.com", UserStatus.APPROVED, TEAM.id());
        addRole(dualReader, GROUPS_MODULE, ModuleRole.READER);
        addRole(dualReader, LOGS_MODULE, ModuleRole.ADMIN);

        writer = register(11L, "writer@example.com", UserStatus.APPROVED, TEAM.id());
        addRole(writer, GROUPS_MODULE, ModuleRole.ADMIN);
        addRole(writer, LOGS_MODULE, ModuleRole.READER);

        childReader = register(12L, "child@example.com", UserStatus.APPROVED, CHILD.id());
        addRole(childReader, GROUPS_MODULE, ModuleRole.READER);

        noRole = register(13L, "norole@example.com", UserStatus.APPROVED, TEAM.id());
        noAccess = register(14L, "noaccess@example.com", UserStatus.APPROVED, TEAM.id());
        addRole(noAccess, GROUPS_MODULE, ModuleRole.NO_ACCESS);

        rootAdmin = register(15L, "root@example.com", UserStatus.APPROVED, ROOT.id());
        addRole(rootAdmin, GROUPS_MODULE, ModuleRole.ADMIN);

        noGroupAdmin = register(16L, "nogroup@example.com", UserStatus.APPROVED, null);
        addRole(noGroupAdmin, GROUPS_MODULE, ModuleRole.ADMIN);

        pending = register(17L, "pending@example.com", UserStatus.PENDING, TEAM.id());
        addRole(pending, GROUPS_MODULE, ModuleRole.ADMIN);

        teamResource = repository.save(
                new ExampleResource(null, GROUPS_MODULE, "team", TEAM.id()));
        childResource = repository.save(
                new ExampleResource(null, GROUPS_MODULE, "child", CHILD.id()));
        grandchildResource = repository.save(
                new ExampleResource(null, GROUPS_MODULE, "grandchild", GRANDCHILD.id()));
        siblingResource = repository.save(
                new ExampleResource(null, GROUPS_MODULE, "sibling", SIBLING.id()));
        rootlessResource = repository.save(
                new ExampleResource(null, GROUPS_MODULE, "ungrouped", null));
        logResource = repository.save(
                new ExampleResource(null, LOGS_MODULE, "log", TEAM.id()));
    }

    @Test
    void listsFilterBySubtreeOverThreeLevels() {
        assertThat(service.list(dualReader.email(), GROUPS_MODULE))
                .extracting(ExampleResource::name)
                .containsExactly("team", "child", "grandchild");
        assertThat(service.list(childReader.email(), GROUPS_MODULE))
                .extracting(ExampleResource::name)
                .containsExactly("child", "grandchild");
        assertThat(service.list(rootAdmin.email(), GROUPS_MODULE))
                .extracting(ExampleResource::name)
                .containsExactly("team", "child", "grandchild", "sibling", "ungrouped");
        assertThat(service.list(dualReader.email(), LOGS_MODULE))
                .extracting(ExampleResource::name)
                .containsExactly("log");
    }

    @Test
    void enforcesReaderAndAdminRolesOnEachOfTwoModules() {
        assertThat(service.create(dualReader.email(), LOGS_MODULE, "new-log", CHILD.id()).name())
                .isEqualTo("new-log");
        assertThat(service.create(writer.email(), GROUPS_MODULE, "new-group", CHILD.id()).name())
                .isEqualTo("new-group");

        assertThatThrownBy(() -> service.create(
                        dualReader.email(), GROUPS_MODULE, "reader-write", CHILD.id()))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.create(
                        writer.email(), LOGS_MODULE, "reader-write", CHILD.id()))
                .isInstanceOf(WriteOperationForbiddenException.class);

        assertThatThrownBy(() -> service.list(noRole.email(), GROUPS_MODULE))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.list(noAccess.email(), GROUPS_MODULE))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.list(noRole.email(), LOGS_MODULE))
                .isInstanceOf(ModuleInaccessibleException.class);
    }

    @Test
    void directAccessOutsideSubtreeOrUngroupedWithoutRootIs404() {
        assertThat(service.get(dualReader.email(), GROUPS_MODULE, teamResource.id()))
                .isEqualTo(teamResource);

        assertThatThrownBy(() -> service.get(
                        dualReader.email(), GROUPS_MODULE, siblingResource.id()))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.get(
                        dualReader.email(), GROUPS_MODULE, rootlessResource.id()))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.get(dualReader.email(), GROUPS_MODULE, 999L))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.get(dualReader.email(), GROUPS_MODULE, logResource.id()))
                .isInstanceOf(ScopeViolationException.class);

        assertThat(service.get(rootAdmin.email(), GROUPS_MODULE, siblingResource.id()))
                .isEqualTo(siblingResource);
        assertThat(service.get(rootAdmin.email(), GROUPS_MODULE, rootlessResource.id()))
                .isEqualTo(rootlessResource);
        assertThatThrownBy(() -> service.get(
                        childReader.email(), GROUPS_MODULE, teamResource.id()))
                .isInstanceOf(ScopeViolationException.class);
    }

    @Test
    void creationWithGroupOutsideSubtreeOrMissingIs404BeforeWriteCheck() {
        assertThatThrownBy(() -> service.create(
                        writer.email(), GROUPS_MODULE, "outside", SIBLING.id()))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.create(
                        writer.email(), GROUPS_MODULE, "missing", 999L))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.create(
                        writer.email(), GROUPS_MODULE, "null-group", null))
                .isInstanceOf(ScopeViolationException.class);

        assertThatThrownBy(() -> service.create(
                        dualReader.email(), GROUPS_MODULE, "reader-outside", SIBLING.id()))
                .isInstanceOf(ScopeViolationException.class);
    }

    @Test
    void inactiveOrUnknownModuleAndNotApprovedActorHideBehind404Or401() {
        assertThatThrownBy(() -> service.list(writer.email(), INACTIVE_MODULE))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.list(writer.email(), "unknown"))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.list(pending.email(), GROUPS_MODULE))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.list(noGroupAdmin.email(), GROUPS_MODULE))
                .isInstanceOf(ScopeViolationException.class);
    }

    private User register(Long id, String email, UserStatus status, Long groupId) {
        User user = new User(id, email, "Ada", "Lovelace", status, groupId, NOW,
                status == UserStatus.APPROVED ? NOW : null, null, 0);
        given(userRepository.findByEmail(email)).willReturn(Optional.of(user));
        return user;
    }

    private void addRole(User user, String moduleCode, ModuleRole role) {
        Long moduleId = moduleRepository.findByCode(moduleCode).orElseThrow().id();
        roles.add(new UserModuleRole(user.id(), moduleId, role));
        given(roleRepository.findByUserId(user.id())).willAnswer(invocation ->
                roles.stream()
                        .filter(item -> item.userId().equals(user.id()))
                        .toList());
    }

    private static Group group(Long id, String name, Long parentId) {
        return new Group(id, name, "desc " + name, parentId, NOW, 0);
    }
}
