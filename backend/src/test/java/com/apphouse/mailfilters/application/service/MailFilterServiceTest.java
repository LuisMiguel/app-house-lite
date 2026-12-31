package com.apphouse.mailfilters.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.clearInvocations;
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
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.mailfilters.domain.model.AttachmentCriteria;
import com.apphouse.mailfilters.domain.model.CreateMailFilterCommand;
import com.apphouse.mailfilters.domain.model.InvalidFilterCriteriaException;
import com.apphouse.mailfilters.domain.model.InvalidPeriodicityException;
import com.apphouse.mailfilters.domain.model.InvalidRegexException;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterAccountDisabledException;
import com.apphouse.mailfilters.domain.model.MailFilterAccountOption;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterLimits;
import com.apphouse.mailfilters.domain.model.MailFilterNameDuplicatedException;
import com.apphouse.mailfilters.domain.model.MailFilterNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterPage;
import com.apphouse.mailfilters.domain.model.MailFilterQuery;
import com.apphouse.mailfilters.domain.model.MailFilterSettings;
import com.apphouse.mailfilters.domain.model.MailFilterView;
import com.apphouse.mailfilters.domain.model.MailFilterViewPage;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.ProcessorNotFoundException;
import com.apphouse.mailfilters.domain.model.ProcessorPassword;
import com.apphouse.mailfilters.domain.model.ProcessorPasswordChange;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.model.UpdateMailFilterCommand;
import com.apphouse.mailfilters.domain.port.out.GroupNameLookup;
import com.apphouse.mailfilters.domain.port.out.MailFilterHistoryPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessorCatalog;
import com.apphouse.mailfilters.domain.service.MailMatcher;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.Clock;
import java.time.Duration;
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
import org.slf4j.LoggerFactory;

class MailFilterServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Module MAIL_FILTERS_MODULE =
            new Module(51L, "mail-filters", "Mail filters", "Mail filters module", true, 0);

    private static final Group ROOT = group(1L, "root", null);
    private static final Group TEAM = group(2L, "team", 1L);
    private static final Group CHILD = group(3L, "child", 2L);
    private static final Group OUTSIDE = group(4L, "outside", 1L);

    private final UserRepository userRepository = mock(UserRepository.class);
    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final UserModuleRoleRepository roleRepository =
            mock(UserModuleRoleRepository.class);
    private final GroupRepository groupRepository = mock(GroupRepository.class);
    private final MailFilterRepository repository = mock(MailFilterRepository.class);
    private final MailFilterHistoryPort historyPort = mock(MailFilterHistoryPort.class);
    private final MailAccountRepository accountRepository = mock(MailAccountRepository.class);
    private final GroupNameLookup groupNameLookup = mock(GroupNameLookup.class);
    private final MailMatcher mailMatcher = mock(MailMatcher.class);
    private final MailProcessorCatalog catalog = mock(MailProcessorCatalog.class);
    private final MailFilterSettings settings =
            new MailFilterSettings(5, 200, Duration.ofMillis(100));
    private final AuditLogRecorder auditLogRecorder = mock(AuditLogRecorder.class);
    private final TokenCipher tokenCipher = mock(TokenCipher.class);
    private final AuthorizationService authorization = new AuthorizationService(
            userRepository, moduleRepository, roleRepository, groupRepository);
    private final MailFilterService service = new MailFilterService(
            repository,
            historyPort,
            accountRepository,
            groupNameLookup,
            mailMatcher,
            catalog,
            settings,
            authorization,
            auditLogRecorder,
            tokenCipher,
            CLOCK);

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
        given(moduleRepository.findByCode(any()))
                .willAnswer(invocation -> "mail-filters".equals(invocation.getArgument(0))
                        ? Optional.of(MAIL_FILTERS_MODULE)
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

        Map<Long, MailAccount> accounts = new LinkedHashMap<>();
        accounts.put(10L, account(10L, CHILD.id(), MailAccountStatus.CONNECTED));
        accounts.put(20L, account(20L, OUTSIDE.id(), MailAccountStatus.CONNECTED));
        accounts.put(30L, account(30L, CHILD.id(), MailAccountStatus.DISABLED));
        accounts.put(40L, account(40L, TEAM.id(), MailAccountStatus.CONNECTED));
        given(accountRepository.findById(any()))
                .willAnswer(invocation -> Optional.ofNullable(accounts.get(invocation.getArgument(0))));

        given(accountRepository.findVisibleByGroupIds(any())).willReturn(List.of());
        given(groupNameLookup.findNamesByIds(any())).willReturn(Map.of());
        given(catalog.contains(any())).willAnswer(invocation ->
                Set.of("EXAMPLE_A", "EXAMPLE_B").contains(invocation.getArgument(0)));
        given(catalog.codes()).willReturn(List.of("EXAMPLE_A", "EXAMPLE_B"));
        given(repository.save(any(MailFilter.class))).willAnswer(invocation -> {
            MailFilter input = invocation.getArgument(0);
            return new MailFilter(
                    input.id() == null ? 100L : input.id(),
                    input.accountId(),
                    input.name(),
                    input.description(),
                    input.criteria(),
                    input.processorCode(),
                    input.processorPasswordEncrypted(),
                    input.periodicityMinutes(),
                    input.active(),
                    input.deleted(),
                    input.createdAt(),
                    input.version());
        });
    }

    @Test
    void createFilterPersistsInactiveWithAuditAndOwnerGroup() {
        MailFilterView created = service.createFilter(admin.email(), createCommand("Factura luz"));

        assertThat(created.filter().id()).isEqualTo(100L);
        assertThat(created.filter().accountId()).isEqualTo(10L);
        assertThat(created.filter().active()).isFalse();
        assertThat(created.filter().deleted()).isFalse();
        assertThat(created.filter().version()).isZero();
        assertThat(created.filter().createdAt()).isEqualTo(NOW);
        assertThat(created.groupId()).isEqualTo(CHILD.id());
        verify(repository).existsVisibleName(10L, "Factura luz", null);

        AuditEvent event = capturedSingleAudit();
        assertThat(event.actorId()).isEqualTo(admin.id());
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_FILTER_CREATED);
        assertThat(event.entityType()).isEqualTo(AuditEntityTypes.MAIL_FILTER);
        assertThat(event.entityId()).isEqualTo(100L);
        assertThat(event.groupId()).isEqualTo(CHILD.id());
        assertThat(event.previousValue()).isNull();
        assertThat(event.newValue())
                .containsEntry("name", "Factura luz")
                .containsEntry("accountId", 10L)
                .containsEntry("processorCode", "EXAMPLE_A")
                .containsEntry("hasProcessorPassword", false)
                .containsEntry("periodicityMinutes", 5)
                .containsEntry("active", false)
                .containsKeys("criteria");
        assertThat(event.newValue()).doesNotContainKeys("body", "content", "subjectValue");
        assertThat(event.occurredAt()).isEqualTo(NOW);
        verify(tokenCipher, never()).encrypt(any());
    }

    @Test
    void createFilterEncryptsProcessorPasswordAndAuditsOnlyPresence() {
        String sentinel = "centinela-secreto-123";
        given(tokenCipher.encrypt(sentinel)).willReturn("cifrado-" + sentinel);
        CreateMailFilterCommand command = new CreateMailFilterCommand(
                "Factura luz", "desc", 10L, createCriteria(), "EXAMPLE_A", 5,
                ProcessorPasswordChange.replace(new ProcessorPassword(sentinel)));

        MailFilterView created = service.createFilter(admin.email(), command);

        assertThat(created.filter().hasProcessorPassword()).isTrue();
        assertThat(created.filter().processorPasswordEncrypted())
                .isEqualTo("cifrado-" + sentinel);
        assertThat(created.filter().toString()).doesNotContain(sentinel);
        verify(tokenCipher).encrypt(sentinel);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.newValue()).containsEntry("hasProcessorPassword", true);
        assertThat(event.newValue().values())
                .noneMatch(value -> String.valueOf(value).contains(sentinel));
        assertThat(event.newValue().values())
                .noneMatch(value -> String.valueOf(value).contains("cifrado-"));
    }

    @Test
    void updateFilterKeepsReplacesAndClearsProcessorPassword() {
        String previous = "cifrado-previo-centinela";
        String sentinel = "centinela-nuevo-456";
        MailFilter target = filterWithPassword(1L, 10L, previous);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));

        MailFilterView kept = service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura luz", "desc", 10L, createCriteria(), "EXAMPLE_A", 5,
                        ProcessorPasswordChange.KEEP, 0));
        assertThat(kept.filter().processorPasswordEncrypted()).isEqualTo(previous);
        verify(tokenCipher, never()).encrypt(any());
        AuditEvent keptAudit = capturedSingleAudit();
        assertThat(keptAudit.previousValue()).containsEntry("hasProcessorPassword", true);
        assertThat(keptAudit.newValue()).containsEntry("hasProcessorPassword", true);
        assertThat(keptAudit.newValue().values())
                .noneMatch(value -> String.valueOf(value).contains(previous));

        clearInvocations(auditLogRecorder);
        given(tokenCipher.encrypt(sentinel)).willReturn("cifrado-" + sentinel);
        MailFilterView replaced = service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura luz", "desc", 10L, createCriteria(), "EXAMPLE_A", 5,
                        ProcessorPasswordChange.replace(sentinel), 1));
        assertThat(replaced.filter().processorPasswordEncrypted())
                .isEqualTo("cifrado-" + sentinel);
        verify(tokenCipher).encrypt(sentinel);
        assertThat(replaced.filter().toString()).doesNotContain(sentinel);

        clearInvocations(auditLogRecorder);
        MailFilterView cleared = service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura luz", "desc", 10L, createCriteria(), "EXAMPLE_A", 5,
                        ProcessorPasswordChange.CLEAR, 2));
        assertThat(cleared.filter().hasProcessorPassword()).isFalse();
        assertThat(cleared.filter().processorPasswordEncrypted()).isNull();
        AuditEvent clearedAudit = capturedSingleAudit();
        assertThat(clearedAudit.previousValue()).containsEntry("hasProcessorPassword", true);
        assertThat(clearedAudit.newValue()).containsEntry("hasProcessorPassword", false);
    }

    @Test
    void updateFilterEncryptsNewPasswordAndAuditsPresenceOnly() {
        String sentinel = "centinela-nuevo-789";
        given(tokenCipher.encrypt(sentinel)).willReturn("cifrado-" + sentinel);
        MailFilter target = filter(1L, 10L, false);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));

        MailFilterView updated = service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura luz", "desc", 10L, createCriteria(), "EXAMPLE_A", 5,
                        ProcessorPasswordChange.replace(new ProcessorPassword(sentinel)), 0));

        assertThat(updated.filter().processorPasswordEncrypted())
                .isEqualTo("cifrado-" + sentinel);
        verify(tokenCipher).encrypt(sentinel);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.previousValue()).containsEntry("hasProcessorPassword", false);
        assertThat(event.newValue()).containsEntry("hasProcessorPassword", true);
        assertThat(event.newValue().values())
                .noneMatch(value -> String.valueOf(value).contains(sentinel));
        assertThat(event.newValue().values())
                .noneMatch(value -> String.valueOf(value).contains("cifrado-"));
    }

    @Test
    void updateFilterLogsOnlyExceptionClassWhenEncryptionFails() {
        String sentinel = "centinela-fallo-000";
        given(tokenCipher.encrypt(sentinel))
                .willThrow(new IllegalStateException("fallo de cifrado"));
        MailFilter target = filter(1L, 10L, false);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));

        ch.qos.logback.classic.Logger logger =
                (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(MailFilterService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            assertThatThrownBy(() -> service.updateFilter(
                    admin.email(), 1L,
                    new UpdateMailFilterCommand(
                            "Factura luz", "desc", 10L, createCriteria(), "EXAMPLE_A", 5,
                            ProcessorPasswordChange.replace(sentinel), 0)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("fallo de cifrado");
        } finally {
            logger.detachAppender(appender);
        }
        assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                .anySatisfy(message -> {
                    assertThat(message).contains("IllegalStateException");
                    assertThat(message).doesNotContain(sentinel);
                });
        verify(repository, never()).save(any(MailFilter.class));
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void createFilterEnforcesAuthorizationPrecedenceScopeAndRoles() {
        CreateMailFilterCommand command = createCommand("Factura luz");

        assertThatThrownBy(() -> service.createFilter(pending.email(), command))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.createFilter(noRole.email(), command))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.createFilter(noAccess.email(), command))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.createFilter(noGroupAdmin.email(), command))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.createFilter(reader.email(), command))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.createFilter(
                admin.email(), createCommand("Otra", 20L)))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.createFilter(
                admin.email(), createCommand("Otra", 999L)))
                .isInstanceOf(MailAccountNotFoundException.class);
        assertThatThrownBy(() -> service.createFilter(admin.email(), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createFilter(
                reader.email(), createCommand("Otra", 20L)))
                .isInstanceOf(ScopeViolationException.class);

        verifyNoInteractions(repository, auditLogRecorder);
    }

    @Test
    void createFilterValidatesCriteriaRegexProcessorPeriodicityAndName() {
        given(repository.existsVisibleName(10L, "Factura luz", null)).willReturn(true);
        assertThatThrownBy(() -> service.createFilter(
                admin.email(), createCommand("Factura luz")))
                .isInstanceOf(MailFilterNameDuplicatedException.class);

        assertThatThrownBy(() -> service.createFilter(
                admin.email(), command("Nombre", 10L, createCriteria(), "UNKNOWN", 5)))
                .isInstanceOf(ProcessorNotFoundException.class);
        assertThatThrownBy(() -> service.createFilter(
                admin.email(), command("Nombre", 10L, createCriteria(), "EXAMPLE_A", 4)))
                .isInstanceOf(InvalidPeriodicityException.class);
        assertThatThrownBy(() -> service.createFilter(
                admin.email(), command(
                        "Nombre", 10L, regexCriteria("("), "EXAMPLE_A", 5)))
                .isInstanceOf(InvalidRegexException.class);
        assertThatThrownBy(() -> service.createFilter(
                admin.email(), command(
                        "Nombre", 10L, regexCriteria("a".repeat(201)), "EXAMPLE_A", 5)))
                .isInstanceOf(InvalidRegexException.class);
        assertThatThrownBy(() -> service.createFilter(
                admin.email(), command("Nombre", 10L, null, "EXAMPLE_A", 5)))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        verify(repository, never()).save(any(MailFilter.class));

        given(repository.existsVisibleName(10L, "Factura luz", null)).willReturn(false);
        MailFilterView created = service.createFilter(
                admin.email(), command(
                        "Nombre", 10L,
                        new MailFilterCriteria(
                                null, new TextCriterion(MatchMode.EQUALS, "Factura"), null,
                                null, null),
                        "EXAMPLE_B", 5));
        assertThat(created.filter().processorCode()).isEqualTo("EXAMPLE_B");
        assertThat(created.filter().name()).isEqualTo("Nombre");
        verify(repository).save(any(MailFilter.class));
    }

    @Test
    void listFiltersDelegatesVisibleScopeAndResolvesOwnerGroup() {
        MailFilter first = filter(1L, 10L, false);
        MailFilter second = filter(2L, 40L, true);
        MailFilterPage page = new MailFilterPage(List.of(first, second), 1, 10, 2, 1);
        MailFilterQuery query = new MailFilterQuery(10L, true, 1, 10);
        given(repository.findVisiblePage(Set.of(TEAM.id(), CHILD.id()), query))
                .willReturn(page);

        MailFilterViewPage result = service.listFilters(reader.email(), query);

        assertThat(result.content()).hasSize(2);
        assertThat(result.content().get(0).groupId()).isEqualTo(CHILD.id());
        assertThat(result.content().get(1).groupId()).isEqualTo(TEAM.id());
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(10);
        assertThat(result.totalElements()).isEqualTo(2);
        assertThat(result.totalPages()).isEqualTo(1);
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void listFiltersRejectsInvalidAccessQueryAndMissingAccount() {
        MailFilterQuery query = new MailFilterQuery(null, null, 0, 20);
        assertThatThrownBy(() -> service.listFilters(reader.email(), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listFilters(pending.email(), query))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.listFilters(noRole.email(), query))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.listFilters(noGroupAdmin.email(), query))
                .isInstanceOf(ScopeViolationException.class);

        given(repository.findVisiblePage(Set.of(TEAM.id(), CHILD.id()), query))
                .willReturn(new MailFilterPage(List.of(filter(1L, 999L, false)), 0, 20, 1, 1));
        assertThatThrownBy(() -> service.listFilters(reader.email(), query))
                .isInstanceOf(MailAccountNotFoundException.class);
    }

    @Test
    void getFilterReturnsVisibleAndRejectsMissingOutOfScopeAndDeleted() {
        MailFilter visible = filter(1L, 10L, false);
        MailFilter outside = filter(2L, 20L, false);
        MailFilter missingAccount = filter(3L, 999L, false);
        given(repository.findActiveById(1L)).willReturn(Optional.of(visible));
        given(repository.findActiveById(2L)).willReturn(Optional.of(outside));
        given(repository.findActiveById(3L)).willReturn(Optional.of(missingAccount));

        MailFilterView result = service.getFilter(reader.email(), 1L);
        assertThat(result.filter()).isSameAs(visible);
        assertThat(result.groupId()).isEqualTo(CHILD.id());

        assertThatThrownBy(() -> service.getFilter(admin.email(), 2L))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.getFilter(admin.email(), 3L))
                .isInstanceOf(MailAccountNotFoundException.class);
        assertThatThrownBy(() -> service.getFilter(admin.email(), 99L))
                .isInstanceOf(MailFilterNotFoundException.class);
        assertThatThrownBy(() -> service.getFilter(admin.email(), null))
                .isInstanceOf(MailFilterNotFoundException.class);
        assertThatThrownBy(() -> service.getFilter(pending.email(), 1L))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.getFilter(noRole.email(), 1L))
                .isInstanceOf(ModuleInaccessibleException.class);
    }

    @Test
    void updateFilterKeepsStateAndAuditsPreviousAndNewValues() {
        MailFilter target = filter(1L, 10L, true);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));
        given(repository.save(any(MailFilter.class))).willAnswer(invocation -> {
            MailFilter input = invocation.getArgument(0);
            return new MailFilter(
                    input.id(), input.accountId(), input.name(), input.description(),
                    input.criteria(), input.processorCode(), input.processorPasswordEncrypted(),
                    input.periodicityMinutes(), input.active(), input.deleted(),
                    input.createdAt(), input.version() + 1);
        });

        MailFilterView updated = service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura agua", "nueva", 10L, createCriteria(),
                        "EXAMPLE_B", 10, 3));

        assertThat(updated.filter().name()).isEqualTo("Factura agua");
        assertThat(updated.filter().description()).isEqualTo("nueva");
        assertThat(updated.filter().active()).isTrue();
        assertThat(updated.filter().deleted()).isFalse();
        assertThat(updated.filter().version()).isEqualTo(4);
        assertThat(updated.groupId()).isEqualTo(CHILD.id());
        verify(repository).existsVisibleName(10L, "Factura agua", 1L);

        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_FILTER_UPDATED);
        assertThat(event.groupId()).isEqualTo(CHILD.id());
        assertThat(event.previousValue())
                .containsEntry("name", "Factura luz")
                .containsEntry("active", true)
                .containsEntry("processorCode", "EXAMPLE_A");
        assertThat(event.newValue())
                .containsEntry("name", "Factura agua")
                .containsEntry("active", true)
                .containsEntry("processorCode", "EXAMPLE_B")
                .containsEntry("periodicityMinutes", 10);
    }

    @Test
    void updateFilterAllowsChangingAccountAndAuditsNewOwnerGroup() {
        MailFilter target = filter(1L, 10L, false);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));

        MailFilterView updated = service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura luz", null, 40L, createCriteria(), "EXAMPLE_A", 5, 0));

        assertThat(updated.filter().accountId()).isEqualTo(40L);
        assertThat(updated.groupId()).isEqualTo(TEAM.id());
        AuditEvent event = capturedSingleAudit();
        assertThat(event.groupId()).isEqualTo(TEAM.id());
        assertThat(event.previousValue()).containsEntry("accountId", 10L);
        assertThat(event.newValue()).containsEntry("accountId", 40L);
        verify(repository).existsVisibleName(40L, "Factura luz", 1L);
    }

    @Test
    void updateFilterRejectsInvalidAccessScopeAndBusinessRules() {
        MailFilter target = filter(1L, 10L, false);
        MailFilter outside = filter(2L, 20L, false);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));
        given(repository.findActiveById(2L)).willReturn(Optional.of(outside));
        UpdateMailFilterCommand command = new UpdateMailFilterCommand(
                "Factura luz", null, 10L, createCriteria(), "EXAMPLE_A", 5, 0);

        assertThatThrownBy(() -> service.updateFilter(admin.email(), 1L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateFilter(pending.email(), 1L, command))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.updateFilter(noRole.email(), 1L, command))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.updateFilter(admin.email(), 2L, command))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura luz", null, 20L, createCriteria(), "EXAMPLE_A", 5, 0)))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura luz", null, 999L, createCriteria(), "EXAMPLE_A", 5, 0)))
                .isInstanceOf(MailAccountNotFoundException.class);
        assertThatThrownBy(() -> service.updateFilter(reader.email(), 1L, command))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.updateFilter(admin.email(), 99L, command))
                .isInstanceOf(MailFilterNotFoundException.class);

        given(repository.existsVisibleName(10L, "Factura luz", 1L)).willReturn(true);
        assertThatThrownBy(() -> service.updateFilter(admin.email(), 1L, command))
                .isInstanceOf(MailFilterNameDuplicatedException.class);
        given(repository.existsVisibleName(10L, "Factura luz", 1L)).willReturn(false);
        assertThatThrownBy(() -> service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura luz", null, 10L, createCriteria(), "UNKNOWN", 5, 0)))
                .isInstanceOf(ProcessorNotFoundException.class);
        assertThatThrownBy(() -> service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura luz", null, 10L, createCriteria(), "EXAMPLE_A", 4, 0)))
                .isInstanceOf(InvalidPeriodicityException.class);
        assertThatThrownBy(() -> service.updateFilter(
                admin.email(), 1L,
                new UpdateMailFilterCommand(
                        "Factura luz", null, 10L, regexCriteria("["), "EXAMPLE_A", 5, 0)))
                .isInstanceOf(InvalidRegexException.class);
        verify(repository, never()).save(any(MailFilter.class));
    }

    @Test
    void activateFilterActivatesInactiveAndAudits() {
        MailFilter target = filter(1L, 10L, false);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));

        MailFilterView activated = service.activateFilter(admin.email(), 1L);

        assertThat(activated.filter().active()).isTrue();
        assertThat(activated.groupId()).isEqualTo(CHILD.id());
        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_FILTER_ACTIVATED);
        assertThat(event.groupId()).isEqualTo(CHILD.id());
        assertThat(event.previousValue()).containsEntry("active", false);
        assertThat(event.newValue()).containsEntry("active", true);
    }

    @Test
    void activateFilterRejectsDisabledAccountAndKeepsAlreadyActiveUnchanged() {
        MailFilter disabledAccountFilter = filter(1L, 30L, false);
        MailFilter active = filter(2L, 10L, true);
        MailFilter outside = filter(3L, 20L, false);
        given(repository.findActiveById(1L)).willReturn(Optional.of(disabledAccountFilter));
        given(repository.findActiveById(2L)).willReturn(Optional.of(active));
        given(repository.findActiveById(3L)).willReturn(Optional.of(outside));

        assertThatThrownBy(() -> service.activateFilter(admin.email(), 1L))
                .isInstanceOf(MailFilterAccountDisabledException.class);
        MailFilterView unchanged = service.activateFilter(admin.email(), 2L);
        assertThat(unchanged.filter()).isSameAs(active);
        assertThatThrownBy(() -> service.activateFilter(admin.email(), 3L))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.activateFilter(reader.email(), 2L))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.activateFilter(admin.email(), 99L))
                .isInstanceOf(MailFilterNotFoundException.class);
        verify(repository, never()).save(any(MailFilter.class));
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void deactivateFilterDeactivatesActiveEvenIfAccountDisabledAndAudits() {
        MailFilter active = filter(1L, 30L, true);
        given(repository.findActiveById(1L)).willReturn(Optional.of(active));

        MailFilterView deactivated = service.deactivateFilter(admin.email(), 1L);

        assertThat(deactivated.filter().active()).isFalse();
        assertThat(deactivated.groupId()).isEqualTo(CHILD.id());
        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_FILTER_DEACTIVATED);
        assertThat(event.previousValue()).containsEntry("active", true);
        assertThat(event.newValue()).containsEntry("active", false);
    }

    @Test
    void deactivateFilterKeepsInactiveUnchangedAndChecksAccess() {
        MailFilter inactive = filter(1L, 10L, false);
        MailFilter outside = filter(2L, 20L, false);
        given(repository.findActiveById(1L)).willReturn(Optional.of(inactive));
        given(repository.findActiveById(2L)).willReturn(Optional.of(outside));

        MailFilterView unchanged = service.deactivateFilter(admin.email(), 1L);
        assertThat(unchanged.filter()).isSameAs(inactive);
        assertThatThrownBy(() -> service.deactivateFilter(admin.email(), 2L))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.deactivateFilter(reader.email(), 1L))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.deactivateFilter(admin.email(), 99L))
                .isInstanceOf(MailFilterNotFoundException.class);
        verify(repository, never()).save(any(MailFilter.class));
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void deleteFilterWithoutHistoryDeletesPhysicallyAndAuditsNullNewValue() {
        MailFilter target = filter(1L, 10L, true);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));
        given(historyPort.hasProcessingHistory(1L)).willReturn(false);

        service.deleteFilter(admin.email(), 1L);

        verify(repository).deleteById(1L);
        verify(repository, never()).save(any(MailFilter.class));
        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_FILTER_DELETED);
        assertThat(event.groupId()).isEqualTo(CHILD.id());
        assertThat(event.previousValue()).containsEntry("name", "Factura luz");
        assertThat(event.newValue()).isNull();
    }

    @Test
    void deleteFilterWithHistoryMarksDeletedAndAuditsLogicalState() {
        MailFilter target = filter(1L, 10L, true);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));
        given(historyPort.hasProcessingHistory(1L)).willReturn(true);

        service.deleteFilter(admin.email(), 1L);

        verify(repository, never()).deleteById(any());
        ArgumentCaptor<MailFilter> saved = ArgumentCaptor.forClass(MailFilter.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().deleted()).isTrue();
        assertThat(saved.getValue().active()).isFalse();
        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_FILTER_DELETED);
        assertThat(event.previousValue()).containsEntry("active", true);
        assertThat(event.newValue())
                .containsEntry("deleted", true)
                .containsEntry("active", false);
    }

    @Test
    void deleteFilterChecksAccessAndRoles() {
        MailFilter target = filter(1L, 10L, false);
        MailFilter outside = filter(2L, 20L, false);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));
        given(repository.findActiveById(2L)).willReturn(Optional.of(outside));

        assertThatThrownBy(() -> service.deleteFilter(pending.email(), 1L))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.deleteFilter(noRole.email(), 1L))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.deleteFilter(reader.email(), 1L))
                .isInstanceOf(WriteOperationForbiddenException.class);
        assertThatThrownBy(() -> service.deleteFilter(admin.email(), 2L))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.deleteFilter(admin.email(), 99L))
                .isInstanceOf(MailFilterNotFoundException.class);
        verifyNoInteractions(historyPort);
        verify(repository, never()).deleteById(any());
    }

    @Test
    void findMatchesDelegatesForInactiveFilterAndAllowsReader() {
        MailFilter inactive = filter(1L, 10L, false);
        MailMessageRecord message = message(50L, 10L);
        MailMatchPage page = new MailMatchPage(List.of(message), 1, 5, 1, 1);
        given(repository.findActiveById(1L)).willReturn(Optional.of(inactive));
        given(mailMatcher.findMatches(inactive, 1, 5)).willReturn(page);

        MailMatchPage result = service.findMatches(reader.email(), 1L, 1, 5);

        assertThat(result).isSameAs(page);
        verify(mailMatcher).findMatches(inactive, 1, 5);
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void findMatchesRejectsMissingOutOfScopeAndUnauthenticated() {
        MailFilter target = filter(1L, 10L, false);
        MailFilter outside = filter(2L, 20L, false);
        given(repository.findActiveById(1L)).willReturn(Optional.of(target));
        given(repository.findActiveById(2L)).willReturn(Optional.of(outside));

        assertThatThrownBy(() -> service.findMatches(pending.email(), 1L, 0, 20))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.findMatches(noRole.email(), 1L, 0, 20))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.findMatches(admin.email(), 2L, 0, 20))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.findMatches(admin.email(), 99L, 0, 20))
                .isInstanceOf(MailFilterNotFoundException.class);
        verify(repository, never()).findVisiblePage(any(), any());
    }

    @Test
    void listProcessorsReturnsCatalogForReaderWithoutGroupScope() {
        List<String> codes = service.listProcessors(reader.email());
        assertThat(codes).containsExactly("EXAMPLE_A", "EXAMPLE_B");
        assertThat(service.listProcessors(noGroupAdmin.email()))
                .containsExactly("EXAMPLE_A", "EXAMPLE_B");

        assertThatThrownBy(() -> service.listProcessors(pending.email()))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.listProcessors(noRole.email()))
                .isInstanceOf(ModuleInaccessibleException.class);
    }

    @Test
    void listAccountOptionsProjectsVisibleAccountsOrderedByIdWithResolvedNames() {
        MailAccount childAccount = account(10L, CHILD.id(), MailAccountStatus.CONNECTED);
        MailAccount teamAccount = account(40L, TEAM.id(), MailAccountStatus.CONNECTED);
        given(accountRepository.findVisibleByGroupIds(Set.of(TEAM.id(), CHILD.id())))
                .willReturn(List.of(teamAccount, childAccount));
        given(groupNameLookup.findNamesByIds(Set.of(TEAM.id(), CHILD.id())))
                .willReturn(Map.of(TEAM.id(), "team", CHILD.id(), "child"));

        List<MailFilterAccountOption> options = service.listAccountOptions(reader.email());

        assertThat(options).containsExactly(
                new MailFilterAccountOption(10L, "Cuenta 10", CHILD.id(), "child"),
                new MailFilterAccountOption(40L, "Cuenta 40", TEAM.id(), "team"));
        verify(accountRepository).findVisibleByGroupIds(Set.of(TEAM.id(), CHILD.id()));
        verify(groupNameLookup).findNamesByIds(Set.of(TEAM.id(), CHILD.id()));
        assertThat(service.listAccountOptions(admin.email()))
                .containsExactlyElementsOf(options);
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void listAccountOptionsAllowsUnresolvedGroupNameAndEmptyAccountList() {
        given(accountRepository.findVisibleByGroupIds(Set.of(TEAM.id(), CHILD.id())))
                .willReturn(List.of(account(10L, CHILD.id(), MailAccountStatus.CONNECTED)));
        given(groupNameLookup.findNamesByIds(Set.of(CHILD.id()))).willReturn(Map.of());

        assertThat(service.listAccountOptions(reader.email()))
                .containsExactly(new MailFilterAccountOption(10L, "Cuenta 10", CHILD.id(), null));

        given(accountRepository.findVisibleByGroupIds(Set.of(TEAM.id(), CHILD.id())))
                .willReturn(List.of());
        assertThat(service.listAccountOptions(reader.email())).isEmpty();
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void referenceEndpointsRejectUnauthenticatedWithoutModuleOrWithoutScope() {
        assertThatThrownBy(() -> service.listAccountOptions(pending.email()))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.listAccountOptions(noRole.email()))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.listAccountOptions(noGroupAdmin.email()))
                .isInstanceOf(ScopeViolationException.class);
        assertThatThrownBy(() -> service.getLimits(pending.email()))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.getLimits(noRole.email()))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.getLimits(noGroupAdmin.email()))
                .isInstanceOf(ScopeViolationException.class);
        verify(accountRepository, never()).findVisibleByGroupIds(any());
        verifyNoInteractions(groupNameLookup);
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void getLimitsReturnsConfiguredValuesForReaderAndAdmin() {
        assertThat(service.getLimits(reader.email()))
                .isEqualTo(new MailFilterLimits(5, 200));
        assertThat(service.getLimits(admin.email()))
                .isEqualTo(new MailFilterLimits(5, 200));
        verifyNoInteractions(accountRepository, groupNameLookup, auditLogRecorder);
    }

    @Test
    void auditFailureDoesNotRevertOperation() {
        doThrow(new IllegalStateException("audit down"))
                .when(auditLogRecorder).record(any(AuditEvent.class));

        MailFilterView created = service.createFilter(admin.email(), createCommand("Factura luz"));

        assertThat(created.filter().name()).isEqualTo("Factura luz");
        verify(repository).save(any(MailFilter.class));
    }

    @Test
    void viewModelsRequireFilterAndOwnerGroup() {
        MailFilter filter = filter(1L, 10L, false);
        assertThatThrownBy(() -> new MailFilterView(null, CHILD.id()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterView(filter, null))
                .isInstanceOf(IllegalArgumentException.class);
        MailFilterViewPage page = new MailFilterViewPage(null, 0, 20, 0, 0);
        assertThat(page.content()).isEmpty();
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
                .willReturn(List.of(new UserModuleRole(userId, MAIL_FILTERS_MODULE.id(), role)));
    }

    private static Group group(Long id, String name, Long parentId) {
        return new Group(id, name, "desc", parentId, NOW);
    }

    private static MailAccount account(Long id, Long groupId, MailAccountStatus status) {
        return new MailAccount(
                id, "Cuenta " + id, "account" + id + "@example.com", null, groupId, status, null,
                null, null, null, NOW, 0);
    }

    private static MailFilter filter(Long id, Long accountId, boolean active) {
        return new MailFilter(
                id, accountId, "Factura luz", "desc", createCriteria(), "EXAMPLE_A", 5,
                active, false, NOW, 0);
    }

    private static MailFilter filterWithPassword(Long id, Long accountId, String encrypted) {
        return new MailFilter(
                id, accountId, "Factura luz", "desc", createCriteria(), "EXAMPLE_A", encrypted,
                5, false, false, NOW, 0);
    }

    private static MailFilterCriteria createCriteria() {
        return new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "@iberdrola.es"),
                new TextCriterion(MatchMode.REGEX, "^Factura"),
                true,
                new AttachmentCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "factura"),
                        new TextCriterion(MatchMode.EQUALS, "application/pdf")),
                Instant.parse("2026-01-01T00:00:00Z"));
    }

    private static MailFilterCriteria regexCriteria(String pattern) {
        return new MailFilterCriteria(
                null, new TextCriterion(MatchMode.REGEX, pattern), null, null, null);
    }

    private static CreateMailFilterCommand createCommand(String name) {
        return createCommand(name, 10L);
    }

    private static CreateMailFilterCommand createCommand(String name, Long accountId) {
        return command(name, accountId, createCriteria(), "EXAMPLE_A", 5);
    }

    private static CreateMailFilterCommand command(
            String name,
            Long accountId,
            MailFilterCriteria criteria,
            String processorCode,
            int periodicityMinutes) {
        return new CreateMailFilterCommand(
                name, "desc", accountId, criteria, processorCode, periodicityMinutes);
    }

    private static MailMessageRecord message(Long id, Long accountId) {
        return new MailMessageRecord(
                id, accountId, "gmail-" + id, "thread-" + id, "sender@example.com",
                List.of("dest@example.com"), "Factura luz", NOW, NOW, true, "snippet");
    }
}
