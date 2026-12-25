package com.apphouse.modules.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeType;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.model.ModuleNotFoundException;
import com.apphouse.modules.domain.model.ModuleUpdateCommand;
import com.apphouse.modules.domain.model.SystemModuleProtectedException;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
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

    private final AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final AuditLogRecorder auditLogRecorder = mock(AuditLogRecorder.class);
    private final ModuleCatalogService service = new ModuleCatalogService(
            authorization,
            moduleRepository,
            auditLogRecorder,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void listModulesWithReaderReturnsAllModulesSortedByCode() {
        givenActorWithRole(ModuleRole.READER);
        given(moduleRepository.findAll()).willReturn(
                List.of(USERS_MODULE, ACCESS_LOGS_MODULE, MODULES_MODULE));

        List<Module> modules = service.listModules(" Actor@Example.COM ");

        assertThat(modules).extracting(Module::code)
                .containsExactly("access-logs", "modules", "users");
        verify(authorization).authorizeModule(" Actor@Example.COM ", DeclaredModule.MODULES.code());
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
    void listModulesPropagatesModuleInaccessibleWhenNoRole() {
        given(authorization.authorizeModule("actor@example.com", DeclaredModule.MODULES.code()))
                .willThrow(new ModuleInaccessibleException("no access"));

        assertThatThrownBy(() -> service.listModules("actor@example.com"))
                .isInstanceOf(ModuleInaccessibleException.class);
        verify(moduleRepository, never()).findAll();
    }

    @Test
    void listModulesPropagatesAuthenticationRequiredWhenNotApproved() {
        given(authorization.authorizeModule("pending@example.com", DeclaredModule.MODULES.code()))
                .willThrow(new AuthenticationRequiredException("not approved"));

        assertThatThrownBy(() -> service.listModules("pending@example.com"))
                .isInstanceOf(AuthenticationRequiredException.class);
        verifyNoInteractions(moduleRepository);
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
        given(authorization.authorizeModule("actor@example.com", DeclaredModule.MODULES.code()))
                .willThrow(new ModuleInaccessibleException("no access"));

        assertThatThrownBy(() -> service.getModule("actor@example.com", "users"))
                .isInstanceOf(ModuleInaccessibleException.class);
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
        AuthorizationContext context = givenActorWithRole(ModuleRole.READER);
        willThrow(new WriteOperationForbiddenException("write requires ADMIN"))
                .given(authorization).requireWrite(context);

        assertThatThrownBy(() -> service.updateModule(
                        "actor@example.com",
                        "reports",
                        new ModuleUpdateCommand("Name", "Desc", true, 0)))
                .isInstanceOf(WriteOperationForbiddenException.class);
        verify(moduleRepository, never()).findByCode("reports");
        verify(moduleRepository, never()).save(any());
    }

    @Test
    void updateModuleRecordsAuditEventWithOldAndNewValuesAndNoGroup() {
        Module current = new Module(4L, "reports", "Reports", "Old", true, 7);
        givenActorWithRole(ModuleRole.ADMIN);
        given(moduleRepository.findByCode("reports")).willReturn(Optional.of(current));
        given(moduleRepository.save(any(Module.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        service.updateModule(
                "actor@example.com", "reports",
                new ModuleUpdateCommand("Sales", "New desc", false, 7));

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditLogRecorder).record(captor.capture());
        AuditEvent event = captor.getValue();
        assertThat(event.actorId()).isEqualTo(APPROVED_USER.id());
        assertThat(event.action()).isEqualTo(AuditActions.MODULE_UPDATED);
        assertThat(event.entityType()).isEqualTo(AuditEntityTypes.MODULE);
        assertThat(event.entityId()).isEqualTo(4L);
        assertThat(event.groupId()).isNull();
        assertThat(event.previousValue())
                .containsEntry("name", "Reports")
                .containsEntry("description", "Old")
                .containsEntry("active", true);
        assertThat(event.newValue())
                .containsEntry("name", "Sales")
                .containsEntry("description", "New desc")
                .containsEntry("active", false);
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void auditRecorderFailureDoesNotAlterModuleUpdate() {
        givenActorWithRole(ModuleRole.ADMIN);
        given(moduleRepository.findByCode("users")).willReturn(Optional.of(USERS_MODULE));
        given(moduleRepository.save(any(Module.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        willThrow(new RuntimeException("audit down"))
                .given(auditLogRecorder).record(any());

        Module updated = service.updateModule(
                "actor@example.com", "users",
                new ModuleUpdateCommand("Users v2", "Updated", true, 0));

        assertThat(updated.name()).isEqualTo("Users v2");
        verify(auditLogRecorder).record(any());
    }

    private AuthorizationContext givenActorWithRole(ModuleRole role) {
        AuthorizationContext context = new AuthorizationContext(
                APPROVED_USER, role, ScopeType.GLOBAL, AccessScope.empty());
        given(authorization.authorizeModule("actor@example.com", DeclaredModule.MODULES.code()))
                .willReturn(context);
        return context;
    }
}
