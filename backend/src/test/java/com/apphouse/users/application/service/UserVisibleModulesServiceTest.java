package com.apphouse.users.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ScopeType;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.model.UserVisibleModule;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import java.time.Instant;
import java.util.List;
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

    private final AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);
    private final UserModuleRoleRepository roleRepository =
            mock(UserModuleRoleRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final UserVisibleModulesService service = new UserVisibleModulesService(
            authorization, roleRepository, moduleRepository);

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

        assertThat(service.visibleModules(" Actor@Example.COM ")).isEmpty();
    }

    @Test
    void propagatesAuthenticationRequiredWhenUserDoesNotExist() {
        given(authorization.authenticate("missing@example.com"))
                .willThrow(new AuthenticationRequiredException("missing"));

        assertThatThrownBy(() -> service.visibleModules("missing@example.com"))
                .isInstanceOf(AuthenticationRequiredException.class);
        verifyNoInteractions(roleRepository, moduleRepository);
    }

    @Test
    void propagatesAuthenticationRequiredWhenUserIsNotApproved() {
        given(authorization.authenticate("pending@example.com"))
                .willThrow(new AuthenticationRequiredException("not approved"));

        assertThatThrownBy(() -> service.visibleModules("pending@example.com"))
                .isInstanceOf(AuthenticationRequiredException.class);
        verifyNoInteractions(roleRepository, moduleRepository);
    }

    @Test
    void propagatesAuthenticationRequiredWhenEmailIsInvalidOrBlank() {
        given(authorization.authenticate(null))
                .willThrow(new AuthenticationRequiredException("required"));
        given(authorization.authenticate("  "))
                .willThrow(new AuthenticationRequiredException("required"));
        given(authorization.authenticate("not-an-email"))
                .willThrow(new AuthenticationRequiredException("invalid"));

        assertThatThrownBy(() -> service.visibleModules(null))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.visibleModules("  "))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.visibleModules("not-an-email"))
                .isInstanceOf(AuthenticationRequiredException.class);
        verifyNoInteractions(roleRepository, moduleRepository);
    }

    private void givenApprovedActor() {
        given(authorization.authenticate(" Actor@Example.COM "))
                .willReturn(new AuthorizationContext(
                        APPROVED_USER, ModuleRole.NO_ACCESS, ScopeType.GLOBAL, AccessScope.empty()));
    }
}
