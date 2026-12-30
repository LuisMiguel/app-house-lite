package com.apphouse.mailbox.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.application.service.AuthorizationService;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.CreateMailAccountCommand;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountHasDataException;
import com.apphouse.mailbox.domain.model.MailAccountInvalidStateException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountPage;
import com.apphouse.mailbox.domain.model.MailAccountQuery;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.UpdateMailAccountCommand;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAccountUsagePort;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MailAccountServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Module MAILBOX_MODULE =
            new Module(50L, "mailbox", "Mailbox", "Mailbox module", true, 0);

    private static final Group ROOT = group(1L, "root", null);
    private static final Group TEAM = group(2L, "team", 1L);
    private static final Group CHILD = group(3L, "child", 2L);
    private static final Group OUTSIDE = group(4L, "outside", 1L);

    private final UserRepository userRepository = mock(UserRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final UserModuleRoleRepository roleRepository =
            mock(UserModuleRoleRepository.class);
    private final GroupRepository groupRepository = mock(GroupRepository.class);
    private final MailAccountRepository repository = mock(MailAccountRepository.class);
    private final MailAccountUsagePort usagePort = mock(MailAccountUsagePort.class);
    private final TokenCipher tokenCipher = mock(TokenCipher.class);
    private final GoogleOAuthPort googleOAuthPort = mock(GoogleOAuthPort.class);
    private final AuditLogRecorder auditLogRecorder = mock(AuditLogRecorder.class);
    private final AuthorizationService authorization = new AuthorizationService(
            userRepository, moduleRepository, roleRepository, groupRepository);
    private final MailAccountService service = new MailAccountService(
            repository, usagePort, tokenCipher, googleOAuthPort, authorization,
            auditLogRecorder, CLOCK);

    private User admin;
    private User reader;
    private User noAccess;
    private User noRole;
    private User pending;
    private User noGroupAdmin;
    private User outsideAdmin;
    private User rootAdmin;

    @BeforeEach
    void setUp() {
        Map<Long, Module> modules = Map.of(MAILBOX_MODULE.id(), MAILBOX_MODULE);
        given(moduleRepository.findByCode("mailbox"))
                .willAnswer(invocation -> Optional.ofNullable(modules.get(50L)));
        given(moduleRepository.findByCode(any()))
                .willAnswer(invocation -> "mailbox".equals(invocation.getArgument(0))
                        ? Optional.of(MAILBOX_MODULE)
                        : Optional.empty());

        Map<Long, Group> groups = new LinkedHashMap<>();
        groups.put(ROOT.id(), ROOT);
        groups.put(TEAM.id(), TEAM);
        groups.put(CHILD.id(), CHILD);
        groups.put(OUTSIDE.id(), OUTSIDE);
        given(groupRepository.findById(any()))
                .willAnswer(invocation -> Optional.ofNullable(groups.get(invocation.getArgument(0))));
        given(groupRepository.findRoot()).willReturn(Optional.of(ROOT));
        Map<Long, List<Group>> subtrees = Map.of(
                ROOT.id(), List.of(ROOT, TEAM, CHILD, OUTSIDE),
                TEAM.id(), List.of(TEAM, CHILD),
                CHILD.id(), List.of(CHILD),
                OUTSIDE.id(), List.of(OUTSIDE));
        given(groupRepository.findSubtreeIncludingSelf(any()))
                .willAnswer(invocation -> subtrees.get(invocation.getArgument(0)));

        admin = saveUser(10L, "admin@example.com", UserStatus.APPROVED, TEAM.id());
        reader = saveUser(11L, "reader@example.com", UserStatus.APPROVED, TEAM.id());
        noAccess = saveUser(12L, "noaccess@example.com", UserStatus.APPROVED, TEAM.id());
        noRole = saveUser(13L, "norole@example.com", UserStatus.APPROVED, TEAM.id());
        pending = saveUser(14L, "pending@example.com", UserStatus.PENDING, TEAM.id());
        noGroupAdmin = saveUser(15L, "nogroup@example.com", UserStatus.APPROVED, null);
        outsideAdmin = saveUser(16L, "outside@example.com", UserStatus.APPROVED, OUTSIDE.id());
        rootAdmin = saveUser(17L, "root@example.com", UserStatus.APPROVED, ROOT.id());

        assign(admin.id(), ModuleRole.ADMIN);
        assign(reader.id(), ModuleRole.READER);
        assign(noAccess.id(), ModuleRole.NO_ACCESS);
        assign(pending.id(), ModuleRole.ADMIN);
        assign(noGroupAdmin.id(), ModuleRole.ADMIN);
        assign(outsideAdmin.id(), ModuleRole.ADMIN);
        assign(rootAdmin.id(), ModuleRole.ADMIN);

        given(repository.save(any(MailAccount.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createAccountPersistsPendingAuthWithAuditWithoutSensitiveData() {
        given(repository.save(any(MailAccount.class))).willAnswer(invocation -> {
            MailAccount input = invocation.getArgument(0);
            return new MailAccount(
                    100L, input.name(), input.email(), input.description(), input.groupId(),
                    input.status(), input.refreshTokenEncrypted(), input.connectedAt(),
                    input.lastErrorAt(), input.lastErrorMessage(), input.createdAt(),
                    input.version());
        });

        MailAccount created = service.createAccount(
                admin.email(),
                new CreateMailAccountCommand(
                        "Team mail", " Team@Example.com ", " Team description ", CHILD.id()));

        assertThat(created.id()).isEqualTo(100L);
        assertThat(created.name()).isEqualTo("Team mail");
        assertThat(created.groupId()).isEqualTo(CHILD.id());
        assertThat(created.status()).isEqualTo(MailAccountStatus.PENDING_AUTH);
        assertThat(created.email()).isEqualTo("team@example.com");
        assertThat(created.description()).isEqualTo("Team description");
        assertThat(created.refreshTokenEncrypted()).isNull();
        assertThat(created.createdAt()).isEqualTo(NOW);
        assertThat(created.version()).isZero();

        AuditEvent event = capturedSingleAudit();
        assertThat(event.actorId()).isEqualTo(admin.id());
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_ACCOUNT_CREATED);
        assertThat(event.entityType()).isEqualTo(AuditEntityTypes.MAIL_ACCOUNT);
        assertThat(event.entityId()).isEqualTo(100L);
        assertThat(event.groupId()).isEqualTo(CHILD.id());
        assertThat(event.previousValue()).isNull();
        assertThat(event.newValue())
                .containsEntry("name", "Team mail")
                .containsEntry("groupId", CHILD.id())
                .containsEntry("status", "PENDING_AUTH")
                .doesNotContainKeys("email", "description", "refreshTokenEncrypted", "token");
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void createAccountEnforcesRoleScopeAndPrecedence() {
        CreateMailAccountCommand command =
                new CreateMailAccountCommand("Mail", "mail@example.com", null, CHILD.id());

        assertThatThrownBy(() -> service.createAccount(pending.email(), command))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.createAccount(noRole.email(), command))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.createAccount(noAccess.email(), command))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.createAccount(
                admin.email(),
                new CreateMailAccountCommand("Mail", "mail@example.com", null, OUTSIDE.id())))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.createAccount(
                admin.email(),
                new CreateMailAccountCommand("Mail", "mail@example.com", null, 999L)))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.createAccount(reader.email(), command))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.createAccount(noGroupAdmin.email(), command))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.createAccount(rootAdmin.email(),
                new CreateMailAccountCommand(" ", "mail@example.com", null, CHILD.id())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createAccount(rootAdmin.email(),
                new CreateMailAccountCommand("Mail", "not-an-email", null, CHILD.id())))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(repository, auditLogRecorder);
    }

    @Test
    void listAccountsDelegatesVisibleGroupsAndPagination() {
        MailAccountPage page = new MailAccountPage(
                List.of(account(1L, "A", CHILD.id(), MailAccountStatus.CONNECTED, "enc")),
                0, 20, 1, 1);
        given(repository.findVisiblePage(Set.of(TEAM.id(), CHILD.id()), 0, 20))
                .willReturn(page);

        MailAccountPage result =
                service.listAccounts(reader.email(), new MailAccountQuery(0, 20));

        assertThat(result).isSameAs(page);
        verify(repository).findVisiblePage(Set.of(TEAM.id(), CHILD.id()), 0, 20);
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void listAccountsRejectsMissingQueryAndInvalidAccess() {
        assertThatThrownBy(() -> service.listAccounts(reader.email(), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAccounts(pending.email(), new MailAccountQuery(0, 20)))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.listAccounts(noRole.email(), new MailAccountQuery(0, 20)))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.listAccounts(
                noGroupAdmin.email(), new MailAccountQuery(0, 20)))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.listAccounts(
                noAccess.email(), new MailAccountQuery(0, 20)))
                .isInstanceOf(ModuleInaccessibleException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void getAccountReturnsVisibleAndRejectsMissingOrOutOfScope() {
        MailAccount visible = account(1L, "A", CHILD.id(), MailAccountStatus.CONNECTED, "enc");
        MailAccount outside = account(2L, "B", OUTSIDE.id(), MailAccountStatus.CONNECTED, "enc");
        given(repository.findById(1L)).willReturn(Optional.of(visible));
        given(repository.findById(2L)).willReturn(Optional.of(outside));

        assertThat(service.getAccount(reader.email(), 1L)).isSameAs(visible);
        assertThatThrownBy(() -> service.getAccount(admin.email(), 2L))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.getAccount(admin.email(), 99L))
                .isInstanceOf(MailAccountNotFoundException.class);
        assertThatThrownBy(() -> service.getAccount(admin.email(), null))
                .isInstanceOf(MailAccountNotFoundException.class);
        assertThatThrownBy(() -> service.getAccount(noRole.email(), 1L))
                .isInstanceOf(ModuleInaccessibleException.class);
    }

    @Test
    void updateAccountRenamesAndChangesStatusWithAudit() {
        MailAccount target = account(1L, "Old", CHILD.id(), MailAccountStatus.CONNECTED, "enc");
        given(repository.findById(1L)).willReturn(Optional.of(target));
        given(repository.save(any(MailAccount.class))).willAnswer(invocation -> {
            MailAccount input = invocation.getArgument(0);
            return new MailAccount(
                    input.id(), input.name(), input.email(), input.description(), input.groupId(),
                    input.status(), input.refreshTokenEncrypted(), input.connectedAt(),
                    input.lastErrorAt(), input.lastErrorMessage(), input.createdAt(),
                    input.version() + 1);
        });

        MailAccount updated = service.updateAccount(
                admin.email(), 1L,
                new UpdateMailAccountCommand(
                        "New", " New description ", MailAccountStatus.DISABLED, 3));

        assertThat(updated.name()).isEqualTo("New");
        assertThat(updated.email()).isEqualTo(target.email());
        assertThat(updated.description()).isEqualTo("New description");
        assertThat(updated.status()).isEqualTo(MailAccountStatus.DISABLED);
        assertThat(updated.version()).isEqualTo(4);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_ACCOUNT_UPDATED);
        assertThat(event.entityId()).isEqualTo(1L);
        assertThat(event.groupId()).isEqualTo(CHILD.id());
        assertThat(event.previousValue())
                .containsEntry("name", "Old")
                .containsEntry("status", "CONNECTED");
        assertThat(event.newValue())
                .containsEntry("name", "New")
                .containsEntry("status", "DISABLED");
        assertThat(event.previousValue().keySet()).doesNotContain("email", "token");
    }

    @Test
    void updateAccountKeepsStatusWhenNullAndRejectsInvalidTransitionAndAccess() {
        MailAccount target = account(1L, "Old", CHILD.id(), MailAccountStatus.PENDING_AUTH, null);
        given(repository.findById(1L)).willReturn(Optional.of(target));

        MailAccount renamed = service.updateAccount(
                admin.email(), 1L,
                new UpdateMailAccountCommand("Renamed", null, null, 0));
        assertThat(renamed.status()).isEqualTo(MailAccountStatus.PENDING_AUTH);
        assertThat(renamed.name()).isEqualTo("Renamed");
        assertThat(renamed.description()).isNull();
        assertThat(renamed.email()).isEqualTo(target.email());

        assertThatThrownBy(() -> service.updateAccount(
                admin.email(), 1L,
                new UpdateMailAccountCommand("Renamed", null, MailAccountStatus.CONNECTED, 1)))
                .isInstanceOf(MailAccountInvalidStateException.class);
        assertThatThrownBy(() -> service.updateAccount(
                reader.email(), 1L,
                new UpdateMailAccountCommand("Renamed", null, null, 1)))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.updateAccount(
                admin.email(), 999L,
                new UpdateMailAccountCommand("Renamed", null, null, 1)))
                .isInstanceOf(MailAccountNotFoundException.class);

        MailAccount outside = account(2L, "B", OUTSIDE.id(), MailAccountStatus.CONNECTED, "enc");
        given(repository.findById(2L)).willReturn(Optional.of(outside));
        assertThatThrownBy(() -> service.updateAccount(
                admin.email(), 2L,
                new UpdateMailAccountCommand("New", null, null, 1)))
                .isInstanceOf(ScopeViolationException.class);
    }

    @Test
    void deleteAccountWithDataReturnsConflictWithoutChanges() {
        MailAccount target = account(1L, "Mail", CHILD.id(), MailAccountStatus.CONNECTED, "enc");
        given(repository.findById(1L)).willReturn(Optional.of(target));
        given(usagePort.hasData(1L)).willReturn(true);

        assertThatThrownBy(() -> service.deleteAccount(admin.email(), 1L))
                .isInstanceOf(MailAccountHasDataException.class);

        verifyNoInteractions(tokenCipher, googleOAuthPort, auditLogRecorder);
        verify(repository, never()).deleteById(any());
    }

    @Test
    void deleteAccountRevokesTokenBestEffortAndAudits() {
        MailAccount target = account(1L, "Mail", CHILD.id(), MailAccountStatus.CONNECTED, "enc");
        given(repository.findById(1L)).willReturn(Optional.of(target));
        given(usagePort.hasData(1L)).willReturn(false);
        given(tokenCipher.decrypt("enc")).willReturn("plain-refresh-token");

        service.deleteAccount(admin.email(), 1L);

        verify(tokenCipher).decrypt("enc");
        verify(googleOAuthPort).revokeToken("plain-refresh-token");
        verify(repository).deleteById(1L);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_ACCOUNT_DELETED);
        assertThat(event.entityId()).isEqualTo(1L);
        assertThat(event.groupId()).isEqualTo(CHILD.id());
        assertThat(event.previousValue())
                .containsEntry("name", "Mail")
                .containsEntry("groupId", CHILD.id())
                .containsEntry("status", "CONNECTED");
        assertThat(event.newValue()).isNull();
    }

    @Test
    void deleteAccountWithoutTokenDoesNotCallCipherOrRevoke() {
        MailAccount target = account(1L, "Mail", CHILD.id(), MailAccountStatus.PENDING_AUTH, null);
        given(repository.findById(1L)).willReturn(Optional.of(target));
        given(usagePort.hasData(1L)).willReturn(false);

        service.deleteAccount(admin.email(), 1L);

        verify(repository).deleteById(1L);
        verifyNoInteractions(tokenCipher, googleOAuthPort);
    }

    @Test
    void deleteAccountContinuesWhenTokenRevocationOrCipherFails() {
        MailAccount target = account(1L, "Mail", CHILD.id(), MailAccountStatus.CONNECTED, "enc");
        given(repository.findById(1L)).willReturn(Optional.of(target));
        given(usagePort.hasData(1L)).willReturn(false);
        given(tokenCipher.decrypt("enc")).willReturn("plain-refresh-token");
        doThrow(new IllegalStateException("google down"))
                .when(googleOAuthPort).revokeToken("plain-refresh-token");

        service.deleteAccount(admin.email(), 1L);
        verify(repository).deleteById(1L);

        MailAccount second = account(2L, "Mail 2", CHILD.id(),
                MailAccountStatus.CONNECTED, "broken-cipher");
        given(repository.findById(2L)).willReturn(Optional.of(second));
        given(tokenCipher.decrypt("broken-cipher"))
                .willThrow(new IllegalStateException("bad cipher"));

        service.deleteAccount(admin.email(), 2L);
        verify(repository).deleteById(2L);
    }

    @Test
    void deleteAccountEnforcesAccessAndAuditFailureDoesNotRollback() {
        MailAccount target = account(1L, "Mail", CHILD.id(), MailAccountStatus.CONNECTED, "enc");
        given(repository.findById(1L)).willReturn(Optional.of(target));
        given(usagePort.hasData(1L)).willReturn(false);
        given(tokenCipher.decrypt("enc")).willReturn("plain-refresh-token");
        doThrow(new IllegalStateException("audit down"))
                .when(auditLogRecorder).record(any(AuditEvent.class));

        service.deleteAccount(admin.email(), 1L);
        verify(repository).deleteById(1L);

        assertThatThrownBy(() -> service.deleteAccount(reader.email(), 1L))
                .isInstanceOf(WriteOperationForbiddenException.class);
        MailAccount outside = account(2L, "B", OUTSIDE.id(), MailAccountStatus.CONNECTED, "enc");
        given(repository.findById(2L)).willReturn(Optional.of(outside));
        assertThatThrownBy(() -> service.deleteAccount(admin.email(), 2L))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.deleteAccount(admin.email(), 999L))
                .isInstanceOf(MailAccountNotFoundException.class);
    }

    @Test
    void createAccountAuditFailureDoesNotRevertOperation() {
        doThrow(new IllegalStateException("audit down"))
                .when(auditLogRecorder).record(any(AuditEvent.class));

        MailAccount created = service.createAccount(
                admin.email(),
                new CreateMailAccountCommand("Team mail", "team@example.com", null, CHILD.id()));

        assertThat(created.name()).isEqualTo("Team mail");
        verify(repository).save(any(MailAccount.class));
    }

    @Test
    void createAccountUsesConfiguredClockAndGroupScope() {
        MailAccount created = service.createAccount(
                rootAdmin.email(),
                new CreateMailAccountCommand("Root mail", "root.mail@example.com", null,
                        OUTSIDE.id()));

        assertThat(created.groupId()).isEqualTo(OUTSIDE.id());
        assertThat(created.createdAt()).isEqualTo(NOW);
        verify(repository).save(any(MailAccount.class));
    }

    private AuditEvent capturedSingleAudit() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditLogRecorder).record(captor.capture());
        return captor.getValue();
    }

    private User saveUser(Long id, String email, UserStatus status, Long groupId) {
        User user = new User(
                id, email, "Test", "User", status, groupId, NOW,
                status == UserStatus.APPROVED ? NOW : null, null, 0);
        given(userRepository.findByEmail(email)).willReturn(Optional.of(user));
        return user;
    }

    private void assign(Long userId, ModuleRole role) {
        given(roleRepository.findByUserId(eq(userId)))
                .willReturn(List.of(new UserModuleRole(userId, MAILBOX_MODULE.id(), role)));
    }

    private static Group group(Long id, String name, Long parentId) {
        return new Group(id, name, "desc", parentId, NOW);
    }

    private static MailAccount account(
            Long id, String name, Long groupId, MailAccountStatus status, String token) {
        return new MailAccount(
                id, name, "account" + id + "@example.com", null, groupId, status, token, null,
                null, null, NOW, 0);
    }
}
