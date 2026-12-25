package com.apphouse.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=role-init-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class UserModuleRolePersistenceIntegrationTest extends PostgresTestSupport {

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

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        clean();
    }

    @AfterEach
    void tearDown() {
        clean();
    }

    @Test
    void upsertUpdatesExistingRowAndExistenceQueriesCheckApprovedAdminsExcludingUser() {
        Group root = groupRepository.findRoot().orElseThrow();
        Module usersModule = moduleRepository.findByCode("users").orElseThrow();
        Module groupsModule = moduleRepository.findByCode("groups").orElseThrow();
        // La base compartida puede contener administradores aprobados de otras clases de prueba
        // (por ejemplo el administrador inicial). Se degradan temporalmente para aislar el caso
        // del único administrador y se restauran al terminar.
        List<UserModuleRole> preexistingAdmins = jdbcTemplate.query(
                "SELECT r.user_id, r.module_id FROM user_module_role r "
                        + "JOIN app_module m ON m.id = r.module_id "
                        + "JOIN app_user u ON u.id = r.user_id "
                        + "WHERE r.role = 'ADMIN' AND u.status = 'APPROVED' "
                        + "AND m.code IN ('users', 'groups')",
                (rs, rowNum) -> new UserModuleRole(
                        rs.getLong("user_id"), rs.getLong("module_id"), ModuleRole.ADMIN));
        for (UserModuleRole admin : preexistingAdmins) {
            userModuleRoleRepository.upsert(
                    new UserModuleRole(admin.userId(), admin.moduleId(), ModuleRole.READER));
        }
        try {
            Instant now = Instant.now();
            User user1 = userRepository.save(new User(
                    null, "it-role-1@example.com", "Role", "One",
                    UserStatus.APPROVED, root.id(), now, now, null));
            User user2 = userRepository.save(new User(
                    null, "it-role-2@example.com", "Role", "Two",
                    UserStatus.APPROVED, root.id(), now, now, null));
            User disabled = userRepository.save(new User(
                    null, "it-role-disabled@example.com", "Role", "Disabled",
                    UserStatus.DISABLED, root.id(), now, now, null));

            userModuleRoleRepository.upsert(
                    new UserModuleRole(user1.id(), usersModule.id(), ModuleRole.READER));
            assertThat(userModuleRoleRepository.findByUserId(user1.id()))
                    .containsExactly(new UserModuleRole(user1.id(), usersModule.id(),
                            ModuleRole.READER));
            userModuleRoleRepository.upsert(
                    new UserModuleRole(user1.id(), usersModule.id(), ModuleRole.ADMIN));
            assertThat(userModuleRoleRepository.findByUserId(user1.id()))
                    .containsExactly(new UserModuleRole(user1.id(), usersModule.id(),
                            ModuleRole.ADMIN));

            assertThat(userModuleRoleRepository.existsApprovedAdminForModuleExcluding(
                    "users", user1.id())).isFalse();
            assertThat(userModuleRoleRepository.existsApprovedAdminForModuleExcluding(
                    "groups", user1.id())).isFalse();

            userModuleRoleRepository.upsert(
                    new UserModuleRole(user2.id(), usersModule.id(), ModuleRole.ADMIN));
            userModuleRoleRepository.upsert(
                    new UserModuleRole(disabled.id(), usersModule.id(), ModuleRole.ADMIN));
            userModuleRoleRepository.upsert(
                    new UserModuleRole(user2.id(), groupsModule.id(), ModuleRole.ADMIN));

            assertThat(userModuleRoleRepository.existsApprovedAdminForModuleExcluding(
                    "users", user1.id())).isTrue();
            assertThat(userModuleRoleRepository.existsApprovedAdminForModuleExcluding(
                    "users", user2.id())).isTrue();
            assertThat(userModuleRoleRepository.existsApprovedAdminForModuleExcluding(
                    "users", disabled.id())).isTrue();
            assertThat(userModuleRoleRepository.existsApprovedAdminForModuleExcluding(
                    "groups", user1.id())).isTrue();
            assertThat(userModuleRoleRepository.existsApprovedAdminForModuleExcluding(
                    "unknown", user1.id())).isFalse();
        } finally {
            for (UserModuleRole admin : preexistingAdmins) {
                userModuleRoleRepository.upsert(admin);
            }
        }
    }

    @Test
    void deletesSingleRoleAndAllRolesOfUser() {
        Group root = groupRepository.findRoot().orElseThrow();
        Module usersModule = moduleRepository.findByCode("users").orElseThrow();
        Module groupsModule = moduleRepository.findByCode("groups").orElseThrow();
        Instant now = Instant.now();
        User user = userRepository.save(new User(
                null, "it-role-delete@example.com", "Role", "Delete",
                UserStatus.APPROVED, root.id(), now, now, null));
        userModuleRoleRepository.upsert(
                new UserModuleRole(user.id(), usersModule.id(), ModuleRole.ADMIN));
        userModuleRoleRepository.upsert(
                new UserModuleRole(user.id(), groupsModule.id(), ModuleRole.READER));

        userModuleRoleRepository.deleteByUserIdAndModuleId(user.id(), usersModule.id());
        assertThat(userModuleRoleRepository.findByUserId(user.id()))
                .containsExactly(new UserModuleRole(user.id(), groupsModule.id(),
                        ModuleRole.READER));

        userModuleRoleRepository.deleteByUserId(user.id());
        assertThat(userModuleRoleRepository.findByUserId(user.id())).isEmpty();
    }

    private void clean() {
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'it-role-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'it-role-%'");
    }
}
