package com.apphouse.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

@SpringBootTest(properties = "app.initial-admin-email=admin@test.local")
class UserPersistenceIntegrationTest extends PostgresTestSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserModuleRoleRepository userModuleRoleRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private ModuleRepository moduleRepository;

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
