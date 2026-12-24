package com.apphouse.users.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.modules.domain.model.ModuleAccessDeniedException;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.model.UserVisibleModule;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UserVisibleModulesServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");
    private static final User APPROVED_USER = new User(
            5L, "actor@example.com", "Ada", "Lovelace", UserStatus.APPROVED, null,
            NOW, NOW, null, 0);
    private static final Module USERS_MODULE =
            new Module(1L, "users", "Users", "Users module", true, 0);
    private static final Module GROUPS_MODULE =
            new Module(2L, "groups", "Groups", "Groups module", true, 1);
    private static final Module MODULES_MODULE =
            new Module(3L, "modules", "Modules", "Modules module", true, 2);
    private static final Module REPORTS_MODULE =
            new Module(4L, "reports", "Reports", "Reports module", true, 3);
    private static final Module LEGACY_MODULE =
            new Module(5L, "legacy", "Legacy", "Legacy module", false, 4);

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserModuleRoleRepository roleRepository =
            mock(UserModuleRoleRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final UserVisibleModulesService service = new UserVisibleModulesService(
            userRepository, roleRepository, moduleRepository);

    @Test
    void returnsOnlyActiveModulesWithReaderOrAdminRoleAndTheirRole() {
        givenApprovedActor();
        given(roleRepository.findByUserId(5L)).willReturn(List.of(
                new UserModuleRole(5L, 1L, ModuleRole.READER),
                new UserModuleRole(5L, 2L, ModuleRole.ADMIN),
                new UserModuleRole(5L, 3L, ModuleRole.NO_ACCESS),
                new UserModuleRole(5L, 5L, ModuleRole.ADMIN)));
        given(moduleRepository.findAll()).willReturn(List.of(
                LEGACY_MODULE, REPORTS_MODULE, USERS_MODULE, MODULES_MODULE, GROUPS_MODULE));

        List<UserVisibleModule> visible = service.visibleModules(" Actor@Example.COM ");

        assertThat(visible).extracting(UserVisibleModule::code)
                .containsExactly("groups", "users");
        assertThat(visible).extracting(UserVisibleModule::role)
                .containsExactly(ModuleRole.ADMIN, ModuleRole.READER);
        assertThat(visible).allMatch(UserVisibleModule::active);
        assertThat(visible.get(0).id()).isEqualTo(2L);
        assertThat(visible.get(0).name()).isEqualTo("Groups");
        assertThat(visible.get(0).description()).isEqualTo("Groups module");
        assertThat(visible.get(0).version()).isEqualTo(1);
    }

    @Test
    void returnsEmptyListWhenUserHasNoRoles() {
        givenApprovedActor();
        given(roleRepository.findByUserId(5L)).willReturn(List.of());
        given(moduleRepository.findAll()).willReturn(List.of(USERS_MODULE, GROUPS_MODULE));

        assertThat(service.visibleModules("actor@example.com")).isEmpty();
    }

    @Test
    void throwsAccessDeniedWhenUserDoesNotExist() {
        given(userRepository.findByEmail("missing@example.com")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.visibleModules("missing@example.com"))
                .isInstanceOf(ModuleAccessDeniedException.class);
        verifyNoInteractions(roleRepository, moduleRepository);
    }

    @Test
    void throwsAccessDeniedWhenUserIsNotApproved() {
        User pending = new User(
                6L, "pending@example.com", "Ada", "Lovelace", UserStatus.PENDING, null,
                NOW, null, null, 0);
        given(userRepository.findByEmail("pending@example.com"))
                .willReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.visibleModules("pending@example.com"))
                .isInstanceOf(ModuleAccessDeniedException.class);
        verifyNoInteractions(roleRepository, moduleRepository);
    }

    @Test
    void throwsAccessDeniedWhenEmailIsInvalidOrBlank() {
        assertThatThrownBy(() -> service.visibleModules(null))
                .isInstanceOf(ModuleAccessDeniedException.class);
        assertThatThrownBy(() -> service.visibleModules("  "))
                .isInstanceOf(ModuleAccessDeniedException.class);
        assertThatThrownBy(() -> service.visibleModules("not-an-email"))
                .isInstanceOf(ModuleAccessDeniedException.class);
        verifyNoInteractions(userRepository, roleRepository, moduleRepository);
    }

    private void givenApprovedActor() {
        given(userRepository.findByEmail("actor@example.com"))
                .willReturn(Optional.of(APPROVED_USER));
    }
}
