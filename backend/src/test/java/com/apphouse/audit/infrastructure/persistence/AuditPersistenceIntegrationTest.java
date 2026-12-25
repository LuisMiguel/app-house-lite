package com.apphouse.audit.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.audit.application.service.AccessLogService;
import com.apphouse.audit.domain.model.AccessLogEntry;
import com.apphouse.audit.domain.model.AccessLogPage;
import com.apphouse.audit.domain.model.AccessLogQuery;
import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.model.AuditLogEntry;
import com.apphouse.audit.domain.model.AuditLogPage;
import com.apphouse.audit.domain.model.AuditLogQuery;
import com.apphouse.audit.domain.model.PurgeResult;
import com.apphouse.audit.domain.port.in.LogRetentionUseCase;
import com.apphouse.audit.domain.port.out.AccessLogRepository;
import com.apphouse.audit.domain.port.out.AuditLogRepository;
import com.apphouse.auth.domain.model.AuthAccessDeniedException;
import com.apphouse.auth.domain.model.ClientRequestInfo;
import com.apphouse.auth.domain.model.GoogleIdentity;
import com.apphouse.auth.domain.port.in.GoogleAuthenticationUseCase;
import com.apphouse.auth.domain.port.in.LogoutUseCase;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=audit-persist-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class AuditPersistenceIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

    @Autowired
    private AccessLogRepository accessLogRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private AccessLogService accessLogService;

    @Autowired
    private LogRetentionUseCase logRetentionUseCase;

    @Autowired
    private GoogleAuthenticationUseCase googleAuthenticationUseCase;

    @Autowired
    private LogoutUseCase logoutUseCase;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void flywayV4IsAppliedAndHibernateValidatesTheSchema() {
        Integer appliedV4 = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM flyway_schema_history "
                        + "WHERE version = '4' AND success = TRUE",
                Integer.class);
        assertThat(appliedV4).isEqualTo(1);

        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema = 'public' AND table_name IN ('access_log', 'audit_log')",
                String.class);
        assertThat(tables).containsExactlyInAnyOrder("access_log", "audit_log");

        Long foreignKeys = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.table_constraints "
                        + "WHERE table_name IN ('access_log', 'audit_log') "
                        + "AND constraint_type = 'FOREIGN KEY'",
                Long.class);
        assertThat(foreignKeys).isZero();

        String accessOccurredAt = dataType("access_log", "occurred_at");
        String auditOccurredAt = dataType("audit_log", "occurred_at");
        String auditPrevious = dataType("audit_log", "previous_value");
        String auditNew = dataType("audit_log", "new_value");
        assertThat(accessOccurredAt).isEqualTo("timestamp with time zone");
        assertThat(auditOccurredAt).isEqualTo("timestamp with time zone");
        assertThat(auditPrevious).isEqualTo("jsonb");
        assertThat(auditNew).isEqualTo("jsonb");

        List<String> indexes = jdbcTemplate.queryForList(
                "SELECT indexname FROM pg_indexes "
                        + "WHERE schemaname = 'public' "
                        + "AND tablename IN ('access_log', 'audit_log')",
                String.class);
        assertThat(indexes).contains(
                "ix_access_log_occurred_at_id",
                "ix_access_log_user_id",
                "ix_access_log_event_type",
                "ix_audit_log_occurred_at_id",
                "ix_audit_log_actor_id",
                "ix_audit_log_action",
                "ix_audit_log_group_id",
                "ix_audit_log_entity");
    }

    @Test
    @SuppressWarnings("unchecked")
    void auditLogRoundTripsJsonbValuesAndNullMaps() {
        Group group = saveGroup("audit-it-jsonb", groupRepository.findRoot().orElseThrow().id());
        User actor = saveUser("audit-it-jsonb-actor@example.com", UserStatus.APPROVED, group.id());
        Map<String, Object> previous = new LinkedHashMap<>();
        previous.put("status", "PENDING");
        previous.put("roles", Map.of("users", "READER", "groups", "ADMIN"));
        previous.put("stamps", List.of(1, true, "v1"));
        previous.put("note", null);
        Map<String, Object> next = new LinkedHashMap<>();
        next.put("status", "APPROVED");
        next.put("groupId", group.id());

        AuditLogEntry saved = auditLogRepository.save(new AuditEvent(
                actor.id(),
                AuditActions.USER_APPROVED,
                AuditEntityTypes.USER,
                99L,
                group.id(),
                previous,
                next,
                NOW));

        assertThat(saved.id()).isNotNull();
        AuditLogPage page = auditLogRepository.findVisible(
                new AuditLogQuery(actor.id(), AuditActions.USER_APPROVED, NOW, NOW),
                Set.of(group.id()),
                false,
                0,
                10);
        assertThat(page.content()).singleElement().satisfies(entry -> {
            assertThat(entry.previousValue())
                    .containsEntry("status", "PENDING")
                    .containsEntry("stamps", List.of(1, true, "v1"))
                    .containsEntry("note", null);
            Map<String, Object> roles =
                    (Map<String, Object>) entry.previousValue().get("roles");
            assertThat(roles)
                    .containsEntry("users", "READER")
                    .containsEntry("groups", "ADMIN");
            assertThat(entry.newValue())
                    .containsEntry("status", "APPROVED")
                    .containsKey("groupId");
            assertThat(((Number) entry.newValue().get("groupId")).longValue())
                    .isEqualTo(group.id());
            assertThat(entry.occurredAt()).isEqualTo(NOW);
            assertThat(entry.groupId()).isEqualTo(group.id());
        });

        AuditLogEntry withoutValues = auditLogRepository.save(new AuditEvent(
                actor.id(),
                AuditActions.GROUP_CREATED,
                AuditEntityTypes.GROUP,
                100L,
                group.id(),
                null,
                null,
                NOW.plusSeconds(1)));
        assertThat(withoutValues.previousValue()).isNull();
        assertThat(withoutValues.newValue()).isNull();
    }

    @Test
    void accessLogVisibilityFollowsThreeLevelSubtreeAndRootOnlyRules() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group level1 = saveGroup("audit-it-access-l1", root.id());
        Group level2 = saveGroup("audit-it-access-l2", level1.id());
        Group level3 = saveGroup("audit-it-access-l3", level2.id());
        Group outside = saveGroup("audit-it-access-out", root.id());
        User userL1 = saveUser("audit-it-access-u1@example.com", UserStatus.APPROVED, level1.id());
        User userL2 = saveUser("audit-it-access-u2@example.com", UserStatus.APPROVED, level2.id());
        User userL3 = saveUser("audit-it-access-u3@example.com", UserStatus.APPROVED, level3.id());
        User userOutside = saveUser(
                "audit-it-access-out@example.com", UserStatus.APPROVED, outside.id());
        User userNoGroup = saveUser(
                "audit-it-access-nogroup@example.com", UserStatus.APPROVED, null);

        accessLogService.record(AccessLogType.LOGIN_OK, userL1.email(), NOW.plusSeconds(1),
                "203.0.113.1", "UA-1");
        accessLogService.record(AccessLogType.LOGIN_OK, userL2.email(), NOW.plusSeconds(2),
                "203.0.113.2", "UA-2");
        accessLogService.record(AccessLogType.LOGIN_OK, userL3.email(), NOW.plusSeconds(3),
                "203.0.113.3", "UA-3");
        accessLogService.record(AccessLogType.LOGIN_OK, userOutside.email(), NOW.plusSeconds(4),
                "203.0.113.4", "UA-4");
        accessLogService.record(AccessLogType.LOGIN_OK, userNoGroup.email(), NOW.plusSeconds(5),
                "203.0.113.5", "UA-5");
        accessLogService.record(AccessLogType.LOGIN_DENIED_DOMAIN, "audit-it-unknown@example.com",
                NOW.plusSeconds(6), "203.0.113.6", "UA-6");
        accessLogService.record(AccessLogType.LOGIN_FAILED, null, NOW.plusSeconds(7),
                "203.0.113.7", "UA-7");

        AccessLogQuery all = new AccessLogQuery(null, null, null, null);

        AccessLogPage level1Page = accessLogRepository.findVisible(
                all, subtreeIds(level1.id()), false, 0, 50);
        assertThat(level1Page.content())
                .extracting(AccessLogEntry::email)
                .containsExactlyInAnyOrder(userL1.email(), userL2.email(), userL3.email());
        assertThat(level1Page.content())
                .allSatisfy(entry -> assertThat(entry.userId()).isNotNull());
        assertThat(level1Page.totalElements()).isEqualTo(3);

        AccessLogPage level2Page = accessLogRepository.findVisible(
                all, subtreeIds(level2.id()), false, 0, 50);
        assertThat(level2Page.content())
                .extracting(AccessLogEntry::email)
                .containsExactlyInAnyOrder(userL2.email(), userL3.email());

        AccessLogPage outsidePage = accessLogRepository.findVisible(
                all, Set.of(outside.id()), false, 0, 50);
        assertThat(outsidePage.content())
                .extracting(AccessLogEntry::email)
                .containsExactly(userOutside.email());

        AccessLogPage rootPage = accessLogRepository.findVisible(
                all, subtreeIds(root.id()), true, 0, 50);
        assertThat(rootPage.totalElements()).isEqualTo(7);
        assertThat(rootPage.content())
                .extracting(AccessLogEntry::email)
                .contains(userL1.email(), userOutside.email(), userNoGroup.email(),
                        "audit-it-unknown@example.com", null);
        assertThat(rootPage.content())
                .filteredOn(entry -> "audit-it-unknown@example.com".equals(entry.email()))
                .singleElement()
                .satisfies(entry -> assertThat(entry.userId()).isNull());
        assertThat(rootPage.content())
                .filteredOn(entry -> entry.email() == null)
                .singleElement()
                .satisfies(entry -> assertThat(entry.userId()).isNull());
        assertThat(rootPage.content())
                .filteredOn(entry -> userNoGroup.email().equals(entry.email()))
                .singleElement()
                .satisfies(entry -> assertThat(entry.userId()).isEqualTo(userNoGroup.id()));

        assertThat(accessLogRepository.findVisible(all, Set.of(), false, 0, 50).totalElements())
                .isZero();
        AccessLogPage rootOnlyPage = accessLogRepository.findVisible(
                all, Set.of(), true, 0, 50);
        assertThat(rootOnlyPage.totalElements()).isEqualTo(3);
        assertThat(rootOnlyPage.content())
                .extracting(AccessLogEntry::email)
                .containsExactlyInAnyOrder(
                        userNoGroup.email(), "audit-it-unknown@example.com", null);
    }

    @Test
    void auditLogVisibilityFollowsThreeLevelSubtreeAndNullGroupRules() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group level1 = saveGroup("audit-it-audit-l1", root.id());
        Group level2 = saveGroup("audit-it-audit-l2", level1.id());
        Group level3 = saveGroup("audit-it-audit-l3", level2.id());
        Group outside = saveGroup("audit-it-audit-out", root.id());
        User actor = saveUser("audit-it-audit-actor@example.com", UserStatus.APPROVED, level1.id());

        AuditLogEntry l1 = saveAudit(actor.id(), AuditActions.GROUP_CREATED, level1.id(),
                NOW.plusSeconds(1));
        AuditLogEntry l2 = saveAudit(actor.id(), AuditActions.GROUP_CREATED, level2.id(),
                NOW.plusSeconds(2));
        AuditLogEntry l3 = saveAudit(actor.id(), AuditActions.GROUP_CREATED, level3.id(),
                NOW.plusSeconds(3));
        AuditLogEntry out = saveAudit(actor.id(), AuditActions.GROUP_CREATED, outside.id(),
                NOW.plusSeconds(4));
        AuditLogEntry noGroup = saveAudit(actor.id(), AuditActions.MODULE_UPDATED, null,
                NOW.plusSeconds(5));

        AuditLogQuery all = new AuditLogQuery(null, null, null, null);

        AuditLogPage level1Page = auditLogRepository.findVisible(
                all, subtreeIds(level1.id()), false, 0, 50);
        assertThat(level1Page.content())
                .extracting(AuditLogEntry::id)
                .containsExactlyInAnyOrder(l1.id(), l2.id(), l3.id());
        assertThat(level1Page.content())
                .extracting(AuditLogEntry::id)
                .doesNotContain(out.id(), noGroup.id());

        AuditLogPage level2Page = auditLogRepository.findVisible(
                all, subtreeIds(level2.id()), false, 0, 50);
        assertThat(level2Page.content())
                .extracting(AuditLogEntry::id)
                .containsExactlyInAnyOrder(l2.id(), l3.id());

        AuditLogPage outsidePage = auditLogRepository.findVisible(
                all, Set.of(outside.id()), false, 0, 50);
        assertThat(outsidePage.content())
                .extracting(AuditLogEntry::id)
                .containsExactly(out.id());

        AuditLogPage rootPage = auditLogRepository.findVisible(
                all, subtreeIds(root.id()), true, 0, 50);
        assertThat(rootPage.totalElements()).isEqualTo(5);
        assertThat(rootPage.content())
                .extracting(AuditLogEntry::id)
                .contains(l1.id(), l2.id(), l3.id(), out.id(), noGroup.id());

        assertThat(auditLogRepository.findVisible(all, Set.of(), false, 0, 50).totalElements())
                .isZero();
        AuditLogPage rootOnlyPage = auditLogRepository.findVisible(
                all, Set.of(), true, 0, 50);
        assertThat(rootOnlyPage.content())
                .extracting(AuditLogEntry::id)
                .containsExactly(noGroup.id());
    }

    @Test
    void accessLogFiltersOrderAndPaginationAreInclusiveAndDescending() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group group = saveGroup("audit-it-filter-access", root.id());
        User first = saveUser("audit-it-filter-a@example.com", UserStatus.APPROVED, group.id());
        User second = saveUser("audit-it-filter-b@example.com", UserStatus.APPROVED, group.id());

        AccessLogEntry oldest = accessLogRepository.save(new AccessLogEntry(
                null, first.id(), first.email(), AccessLogType.LOGIN_OK,
                NOW, "203.0.113.1", "UA-1"));
        AccessLogEntry sameTimeLowId = accessLogRepository.save(new AccessLogEntry(
                null, first.id(), first.email(), AccessLogType.LOGOUT,
                NOW.plusSeconds(10), "203.0.113.2", "UA-2"));
        AccessLogEntry sameTimeHighId = accessLogRepository.save(new AccessLogEntry(
                null, second.id(), second.email(), AccessLogType.LOGIN_FAILED,
                NOW.plusSeconds(10), "203.0.113.3", "UA-3"));
        AccessLogEntry newest = accessLogRepository.save(new AccessLogEntry(
                null, second.id(), second.email(), AccessLogType.LOGIN_OK,
                NOW.plusSeconds(20), "203.0.113.4", "UA-4"));
        assertThat(sameTimeHighId.id()).isGreaterThan(sameTimeLowId.id());

        Set<Long> scope = subtreeIds(group.id());
        AccessLogPage ordered = accessLogRepository.findVisible(
                new AccessLogQuery(null, null, null, null), scope, false, 0, 50);
        assertThat(ordered.content())
                .extracting(AccessLogEntry::id)
                .containsExactly(newest.id(), sameTimeHighId.id(), sameTimeLowId.id(), oldest.id());

        AccessLogPage byUser = accessLogRepository.findVisible(
                new AccessLogQuery(first.id(), null, null, null), scope, false, 0, 50);
        assertThat(byUser.content())
                .extracting(AccessLogEntry::id)
                .containsExactly(sameTimeLowId.id(), oldest.id());

        AccessLogPage byType = accessLogRepository.findVisible(
                new AccessLogQuery(null, AccessLogType.LOGIN_OK, null, null),
                scope, false, 0, 50);
        assertThat(byType.content())
                .extracting(AccessLogEntry::id)
                .containsExactly(newest.id(), oldest.id());

        AccessLogPage inclusiveRange = accessLogRepository.findVisible(
                new AccessLogQuery(null, null, NOW.plusSeconds(10), NOW.plusSeconds(10)),
                scope, false, 0, 50);
        assertThat(inclusiveRange.content())
                .extracting(AccessLogEntry::id)
                .containsExactly(sameTimeHighId.id(), sameTimeLowId.id());

        AccessLogPage firstPage = accessLogRepository.findVisible(
                new AccessLogQuery(null, null, null, null), scope, false, 0, 2);
        assertThat(firstPage.content())
                .extracting(AccessLogEntry::id)
                .containsExactly(newest.id(), sameTimeHighId.id());
        assertThat(firstPage.page()).isZero();
        assertThat(firstPage.size()).isEqualTo(2);
        assertThat(firstPage.totalElements()).isEqualTo(4);
        assertThat(firstPage.totalPages()).isEqualTo(2);

        AccessLogPage secondPage = accessLogRepository.findVisible(
                new AccessLogQuery(null, null, null, null), scope, false, 1, 2);
        assertThat(secondPage.content())
                .extracting(AccessLogEntry::id)
                .containsExactly(sameTimeLowId.id(), oldest.id());
        assertThat(secondPage.page()).isEqualTo(1);
        assertThat(secondPage.totalElements()).isEqualTo(4);
        assertThat(secondPage.totalPages()).isEqualTo(2);
    }

    @Test
    void auditLogFiltersOrderAndPaginationAreInclusiveAndDescending() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group group = saveGroup("audit-it-filter-audit", root.id());
        User actorOne = saveUser("audit-it-filter-actor1@example.com", UserStatus.APPROVED,
                group.id());
        User actorTwo = saveUser("audit-it-filter-actor2@example.com", UserStatus.APPROVED,
                group.id());

        AuditLogEntry oldest = auditLogRepository.save(new AuditEvent(
                actorOne.id(), AuditActions.USER_UPDATED, AuditEntityTypes.USER, 1L,
                group.id(), Map.of("name", "a"), Map.of("name", "b"), NOW));
        AuditLogEntry sameTimeLowId = auditLogRepository.save(new AuditEvent(
                actorOne.id(), AuditActions.GROUP_UPDATED, AuditEntityTypes.GROUP, 2L,
                group.id(), null, null, NOW.plusSeconds(10)));
        AuditLogEntry sameTimeHighId = auditLogRepository.save(new AuditEvent(
                actorTwo.id(), AuditActions.USER_UPDATED, AuditEntityTypes.USER, 3L,
                group.id(), null, null, NOW.plusSeconds(10)));
        AuditLogEntry newest = auditLogRepository.save(new AuditEvent(
                actorTwo.id(), AuditActions.MODULE_UPDATED, AuditEntityTypes.MODULE, 4L,
                group.id(), null, null, NOW.plusSeconds(20)));
        assertThat(sameTimeHighId.id()).isGreaterThan(sameTimeLowId.id());

        Set<Long> scope = subtreeIds(group.id());
        AuditLogPage ordered = auditLogRepository.findVisible(
                new AuditLogQuery(null, null, null, null), scope, false, 0, 50);
        assertThat(ordered.content())
                .extracting(AuditLogEntry::id)
                .containsExactly(newest.id(), sameTimeHighId.id(), sameTimeLowId.id(), oldest.id());

        AuditLogPage byActor = auditLogRepository.findVisible(
                new AuditLogQuery(actorOne.id(), null, null, null), scope, false, 0, 50);
        assertThat(byActor.content())
                .extracting(AuditLogEntry::id)
                .containsExactly(sameTimeLowId.id(), oldest.id());

        AuditLogPage byAction = auditLogRepository.findVisible(
                new AuditLogQuery(null, AuditActions.USER_UPDATED, null, null),
                scope, false, 0, 50);
        assertThat(byAction.content())
                .extracting(AuditLogEntry::id)
                .containsExactly(sameTimeHighId.id(), oldest.id());

        AuditLogPage inclusiveRange = auditLogRepository.findVisible(
                new AuditLogQuery(null, null, NOW.plusSeconds(10), NOW.plusSeconds(10)),
                scope, false, 0, 50);
        assertThat(inclusiveRange.content())
                .extracting(AuditLogEntry::id)
                .containsExactly(sameTimeHighId.id(), sameTimeLowId.id());

        AuditLogPage firstPage = auditLogRepository.findVisible(
                new AuditLogQuery(null, null, null, null), scope, false, 0, 2);
        assertThat(firstPage.content())
                .extracting(AuditLogEntry::id)
                .containsExactly(newest.id(), sameTimeHighId.id());
        assertThat(firstPage.page()).isZero();
        assertThat(firstPage.size()).isEqualTo(2);
        assertThat(firstPage.totalElements()).isEqualTo(4);
        assertThat(firstPage.totalPages()).isEqualTo(2);

        AuditLogPage secondPage = auditLogRepository.findVisible(
                new AuditLogQuery(null, null, null, null), scope, false, 1, 2);
        assertThat(secondPage.content())
                .extracting(AuditLogEntry::id)
                .containsExactly(sameTimeLowId.id(), oldest.id());
        assertThat(secondPage.page()).isEqualTo(1);
        assertThat(secondPage.totalElements()).isEqualTo(4);
        assertThat(secondPage.totalPages()).isEqualTo(2);
    }

    @Test
    void retentionPurgesOldRecordsKeepsRecentAndIsIdempotent() {
        Group group = saveGroup("audit-it-retention", groupRepository.findRoot().orElseThrow().id());
        User actor = saveUser("audit-it-retention-actor@example.com", UserStatus.APPROVED,
                group.id());
        Instant now = Instant.now(Clock.systemUTC());
        Instant old = now.minus(400, ChronoUnit.DAYS);
        Instant recent = now.minus(30, ChronoUnit.DAYS);

        AccessLogEntry oldAccess = accessLogRepository.save(new AccessLogEntry(
                null, actor.id(), actor.email(), AccessLogType.LOGIN_OK, old, null, null));
        AccessLogEntry recentAccess = accessLogRepository.save(new AccessLogEntry(
                null, actor.id(), actor.email(), AccessLogType.LOGIN_OK, recent, null, null));
        AuditLogEntry oldAudit = saveAudit(actor.id(), AuditActions.USER_UPDATED, group.id(), old);
        AuditLogEntry recentAudit = saveAudit(
                actor.id(), AuditActions.USER_UPDATED, group.id(), recent);

        PurgeResult firstRun = logRetentionUseCase.purge();

        assertThat(firstRun.accessLogsDeleted()).isEqualTo(1);
        assertThat(firstRun.auditLogsDeleted()).isEqualTo(1);
        AccessLogPage remainingAccess = accessLogRepository.findVisible(
                new AccessLogQuery(null, null, null, null),
                subtreeIds(group.id()), true, 0, 50);
        assertThat(remainingAccess.content())
                .extracting(AccessLogEntry::id)
                .containsExactly(recentAccess.id())
                .doesNotContain(oldAccess.id());
        AuditLogPage remainingAudit = auditLogRepository.findVisible(
                new AuditLogQuery(null, null, null, null),
                subtreeIds(group.id()), true, 0, 50);
        assertThat(remainingAudit.content())
                .extracting(AuditLogEntry::id)
                .containsExactly(recentAudit.id())
                .doesNotContain(oldAudit.id());

        PurgeResult secondRun = logRetentionUseCase.purge();
        assertThat(secondRun.accessLogsDeleted()).isZero();
        assertThat(secondRun.auditLogsDeleted()).isZero();
        assertThat(accessLogRepository.findVisible(
                        new AccessLogQuery(null, null, null, null),
                        subtreeIds(group.id()), true, 0, 50).totalElements())
                .isEqualTo(1);
        assertThat(auditLogRepository.findVisible(
                        new AuditLogQuery(null, null, null, null),
                        subtreeIds(group.id()), true, 0, 50).totalElements())
                .isEqualTo(1);
    }

    @Test
    void concurrentRetentionRunsDoNotFailAndDeleteEachRowOnce() throws Exception {
        Group group = saveGroup(
                "audit-it-concurrent", groupRepository.findRoot().orElseThrow().id());
        User actor = saveUser("audit-it-concurrent-actor@example.com", UserStatus.APPROVED,
                group.id());
        Instant now = Instant.now(Clock.systemUTC());
        Instant old = now.minus(400, ChronoUnit.DAYS);
        Instant recent = now.minus(10, ChronoUnit.DAYS);

        int oldAccessRows = 20;
        int oldAuditRows = 10;
        for (int i = 0; i < oldAccessRows; i++) {
            accessLogRepository.save(new AccessLogEntry(
                    null, actor.id(), actor.email(), AccessLogType.LOGIN_OK,
                    old.plusSeconds(i), null, null));
        }
        for (int i = 0; i < oldAuditRows; i++) {
            saveAudit(actor.id(), AuditActions.USER_UPDATED, group.id(), old.plusSeconds(i));
        }
        accessLogRepository.save(new AccessLogEntry(
                null, actor.id(), actor.email(), AccessLogType.LOGIN_OK, recent, null, null));
        saveAudit(actor.id(), AuditActions.USER_UPDATED, group.id(), recent);

        CountDownLatch start = new CountDownLatch(1);
        Callable<PurgeResult> task = () -> {
            start.await();
            return logRetentionUseCase.purge();
        };
        PurgeResult first;
        PurgeResult second;
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<PurgeResult> firstFuture = executor.submit(task);
            Future<PurgeResult> secondFuture = executor.submit(task);
            start.countDown();
            first = firstFuture.get();
            second = secondFuture.get();
        }

        long totalAccessDeleted = first.accessLogsDeleted() + second.accessLogsDeleted();
        long totalAuditDeleted = first.auditLogsDeleted() + second.auditLogsDeleted();
        assertThat(totalAccessDeleted).isEqualTo(oldAccessRows);
        assertThat(totalAuditDeleted).isEqualTo(oldAuditRows);
        assertThat(accessLogRepository.findVisible(
                        new AccessLogQuery(null, null, null, null),
                        subtreeIds(group.id()), true, 0, 50).totalElements())
                .isEqualTo(1);
        assertThat(auditLogRepository.findVisible(
                        new AuditLogQuery(null, null, null, null),
                        subtreeIds(group.id()), true, 0, 50).totalElements())
                .isEqualTo(1);
    }

    @Test
    void realLoginUpdatesLastAccessAtAndWritesAccessAndLogoutEvents() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group group = saveGroup("audit-it-login", root.id());
        User approved = saveUser(
                "audit-it-login@gmail.com", UserStatus.APPROVED, group.id());

        User logged = googleAuthenticationUseCase.login(
                new GoogleIdentity(approved.email(), "Ada", "Lovelace", true, "sub-1"),
                new ClientRequestInfo("203.0.113.10", "AuditBrowser/1.0"));

        assertThat(logged.lastAccessAt()).isNotNull();
        User reloaded = userRepository.findById(approved.id()).orElseThrow();
        assertThat(reloaded.lastAccessAt()).isNotNull();
        assertThat(Math.abs(Duration.between(
                        reloaded.lastAccessAt(), logged.lastAccessAt()).toNanos()))
                .isLessThanOrEqualTo(1_000L);

        AccessLogPage loginPage = accessLogRepository.findVisible(
                new AccessLogQuery(approved.id(), AccessLogType.LOGIN_OK, null, null),
                subtreeIds(group.id()),
                false,
                0,
                10);
        assertThat(loginPage.content()).singleElement().satisfies(entry -> {
            assertThat(entry.email()).isEqualTo(approved.email());
            assertThat(entry.userId()).isEqualTo(approved.id());
            assertThat(entry.ip()).isEqualTo("203.0.113.10");
            assertThat(entry.userAgent()).isEqualTo("AuditBrowser/1.0");
            assertThat(Math.abs(Duration.between(
                            entry.occurredAt(), reloaded.lastAccessAt()).toNanos()))
                    .isLessThanOrEqualTo(1_000L);
        });

        logoutUseCase.logout(approved.email(), new ClientRequestInfo("203.0.113.11", "UA-out"));
        AccessLogPage logoutPage = accessLogRepository.findVisible(
                new AccessLogQuery(approved.id(), AccessLogType.LOGOUT, null, null),
                subtreeIds(group.id()),
                false,
                0,
                10);
        assertThat(logoutPage.content()).singleElement().satisfies(entry -> {
            assertThat(entry.email()).isEqualTo(approved.email());
            assertThat(entry.userId()).isEqualTo(approved.id());
            assertThat(entry.ip()).isEqualTo("203.0.113.11");
            assertThat(entry.userAgent()).isEqualTo("UA-out");
        });

        assertThatThrownBy(() -> googleAuthenticationUseCase.login(
                        new GoogleIdentity("audit-it-new-pending@gmail.com", "Grace", "Hopper",
                                true, "sub-2"),
                        new ClientRequestInfo("203.0.113.12", "UA-pending")))
                .isInstanceOf(AuthAccessDeniedException.class);
        AccessLogPage pendingPage = accessLogRepository.findVisible(
                new AccessLogQuery(null, AccessLogType.LOGIN_DENIED_PENDING, null, null),
                Set.of(),
                true,
                0,
                10);
        assertThat(pendingPage.content()).singleElement().satisfies(entry -> {
            assertThat(entry.email()).isEqualTo("audit-it-new-pending@gmail.com");
            assertThat(entry.ip()).isEqualTo("203.0.113.12");
            assertThat(entry.userAgent()).isEqualTo("UA-pending");
            assertThat(entry.userId()).isNotNull();
        });
    }

    private String dataType(String table, String column) {
        return jdbcTemplate.queryForObject(
                "SELECT data_type FROM information_schema.columns "
                        + "WHERE table_schema = 'public' AND table_name = ? AND column_name = ?",
                String.class,
                table,
                column);
    }

    private Set<Long> subtreeIds(Long groupId) {
        return groupRepository.findSubtreeIncludingSelf(groupId).stream()
                .map(Group::id)
                .collect(java.util.stream.Collectors.toSet());
    }

    private AuditLogEntry saveAudit(Long actorId, String action, Long groupId, Instant at) {
        return auditLogRepository.save(new AuditEvent(
                actorId,
                action,
                AuditEntityTypes.USER,
                actorId,
                groupId,
                null,
                null,
                at));
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private User saveUser(String email, UserStatus status, Long groupId) {
        return userRepository.save(new User(
                null,
                email,
                "Audit",
                "Persist",
                status,
                groupId,
                NOW,
                status == UserStatus.APPROVED ? NOW : null,
                null));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM audit_log");
        jdbcTemplate.update("DELETE FROM access_log");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'audit-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'audit-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'audit-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
