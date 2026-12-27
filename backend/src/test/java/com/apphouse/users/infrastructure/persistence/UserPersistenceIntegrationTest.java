package com.apphouse.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.ScopeFilter;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserQuery;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class UserPersistenceIntegrationTest extends PostgresTestSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserModuleRoleRepository userModuleRoleRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private ModuleRepository moduleRepository;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void cleanQueryTestData() {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'it-user-%' "
                + "OR email IN ('user.one@example.com', 'optimistic.user@example.com', "
                + "'approved.user@example.com', 'duplicate.user@example.com', "
                + "'role.user@example.com', 'bad.group@example.com'))");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'it-user-%' "
                + "OR email IN ('user.one@example.com', 'optimistic.user@example.com', "
                + "'approved.user@example.com', 'duplicate.user@example.com', "
                + "'role.user@example.com', 'bad.group@example.com')");
        jdbcTemplate.update("DELETE FROM app_group WHERE name = 'it-user-query-group'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'it-user-admin-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }

    @Test
    void savesUserAndFindsByNormalizedEmail() {
        Instant now = Instant.now();
        User saved = userRepository.save(new User(
                null,
                "  User.One@Example.COM ",
                "User",
                "One",
                UserStatus.PENDING,
                null,
                now,
                null,
                null));

        assertThat(saved.id()).isNotNull();
        assertThat(saved.email()).isEqualTo("user.one@example.com");
        assertThat(saved.groupId()).isNull();
        assertThat(saved.version()).isZero();
        assertThat(userRepository.findByEmail("USER.ONE@EXAMPLE.COM"))
                .map(User::id)
                .contains(saved.id());
        assertThat(userRepository.findById(saved.id()))
                .map(User::status)
                .contains(UserStatus.PENDING);
        assertThat(userRepository.existsByEmail("  user.one@example.com ")).isTrue();
    }

    @Test
    void optimisticLockConflictDetectedOnStaleVersion() {
        Instant now = Instant.now();
        User saved = userRepository.save(new User(
                null, "optimistic.user@example.com", "Opt", "User",
                UserStatus.PENDING, null, now, null, null));
        assertThat(saved.version()).isZero();

        User updated = userRepository.save(new User(
                saved.id(), saved.email(), saved.firstName(), saved.lastName(),
                UserStatus.APPROVED, saved.groupId(), saved.createdAt(), now, null,
                saved.version()));
        assertThat(updated.version()).isEqualTo(1);

        User stale = new User(
                saved.id(), saved.email(), saved.firstName(), saved.lastName(),
                UserStatus.REJECTED, saved.groupId(), saved.createdAt(), now, null,
                saved.version());
        assertThatThrownBy(() -> userRepository.save(stale))
                .isInstanceOf(OptimisticLockingFailureException.class);

        User reloaded = userRepository.findById(saved.id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(reloaded.version()).isEqualTo(1);
    }

    @Test
    void savesApprovedUserWithRootGroup() {
        Group root = groupRepository.findRoot().orElseThrow();
        Instant now = Instant.now();
        User saved = userRepository.save(new User(
                null,
                "approved.user@example.com",
                "Approved",
                "User",
                UserStatus.APPROVED,
                root.id(),
                now,
                now,
                null));

        assertThat(userRepository.findById(saved.id()))
                .get()
                .satisfies(user -> {
                    assertThat(user.status()).isEqualTo(UserStatus.APPROVED);
                    assertThat(user.groupId()).isEqualTo(root.id());
                    assertThat(user.approvedAt()).isNotNull();
                    assertThat(user.lastAccessAt()).isNull();
                });
    }

    @Test
    void queriesUsersByGroupWithPaginationOrderAndCount() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group group = groupRepository.save(new Group(
                null, "it-user-query-group", "integration test", root.id(), Instant.now()));
        Instant now = Instant.now();
        User first = userRepository.save(new User(
                null, "it-user-query-one@example.com", "One", "User",
                UserStatus.APPROVED, group.id(), now, now, null));
        User second = userRepository.save(new User(
                null, "it-user-query-two@example.com", "Two", "User",
                UserStatus.APPROVED, group.id(), now, now, null));
        User third = userRepository.save(new User(
                null, "it-user-query-three@example.com", "Three", "User",
                UserStatus.PENDING, group.id(), now, null, null));

        assertThat(userRepository.existsByGroupId(group.id())).isTrue();
        assertThat(userRepository.existsByGroupId(999999L)).isFalse();
        assertThat(userRepository.countByGroupId(group.id())).isEqualTo(3L);
        assertThat(userRepository.findByGroupId(group.id(), 0, 2))
                .extracting(User::id)
                .containsExactly(first.id(), second.id());
        assertThat(userRepository.findByGroupId(group.id(), 1, 2))
                .extracting(User::id)
                .containsExactly(third.id());
        assertThat(userRepository.findByGroupId(group.id(), 5, 2)).isEmpty();
    }

    @Test
    void findVisibleFiltersByStatusGroupVisibilityAndPagination() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group g1 = groupRepository.save(new Group(
                null, "it-user-admin-g1", "g1", root.id(), Instant.now()));
        Group g2 = groupRepository.save(new Group(
                null, "it-user-admin-g2", "g2", root.id(), Instant.now()));
        Instant now = Instant.now();
        User g1Approved = userRepository.save(new User(
                null, "it-user-admin-1@example.com", "One", "User",
                UserStatus.APPROVED, g1.id(), now, now, null));
        User g1Disabled = userRepository.save(new User(
                null, "it-user-admin-2@example.com", "Two", "User",
                UserStatus.DISABLED, g1.id(), now, now, null));
        User g2Approved = userRepository.save(new User(
                null, "it-user-admin-3@example.com", "Three", "User",
                UserStatus.APPROVED, g2.id(), now, now, null));
        User noGroupPending = userRepository.save(new User(
                null, "it-user-admin-4@example.com", "Four", "User",
                UserStatus.PENDING, null, now, null, null));
        User noGroupRejected = userRepository.save(new User(
                null, "it-user-admin-5@example.com", "Five", "User",
                UserStatus.REJECTED, null, now, null, null));

        UserQuery visibleG1 = new UserQuery(null, Set.of(g1.id()), false, null);
        assertThat(userRepository.findVisible(visibleG1, 0, 10))
                .extracting(User::id)
                .containsExactly(g1Approved.id(), g1Disabled.id());
        assertThat(userRepository.countVisible(visibleG1)).isEqualTo(2L);

        UserQuery approvedG1 = new UserQuery(
                UserStatus.APPROVED, Set.of(g1.id()), false, null);
        assertThat(userRepository.findVisible(approvedG1, 0, 10))
                .extracting(User::id)
                .containsExactly(g1Approved.id());
        assertThat(userRepository.countVisible(approvedG1)).isEqualTo(1L);

        UserQuery exactGroupIncludingNoGroup = new UserQuery(
                null, Set.of(g1.id()), true, g1.id());
        assertThat(userRepository.findVisible(exactGroupIncludingNoGroup, 0, 10))
                .extracting(User::id)
                .containsExactly(g1Approved.id(), g1Disabled.id());
        assertThat(userRepository.countVisible(exactGroupIncludingNoGroup)).isEqualTo(2L);

        UserQuery withNoGroup = new UserQuery(null, Set.of(g1.id()), true, null);
        assertThat(userRepository.findVisible(withNoGroup, 0, 10))
                .extracting(User::id)
                .containsExactly(noGroupPending.id(), g1Approved.id(), g1Disabled.id(),
                        noGroupRejected.id());
        assertThat(userRepository.countVisible(withNoGroup)).isEqualTo(4L);
        assertThat(userRepository.findVisible(withNoGroup, 0, 2))
                .extracting(User::id)
                .containsExactly(noGroupPending.id(), g1Approved.id());
        assertThat(userRepository.findVisible(withNoGroup, 1, 2))
                .extracting(User::id)
                .containsExactly(g1Disabled.id(), noGroupRejected.id());

        UserQuery pendingWithNoGroup = new UserQuery(
                UserStatus.PENDING, Set.of(g1.id()), true, null);
        assertThat(userRepository.findVisible(pendingWithNoGroup, 0, 10))
                .extracting(User::id)
                .containsExactly(noGroupPending.id());
        assertThat(userRepository.countVisible(pendingWithNoGroup)).isEqualTo(1L);

        UserQuery g2Only = new UserQuery(null, Set.of(g2.id()), false, null);
        assertThat(userRepository.findVisible(g2Only, 0, 10))
                .extracting(User::id)
                .containsExactly(g2Approved.id());
    }

    @Test
    void findVisibleAppliesGroupScopeSpecificationOverThreeLevelTreeAndUngrouped() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group treeParent = groupRepository.save(new Group(
                null, "it-user-admin-tree-parent", "parent", root.id(), Instant.now()));
        Group treeChild = groupRepository.save(new Group(
                null, "it-user-admin-tree-child", "child", treeParent.id(), Instant.now()));
        Group treeGrandchild = groupRepository.save(new Group(
                null, "it-user-admin-tree-grandchild", "grandchild", treeChild.id(), Instant.now()));
        Group treeSibling = groupRepository.save(new Group(
                null, "it-user-admin-tree-sibling", "sibling", root.id(), Instant.now()));
        Instant now = Instant.now();
        User parentUser = userRepository.save(new User(
                null, "it-user-admin-tree-1@example.com", "Parent", "User",
                UserStatus.APPROVED, treeParent.id(), now, now, null));
        User childUser = userRepository.save(new User(
                null, "it-user-admin-tree-2@example.com", "Child", "User",
                UserStatus.APPROVED, treeChild.id(), now, now, null));
        User grandchildUser = userRepository.save(new User(
                null, "it-user-admin-tree-3@example.com", "Grandchild", "User",
                UserStatus.PENDING, treeGrandchild.id(), now, null, null));
        User siblingUser = userRepository.save(new User(
                null, "it-user-admin-tree-4@example.com", "Sibling", "User",
                UserStatus.APPROVED, treeSibling.id(), now, now, null));
        User ungroupedUser = userRepository.save(new User(
                null, "it-user-admin-tree-5@example.com", "Ungrouped", "User",
                UserStatus.APPROVED, null, now, now, null));

        UserQuery subtreeOnly = new UserQuery(
                null, Set.of(treeParent.id(), treeChild.id(), treeGrandchild.id()), false, null);
        List<User> visible = userRepository.findVisible(subtreeOnly, 0, 10);
        assertThat(visible).extracting(User::id)
                .containsExactly(grandchildUser.id(), parentUser.id(), childUser.id());
        assertThat(userRepository.countVisible(subtreeOnly)).isEqualTo(3L);

        UserQuery includingRoot = new UserQuery(
                null, Set.of(treeParent.id(), treeChild.id(), treeGrandchild.id()), true, null);
        assertThat(userRepository.findVisible(includingRoot, 0, 10))
                .extracting(User::id)
                .containsExactly(grandchildUser.id(), parentUser.id(), childUser.id(),
                        ungroupedUser.id());
        assertThat(userRepository.countVisible(includingRoot)).isEqualTo(4L);
        assertThat(userRepository.findVisible(
                        new UserQuery(UserStatus.APPROVED,
                                Set.of(treeParent.id(), treeChild.id(), treeGrandchild.id()),
                                true, null), 0, 10))
                .extracting(User::id)
                .containsExactly(parentUser.id(), childUser.id(), ungroupedUser.id());

        UserQuery emptyScope = new UserQuery(null, Set.of(), false, null);
        assertThat(userRepository.findVisible(emptyScope, 0, 10)).isEmpty();
        assertThat(userRepository.countVisible(emptyScope)).isZero();

        ScopeFilter scopeFilter = new ScopeFilter();
        AccessScope scope = new AccessScope(
                Set.of(treeParent.id(), treeChild.id(), treeGrandchild.id()), false);
        List<User> allUsers = List.of(
                parentUser, childUser, grandchildUser, siblingUser, ungroupedUser);
        List<Long> inMemoryVisible = allUsers.stream()
                .filter(scopeFilter.byGroup(User::groupId, scope))
                .map(User::id)
                .toList();
        assertThat(inMemoryVisible)
                .containsExactlyInAnyOrderElementsOf(
                        visible.stream().map(User::id).toList());

        AccessScope rootScope = new AccessScope(
                Set.of(treeParent.id(), treeChild.id(), treeGrandchild.id()), true);
        List<Long> inMemoryRootVisible = allUsers.stream()
                .filter(scopeFilter.byGroup(User::groupId, rootScope))
                .map(User::id)
                .toList();
        assertThat(inMemoryRootVisible)
                .containsExactlyInAnyOrderElementsOf(
                        userRepository.findVisible(includingRoot, 0, 10).stream()
                                .map(User::id)
                                .toList());
    }

    @Test
    void findApprovedAdminsForModuleInGroupFiltersStatusRoleModuleAndGroup() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group g1 = groupRepository.save(new Group(
                null, "it-user-admin-admins-1", "g1", root.id(), Instant.now()));
        Group g2 = groupRepository.save(new Group(
                null, "it-user-admin-admins-2", "g2", root.id(), Instant.now()));
        Module usersModule = moduleRepository.findByCode("users").orElseThrow();
        Module groupsModule = moduleRepository.findByCode("groups").orElseThrow();
        Instant now = Instant.now();
        User admin1 = userRepository.save(new User(
                null, "it-user-admin-a1@example.com", "Admin", "One",
                UserStatus.APPROVED, g1.id(), now, now, null));
        User admin2 = userRepository.save(new User(
                null, "it-user-admin-a2@example.com", "Admin", "Two",
                UserStatus.APPROVED, g1.id(), now, now, null));
        User reader = userRepository.save(new User(
                null, "it-user-admin-r@example.com", "Reader", "One",
                UserStatus.APPROVED, g1.id(), now, now, null));
        User pendingAdmin = userRepository.save(new User(
                null, "it-user-admin-p@example.com", "Pending", "Admin",
                UserStatus.PENDING, g1.id(), now, null, null));
        User otherGroupAdmin = userRepository.save(new User(
                null, "it-user-admin-og@example.com", "Other", "Admin",
                UserStatus.APPROVED, g2.id(), now, now, null));
        User groupsAdmin = userRepository.save(new User(
                null, "it-user-admin-ga@example.com", "Groups", "Admin",
                UserStatus.APPROVED, g1.id(), now, now, null));

        userModuleRoleRepository.save(
                new UserModuleRole(admin1.id(), usersModule.id(), ModuleRole.ADMIN));
        userModuleRoleRepository.save(
                new UserModuleRole(admin2.id(), usersModule.id(), ModuleRole.ADMIN));
        userModuleRoleRepository.save(
                new UserModuleRole(reader.id(), usersModule.id(), ModuleRole.READER));
        userModuleRoleRepository.save(
                new UserModuleRole(pendingAdmin.id(), usersModule.id(), ModuleRole.ADMIN));
        userModuleRoleRepository.save(
                new UserModuleRole(otherGroupAdmin.id(), usersModule.id(), ModuleRole.ADMIN));
        userModuleRoleRepository.save(
                new UserModuleRole(groupsAdmin.id(), groupsModule.id(), ModuleRole.ADMIN));

        assertThat(userRepository.findApprovedAdminsForModuleInGroup("users", g1.id()))
                .extracting(User::id)
                .containsExactly(admin1.id(), admin2.id());
        assertThat(userRepository.findApprovedAdminsForModuleInGroup("users", g2.id()))
                .extracting(User::id)
                .containsExactly(otherGroupAdmin.id());
        assertThat(userRepository.findApprovedAdminsForModuleInGroup("groups", g1.id()))
                .extracting(User::id)
                .containsExactly(groupsAdmin.id());
        assertThat(userRepository.findApprovedAdminsForModuleInGroup("users", 999999L))
                .isEmpty();
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() {
        Instant now = Instant.now();
        userRepository.save(new User(
                null, "duplicate.user@example.com", "First", "User",
                UserStatus.PENDING, null, now, null, null));

        User duplicate = new User(
                null, "DUPLICATE.USER@EXAMPLE.COM", "Second", "User",
                UserStatus.PENDING, null, now, null, null);

        assertThatThrownBy(() -> userRepository.save(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsGroupForeignKeyThatDoesNotExist() {
        Instant now = Instant.now();
        User user = new User(
                null,
                "bad.group@example.com",
                "Bad",
                "Group",
                UserStatus.APPROVED,
                999999L,
                now,
                now,
                null);

        assertThatThrownBy(() -> userRepository.save(user))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void persistsModuleRolesWithCompositeKeyAndEnforcesReferences() {
        Instant now = Instant.now();
        User user = userRepository.save(new User(
                null, "role.user@example.com", "Role", "User",
                UserStatus.APPROVED, null, now, now, null));
        Module usersModule = moduleRepository.findByCode("users").orElseThrow();
        Module groupsModule = moduleRepository.findByCode("groups").orElseThrow();

        userModuleRoleRepository.save(
                new UserModuleRole(user.id(), usersModule.id(), ModuleRole.ADMIN));
        userModuleRoleRepository.save(
                new UserModuleRole(user.id(), groupsModule.id(), ModuleRole.READER));

        assertThat(userModuleRoleRepository.findByUserId(user.id()))
                .containsExactlyInAnyOrder(
                        new UserModuleRole(user.id(), usersModule.id(), ModuleRole.ADMIN),
                        new UserModuleRole(user.id(), groupsModule.id(), ModuleRole.READER));
        assertThat(userModuleRoleRepository.existsAdminForModule("users")).isTrue();
        assertThat(userModuleRoleRepository.existsAdminForModule("unknown-module")).isFalse();

        assertThatThrownBy(() -> userModuleRoleRepository.save(
                new UserModuleRole(user.id(), usersModule.id(), ModuleRole.READER)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> userModuleRoleRepository.save(
                new UserModuleRole(user.id(), 999999L, ModuleRole.READER)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> userModuleRoleRepository.save(
                new UserModuleRole(999999L, usersModule.id(), ModuleRole.READER)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
