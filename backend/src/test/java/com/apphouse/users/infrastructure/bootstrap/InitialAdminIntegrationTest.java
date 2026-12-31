package com.apphouse.users.infrastructure.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.InitialAdminException;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.in.InitialAdminUseCase;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@SpringBootTest(properties = {
        "app.initial-admin-email=bootstrap@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class InitialAdminIntegrationTest extends PostgresTestSupport {

    @Autowired
    private InitialAdminUseCase initialAdminUseCase;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserModuleRoleRepository userModuleRoleRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private ModuleRepository moduleRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanUsers() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.update("DELETE FROM user_module_role");
        jdbcTemplate.update("DELETE FROM app_user");
    }

    @Test
    void createsApprovedAdminInRootGroupWithAdminRoleInAllSystemModules() {
        runner("  Bootstrap.Admin@Example.COM ").run(null);

        User admin = userRepository.findByEmail("bootstrap.admin@example.com").orElseThrow();
        Group root = groupRepository.findRoot().orElseThrow();
        List<Module> modules = moduleRepository.findAll();
        List<UserModuleRole> roles = userModuleRoleRepository.findByUserId(admin.id());

        assertThat(admin.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(admin.groupId()).isEqualTo(root.id());
        assertThat(admin.firstName()).isEmpty();
        assertThat(admin.lastName()).isEmpty();
        assertThat(admin.createdAt()).isNotNull();
        assertThat(admin.approvedAt()).isNotNull();
        assertThat(admin.lastAccessAt()).isNull();
        assertThat(modules).extracting(Module::code)
                .containsExactlyInAnyOrder(
                        "users", "groups", "modules", "access-logs", "mailbox", "mail-filters",
                        "invoices");
        assertThat(roles).hasSize(7);
        assertThat(roles).extracting(UserModuleRole::role)
                .containsOnly(ModuleRole.ADMIN);
        Set<Long> roleModuleIds = roles.stream()
                .map(UserModuleRole::moduleId)
                .collect(Collectors.toSet());
        assertThat(roleModuleIds).containsExactlyInAnyOrderElementsOf(
                modules.stream().map(Module::id).toList());
        assertThat(roles.stream()
                .filter(role -> moduleCode(role.moduleId()).equals("mailbox"))
                .map(UserModuleRole::role))
                .containsExactly(ModuleRole.ADMIN);
        assertThat(roles.stream()
                .filter(role -> moduleCode(role.moduleId()).equals("mail-filters"))
                .map(UserModuleRole::role))
                .containsExactly(ModuleRole.ADMIN);
        assertThat(roles.stream()
                .filter(role -> moduleCode(role.moduleId()).equals("invoices"))
                .map(UserModuleRole::role))
                .containsExactly(ModuleRole.ADMIN);
        assertThat(countUsers()).isEqualTo(1);
    }

    @Test
    void isIdempotentAndDoesNotModifyExistingData() {
        runner("first@example.com").run(null);
        User created = userRepository.findByEmail("first@example.com").orElseThrow();
        List<UserModuleRole> rolesBefore = userModuleRoleRepository.findByUserId(created.id());
        Module mailbox = moduleRepository.findByCode("mailbox").orElseThrow();
        userModuleRoleRepository.upsert(
                new UserModuleRole(created.id(), mailbox.id(), ModuleRole.READER));
        List<UserModuleRole> rolesWithPreexistingReader =
                userModuleRoleRepository.findByUserId(created.id());

        runner("second@example.com").run(null);

        User reloaded = userRepository.findById(created.id()).orElseThrow();
        assertThat(reloaded.id()).isEqualTo(created.id());
        assertThat(reloaded.email()).isEqualTo("first@example.com");
        assertThat(reloaded.firstName()).isEqualTo(created.firstName());
        assertThat(reloaded.lastName()).isEqualTo(created.lastName());
        assertThat(reloaded.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(reloaded.groupId()).isEqualTo(created.groupId());
        assertThat(reloaded.approvedAt()).isNotNull();
        assertThat(userRepository.existsByEmail("second@example.com")).isFalse();
        assertThat(countUsers()).isEqualTo(1);
        assertThat(rolesWithPreexistingReader).hasSize(rolesBefore.size());
        assertThat(userModuleRoleRepository.findByUserId(created.id()))
                .containsExactlyInAnyOrderElementsOf(rolesWithPreexistingReader);
        assertThat(userModuleRoleRepository.findByUserId(created.id()))
                .filteredOn(role -> role.moduleId().equals(mailbox.id()))
                .containsExactly(new UserModuleRole(created.id(), mailbox.id(), ModuleRole.READER));
    }

    @Test
    void failsWithClearMessageWhenEmailIsMissingAndNoAdminExists() {
        assertThatThrownBy(() -> runner("   ").run(null))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("APP_INITIAL_ADMIN_EMAIL")
                .hasMessageContaining("ADMIN")
                .hasMessageContaining("users");
        assertThatThrownBy(() -> runner(null).run(null))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("APP_INITIAL_ADMIN_EMAIL");

        assertThat(countUsers()).isZero();
        assertThat(userModuleRoleRepository.existsAdminForModule("users")).isFalse();
    }

    @Test
    void failsWhenConfiguredEmailIsInvalid() {
        assertThatThrownBy(() -> runner("not-an-email").run(null))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("APP_INITIAL_ADMIN_EMAIL")
                .hasMessageContaining("valid email");

        assertThat(countUsers()).isZero();
        assertThat(userModuleRoleRepository.existsAdminForModule("users")).isFalse();
    }

    @Test
    void failsOnExistingUserConflictWithoutModifyingData() {
        Instant now = Instant.parse("2026-12-19T10:00:00Z");
        User existing = userRepository.save(new User(
                null,
                "conflict@example.com",
                "Existing",
                "User",
                UserStatus.PENDING,
                null,
                now,
                null,
                null));

        assertThatThrownBy(() -> runner("CONFLICT@example.com").run(null))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("already exists")
                .hasMessageContaining("ADMIN");

        User reloaded = userRepository.findById(existing.id()).orElseThrow();
        assertThat(reloaded.id()).isEqualTo(existing.id());
        assertThat(reloaded.email()).isEqualTo("conflict@example.com");
        assertThat(reloaded.status()).isEqualTo(UserStatus.PENDING);
        assertThat(reloaded.groupId()).isNull();
        assertThat(reloaded.approvedAt()).isNull();
        assertThat(userModuleRoleRepository.findByUserId(existing.id())).isEmpty();
        assertThat(countUsers()).isEqualTo(1);
    }

    private InitialAdminRunner runner(String email) {
        return new InitialAdminRunner(initialAdminUseCase, transactionManager, email);
    }

    private String moduleCode(Long moduleId) {
        return moduleRepository.findAll().stream()
                .filter(module -> module.id().equals(moduleId))
                .map(Module::code)
                .findFirst()
                .orElseThrow();
    }

    private Integer countUsers() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM app_user", Integer.class);
    }
}
