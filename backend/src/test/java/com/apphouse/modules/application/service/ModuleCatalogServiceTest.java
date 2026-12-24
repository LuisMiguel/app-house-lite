package com.apphouse.modules.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.model.ModuleAccessDeniedException;
import com.apphouse.modules.domain.model.ModuleNotFoundException;
import com.apphouse.modules.domain.model.ModuleUpdateCommand;
import com.apphouse.modules.domain.model.SystemModuleProtectedException;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ModuleCatalogServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");
    private static final Module MODULES_MODULE =
            new Module(1L, "modules", "Modules", "Modules module", true, 0);
    private static final Module USERS_MODULE =
            new Module(2L, "users", "Users", "Users module", true, 0);
    private static final Module ACCESS_LOGS_MODULE =
            new Module(3L, "access-logs", "Access logs", "Access logs module", false, 4);
    private static final User APPROVED_USER = new User(
            10L, "actor@example.com", "Ada", "Lovelace", UserStatus.APPROVED, null,
            NOW, NOW, null, 0);

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserModuleRoleRepository roleRepository =
            mock(UserModuleRoleRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final ModuleCatalogService service = new ModuleCatalogService(
            userRepository, roleRepository, moduleRepository);

    @Test
    void listModulesWithReaderReturnsAllModulesSortedByCode() {
        givenActorWithRole(ModuleRole.READER);
        given(moduleRepository.findAll()).willReturn(
                List.of(USERS_MODULE, ACCESS_LOGS_MODULE, MODULES_MODULE));

        List<Module> modules = service.listModules(" Actor@Example.COM ");

        assertThat(modules).extracting(Module::code)
                .containsExactly("access-logs", "modules", "users");
    }

    @Test
    void listModulesWithAdminIsAllowed() {
        givenActorWithRole(ModuleRole.ADMIN);
        given(moduleRepository.findAll()).willReturn(List.of(MODULES_MODULE));

        assertThat(service.listModules("actor@example.com"))
                .extracting(Module::code)
                .containsExactly("modules");
    }

    @Test
    void listModulesDeniedWhenRoleIsNoAccess() {
        givenActorWithRole(ModuleRole.NO_ACCESS);

        assertThatThrownBy(() -> service.listModules("actor@example.com"))
                .isInstanceOf(ModuleAccessDeniedException.class);
        verify(moduleRepository, never()).findAll();
    }

    @Test
    void listModulesDeniedWhenRoleRowIsMissing() {
        givenActorWithRoleRows(List.of());

        assertThatThrownBy(() -> service.listModules("actor@example.com"))
                .isInstanceOf(ModuleAccessDeniedException.class);
    }

    @Test
    void listModulesDeniedWhenModulesModuleDoesNotExist() {
        given(userRepository.findByEmail("actor@example.com"))
                .willReturn(Optional.of(APPROVED_USER));
        given(moduleRepository.findByCode(DeclaredModule.MODULES.code()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> service.listModules("actor@example.com"))
                .isInstanceOf(ModuleAccessDeniedException.class);
        verify(moduleRepository, never()).findAll();
    }

    @Test
    void listModulesDeniedWhenUserIsNotApproved() {
        User pending = new User(
                11L, "pending@example.com", "Ada", "Lovelace", UserStatus.PENDING, null,
                NOW, null, null, 0);
        given(userRepository.findByEmail("pending@example.com"))
                .willReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.listModules("pending@example.com"))
                .isInstanceOf(ModuleAccessDeniedException.class);
        verifyNoInteractions(moduleRepository, roleRepository);
    }

    @Test
    void listModulesDeniedWhenUserDoesNotExist() {
        given(userRepository.findByEmail("missing@example.com")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.listModules("missing@example.com"))
                .isInstanceOf(ModuleAccessDeniedException.class);
        verifyNoInteractions(moduleRepository, roleRepository);
    }

    @Test
    void listModulesDeniedWhenEmailIsInvalidOrBlank() {
        assertThatThrownBy(() -> service.listModules(null))
                .isInstanceOf(ModuleAccessDeniedException.class);
        assertThatThrownBy(() -> service.listModules("   "))
                .isInstanceOf(ModuleAccessDeniedException.class);
        assertThatThrownBy(() -> service.listModules("not-an-email"))
                .isInstanceOf(ModuleAccessDeniedException.class);
        verifyNoInteractions(userRepository, moduleRepository, roleRepository);
    }

    @Test
    void getModuleReturnsRequestedModuleWithReader() {
        givenActorWithRole(ModuleRole.READER);
        given(moduleRepository.findByCode("users")).willReturn(Optional.of(USERS_MODULE));

        Module result = service.getModule("actor@example.com", "users");

        assertThat(result).isEqualTo(USERS_MODULE);
    }

    @Test
    void getModuleMissingThrowsNotFound() {
        givenActorWithRole(ModuleRole.ADMIN);
        given(moduleRepository.findByCode("missing")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getModule("actor@example.com", "missing"))
                .isInstanceOf(ModuleNotFoundException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void getModuleDeniedWithoutAccess() {
        givenActorWithRole(ModuleRole.NO_ACCESS);

        assertThatThrownBy(() -> service.getModule("actor@example.com", "users"))
                .isInstanceOf(ModuleAccessDeniedException.class);
        verify(moduleRepository, never()).findByCode("users");
    }

    @Test
    void updateModuleWithAdminPersistsReceivedVersionAndKeepsIdAndCode() {
        Module current = new Module(4L, "reports", "Reports", "Old", true, 7);
        givenActorWithRole(ModuleRole.ADMIN);
        given(moduleRepository.findByCode("reports")).willReturn(Optional.of(current));
        given(moduleRepository.save(any(Module.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        Module result = service.updateModule(
                "actor@example.com",
                "reports",
                new ModuleUpdateCommand("Sales reports", "New desc", true, 3));

        ArgumentCaptor<Module> captor = ArgumentCaptor.forClass(Module.class);
        verify(moduleRepository).save(captor.capture());
        Module saved = captor.getValue();
        assertThat(saved.id()).isEqualTo(4L);
        assertThat(saved.code()).isEqualTo("reports");
        assertThat(saved.name()).isEqualTo("Sales reports");
        assertThat(saved.description()).isEqualTo("New desc");
        assertThat(saved.active()).isTrue();
        assertThat(saved.version()).isEqualTo(3);
        assertThat(result).isEqualTo(saved);
    }

    @Test
    void updateModuleDeactivatesBusinessModule() {
        Module current = new Module(5L, "reports", "Reports", "Desc", true, 0);
        givenActorWithRole(ModuleRole.ADMIN);
        given(moduleRepository.findByCode("reports")).willReturn(Optional.of(current));
        given(moduleRepository.save(any(Module.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        Module result = service.updateModule(
                "actor@example.com",
                "reports",
                new ModuleUpdateCommand("Reports", "Desc", false, 0));

        assertThat(result.active()).isFalse();
        assertThat(result.code()).isEqualTo("reports");
    }

    @Test
    void updateModuleReactivatesInactiveBusinessModule() {
        Module current = new Module(5L, "reports", "Reports", "Desc", false, 2);
        givenActorWithRole(ModuleRole.ADMIN);
        given(moduleRepository.findByCode("reports")).willReturn(Optional.of(current));
        given(moduleRepository.save(any(Module.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        Module result = service.updateModule(
                "actor@example.com",
                "reports",
                new ModuleUpdateCommand("Reports", "Desc", true, 2));

        assertThat(result.active()).isTrue();
    }

    @Test
    void updateModuleAllowsEditingSystemModuleWithoutDeactivating() {
        givenActorWithRole(ModuleRole.ADMIN);
        given(moduleRepository.findByCode("users")).willReturn(Optional.of(USERS_MODULE));
        given(moduleRepository.save(any(Module.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        Module result = service.updateModule(
                "actor@example.com",
                "users",
                new ModuleUpdateCommand("Users v2", "Updated", true, 0));

        assertThat(result.name()).isEqualTo("Users v2");
        assertThat(result.active()).isTrue();
        assertThat(result.code()).isEqualTo("users");
    }

    @Test
    void updateModuleDeactivatingSystemModuleThrowsSystemProtected() {
        givenActorWithRole(ModuleRole.ADMIN);
        given(moduleRepository.findByCode("users")).willReturn(Optional.of(USERS_MODULE));

        assertThatThrownBy(() -> service.updateModule(
                        "actor@example.com",
                        "users",
                        new ModuleUpdateCommand("Users", "Desc", false, 0)))
                .isInstanceOf(SystemModuleProtectedException.class)
                .hasMessageContaining("users");
        verify(moduleRepository, never()).save(any());
    }

    @Test
    void updateModuleMissingThrowsNotFound() {
        givenActorWithRole(ModuleRole.ADMIN);
        given(moduleRepository.findByCode("missing")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateModule(
                        "actor@example.com",
                        "missing",
                        new ModuleUpdateCommand("Name", "Desc", true, 0)))
                .isInstanceOf(ModuleNotFoundException.class);
        verify(moduleRepository, never()).save(any());
    }

    @Test
    void updateModuleDeniedForReader() {
        givenActorWithRole(ModuleRole.READER);

        assertThatThrownBy(() -> service.updateModule(
                        "actor@example.com",
                        "reports",
                        new ModuleUpdateCommand("Name", "Desc", true, 0)))
                .isInstanceOf(ModuleAccessDeniedException.class);
        verify(moduleRepository, never()).findByCode("reports");
        verify(moduleRepository, never()).save(any());
    }

    private void givenActorWithRole(ModuleRole role) {
        givenActorWithRoleRows(List.of(new UserModuleRole(10L, MODULES_MODULE.id(), role)));
    }

    private void givenActorWithRoleRows(List<UserModuleRole> roles) {
        given(userRepository.findByEmail("actor@example.com"))
                .willReturn(Optional.of(APPROVED_USER));
        given(moduleRepository.findByCode(DeclaredModule.MODULES.code()))
                .willReturn(Optional.of(MODULES_MODULE));
        given(roleRepository.findByUserId(10L)).willReturn(roles);
    }
}
