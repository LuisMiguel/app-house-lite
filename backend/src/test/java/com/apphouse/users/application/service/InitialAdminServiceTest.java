package com.apphouse.users.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.InitialAdminException;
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

class InitialAdminServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Group ROOT = new Group(10L, "Root", null, null, NOW);
    private static final List<Module> MODULES = List.of(
            new Module(100L, "users", "Users", null, true),
            new Module(101L, "groups", "Groups", null, true),
            new Module(102L, "modules", "Modules", null, true),
            new Module(103L, "access-logs", "Access logs", null, true),
            new Module(104L, "mailbox", "Mailbox", null, true),
            new Module(105L, "mail-filters", "Mail filters", null, true),
            new Module(106L, "invoices", "Invoices", null, true));

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserModuleRoleRepository roleRepository = mock(UserModuleRoleRepository.class);
    private final GroupRepository groupRepository = mock(GroupRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final InitialAdminService service = new InitialAdminService(
            userRepository, roleRepository, groupRepository, moduleRepository, CLOCK);

    @Test
    void doesNothingWhenAdminAlreadyExists() {
        given(roleRepository.existsAdminForModule("users")).willReturn(true);

        service.ensureInitialAdmin("");

        verify(roleRepository).existsAdminForModule("users");
        verify(roleRepository, never()).save(any());
        verifyNoInteractions(userRepository, groupRepository, moduleRepository);
    }

    @Test
    void failsWhenEmailIsNullOrBlank() {
        given(roleRepository.existsAdminForModule("users")).willReturn(false);

        assertThatThrownBy(() -> service.ensureInitialAdmin(null))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("APP_INITIAL_ADMIN_EMAIL")
                .hasMessageContaining("ADMIN")
                .hasMessageContaining("users");
        assertThatThrownBy(() -> service.ensureInitialAdmin("   "))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("APP_INITIAL_ADMIN_EMAIL");

        verify(roleRepository, never()).save(any());
        verifyNoInteractions(userRepository, groupRepository, moduleRepository);
    }

    @Test
    void failsWhenEmailIsInvalid() {
        given(roleRepository.existsAdminForModule("users")).willReturn(false);

        assertThatThrownBy(() -> service.ensureInitialAdmin("not-an-email"))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("APP_INITIAL_ADMIN_EMAIL")
                .hasMessageContaining("valid email");

        verify(roleRepository, never()).save(any());
        verifyNoInteractions(userRepository, groupRepository, moduleRepository);
    }

    @Test
    void failsWhenUserWithEmailAlreadyExistsWithoutAdminRole() {
        given(roleRepository.existsAdminForModule("users")).willReturn(false);
        given(userRepository.existsByEmail("existing@example.com")).willReturn(true);

        assertThatThrownBy(() -> service.ensureInitialAdmin(" Existing@Example.COM "))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("already exists")
                .hasMessageContaining("ADMIN")
                .hasMessageContaining("users");

        verify(userRepository, never()).save(any());
        verify(roleRepository, never()).save(any());
        verifyNoInteractions(groupRepository, moduleRepository);
    }

    @Test
    void failsWhenRootGroupIsMissing() {
        given(roleRepository.existsAdminForModule("users")).willReturn(false);
        given(userRepository.existsByEmail("admin@example.com")).willReturn(false);
        given(groupRepository.findRoot()).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.ensureInitialAdmin("admin@example.com"))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("Root group");

        verify(userRepository, never()).save(any());
        verify(roleRepository, never()).save(any());
        verifyNoInteractions(moduleRepository);
    }

    @Test
    void failsWhenNoModulesExist() {
        given(roleRepository.existsAdminForModule("users")).willReturn(false);
        given(userRepository.existsByEmail("admin@example.com")).willReturn(false);
        given(groupRepository.findRoot()).willReturn(Optional.of(ROOT));
        given(moduleRepository.findAll()).willReturn(List.of());

        assertThatThrownBy(() -> service.ensureInitialAdmin("admin@example.com"))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("No modules");

        verify(userRepository, never()).save(any());
        verify(roleRepository, never()).save(any());
    }

    @Test
    void createsApprovedAdminInRootGroupWithAdminRoleInAllModules() {
        given(roleRepository.existsAdminForModule("users")).willReturn(false);
        given(userRepository.existsByEmail("admin@example.com")).willReturn(false);
        given(groupRepository.findRoot()).willReturn(Optional.of(ROOT));
        given(moduleRepository.findAll()).willReturn(MODULES);
        given(userRepository.save(any(User.class))).willAnswer(invocation -> {
            User proposed = invocation.getArgument(0);
            return new User(
                    55L,
                    proposed.email(),
                    proposed.firstName(),
                    proposed.lastName(),
                    proposed.status(),
                    proposed.groupId(),
                    proposed.createdAt(),
                    proposed.approvedAt(),
                    proposed.lastAccessAt());
        });

        service.ensureInitialAdmin(" Admin@Example.COM ");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedProposal = userCaptor.getValue();
        assertThat(savedProposal.id()).isNull();
        assertThat(savedProposal.email()).isEqualTo("admin@example.com");
        assertThat(savedProposal.firstName()).isEmpty();
        assertThat(savedProposal.lastName()).isEmpty();
        assertThat(savedProposal.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(savedProposal.groupId()).isEqualTo(10L);
        assertThat(savedProposal.createdAt()).isEqualTo(NOW);
        assertThat(savedProposal.approvedAt()).isEqualTo(NOW);
        assertThat(savedProposal.lastAccessAt()).isNull();

        ArgumentCaptor<UserModuleRole> roleCaptor =
                ArgumentCaptor.forClass(UserModuleRole.class);
        verify(roleRepository, org.mockito.Mockito.times(7)).save(roleCaptor.capture());
        assertThat(roleCaptor.getAllValues()).containsExactlyInAnyOrder(
                new UserModuleRole(55L, 100L, ModuleRole.ADMIN),
                new UserModuleRole(55L, 101L, ModuleRole.ADMIN),
                new UserModuleRole(55L, 102L, ModuleRole.ADMIN),
                new UserModuleRole(55L, 103L, ModuleRole.ADMIN),
                new UserModuleRole(55L, 104L, ModuleRole.ADMIN),
                new UserModuleRole(55L, 105L, ModuleRole.ADMIN),
                new UserModuleRole(55L, 106L, ModuleRole.ADMIN));
    }
}
