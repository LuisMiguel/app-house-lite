package com.apphouse.mailfilters.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterExecution;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.in.MailFilterScheduledExecutionUseCase;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunLock;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunLockPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.mailfilters.support.IdempotentExampleProcessor;
import com.apphouse.mailfilters.support.IdempotentExampleProcessorConfiguration;
import com.apphouse.support.PostgresTestSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=mf-sched-it-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mail-filters.min-periodicity-minutes=5",
        "app.mail-filters.execution.poll-cron=-",
        "app.mail-filters.execution.max-attempts=3"
})
@Import(IdempotentExampleProcessorConfiguration.class)
class MailFilterSchedulerIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    @Autowired
    private MailFilterScheduledExecutionUseCase scheduledExecutionUseCase;

    @Autowired
    private MailFilterRepository mailFilterRepository;

    @Autowired
    private MailFilterRunRepository mailFilterRunRepository;

    @Autowired
    private MailFilterExecutionRepository mailFilterExecutionRepository;

    @Autowired
    private MailFilterRunLockPort mailFilterRunLockPort;

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private MailMessageRepository mailMessageRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private IdempotentExampleProcessor exampleProcessor;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group root;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        exampleProcessor.reset();
        root = groupRepository.findRoot().orElseThrow();
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void launchesDueActiveFiltersWithDistinctPeriodicitiesAndSkipsExcludedOnes() throws Exception {
        MailAccount connected = saveAccount(
                "mf-sched-it-connected", root.id(), MailAccountStatus.CONNECTED);
        MailAccount disconnected = saveAccount(
                "mf-sched-it-disconnected", root.id(), MailAccountStatus.PENDING_AUTH);
        MailMessageRecord message = saveMessage(connected, "g-sched-1");
        Instant now = Instant.now();

        MailFilter neverRun = saveActiveFilter(connected, "mf-sched-it-never", 5);
        MailFilter shortPeriodicity = saveActiveFilter(connected, "mf-sched-it-short", 5);
        MailFilter notDue = saveActiveFilter(connected, "mf-sched-it-not-due", 10);
        MailFilter inactive = mailFilterRepository.save(MailFilter.create(
                connected.id(), "mf-sched-it-inactive", null, criteria(),
                IdempotentExampleProcessor.CODE, 5, NOW));
        MailFilter deleted = mailFilterRepository.save(MailFilter.create(
                        connected.id(), "mf-sched-it-deleted", null, criteria(),
                        IdempotentExampleProcessor.CODE, 5, NOW)
                .activate()
                .markDeleted());
        MailFilter disconnectedFilter = saveActiveFilter(
                disconnected, "mf-sched-it-disconnected-filter", 5);
        seedFinishedRun(shortPeriodicity, now.minus(Duration.ofMinutes(10)));
        seedFinishedRun(notDue, now.minus(Duration.ofMinutes(1)));

        int launched = scheduledExecutionUseCase.runDueFilters();

        assertThat(launched).isEqualTo(2);
        MailFilterRun neverRunLatest = awaitLatestRunFinished(neverRun.id());
        assertThat(neverRunLatest.trigger()).isEqualTo(MailFilterRunTrigger.SCHEDULED);
        assertThat(neverRunLatest.actorId()).isNull();
        assertThat(neverRunLatest.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(neverRunLatest.processedCount()).isEqualTo(1);
        assertThat(neverRunLatest.errorCount()).isZero();
        assertThat(exampleProcessor.calls(neverRun.id(), message.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(neverRun.id(), message.id())).isEqualTo(1);
        assertThat(mailFilterExecutionRepository.find(neverRun.id(), message.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.PROCESSED);

        MailFilterRun shortLatest = awaitLatestRunFinished(shortPeriodicity.id());
        assertThat(shortLatest.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(shortLatest.processedCount()).isEqualTo(1);
        assertThat(shortLatest.id()).isNotEqualTo(
                mailFilterRunRepository.findRuns(shortPeriodicity.id(), 1, 1)
                        .content().get(0).id());
        assertThat(exampleProcessor.calls(shortPeriodicity.id(), message.id())).isEqualTo(1);

        assertThat(mailFilterRunRepository.findRuns(notDue.id(), 0, 20).totalElements())
                .isEqualTo(1);
        assertThat(exampleProcessor.calls(notDue.id(), message.id())).isZero();
        assertThat(mailFilterRunRepository.findRuns(inactive.id(), 0, 20).totalElements())
                .isZero();
        assertThat(mailFilterRunRepository.findRuns(deleted.id(), 0, 20).totalElements())
                .isZero();
        assertThat(mailFilterRunRepository.findRuns(disconnectedFilter.id(), 0, 20)
                .totalElements()).isZero();
        assertThat(exampleProcessor.calls(disconnectedFilter.id(), message.id())).isZero();
        assertThat(exampleProcessor.calls(inactive.id(), message.id())).isZero();
        assertThat(exampleProcessor.calls(deleted.id(), message.id())).isZero();

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE entity_type = 'MAIL_FILTER' "
                        + "AND entity_id IN (?, ?, ?, ?)",
                Integer.class,
                neverRun.id(), shortPeriodicity.id(), inactive.id(), disconnectedFilter.id()))
                .isZero();
    }

    @Test
    void heldLockSkipsFilterAndReleasesToLaunchNextCycle() throws Exception {
        MailAccount account = saveAccount(
                "mf-sched-it-lock", root.id(), MailAccountStatus.CONNECTED);
        MailMessageRecord message = saveMessage(account, "g-sched-lock");
        MailFilter filter = saveActiveFilter(account, "mf-sched-it-lock-filter", 5);

        Optional<MailFilterRunLock> held = mailFilterRunLockPort.tryLock(filter.id());
        assertThat(held).isPresent();
        try {
            assertThat(scheduledExecutionUseCase.runDueFilters()).isZero();
            assertThat(mailFilterRunRepository.findRuns(filter.id(), 0, 20).totalElements())
                    .isZero();
            assertThat(exampleProcessor.calls(filter.id(), message.id())).isZero();
        } finally {
            held.get().close();
        }

        assertThat(scheduledExecutionUseCase.runDueFilters()).isEqualTo(1);
        MailFilterRun run = awaitLatestRunFinished(filter.id());
        assertThat(run.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(run.processedCount()).isEqualTo(1);
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(1);
    }

    @Test
    void activationAndPeriodicityChangesTakeEffectWithoutRestart() throws Exception {
        MailAccount account = saveAccount(
                "mf-sched-it-dynamic", root.id(), MailAccountStatus.CONNECTED);
        MailMessageRecord message = saveMessage(account, "g-sched-dynamic");
        MailFilter filter = saveActiveFilter(account, "mf-sched-it-dynamic-filter", 60);
        Instant now = Instant.now();
        seedFinishedRun(filter, now.minus(Duration.ofMinutes(10)));

        assertThat(scheduledExecutionUseCase.runDueFilters()).isZero();
        assertThat(mailFilterRunRepository.findRuns(filter.id(), 0, 20).totalElements())
                .isEqualTo(1);

        filter = mailFilterRepository.save(filter.withDetails(
                filter.name(),
                filter.description(),
                filter.accountId(),
                filter.criteria(),
                filter.processorCode(),
                5,
                filter.version()));
        assertThat(scheduledExecutionUseCase.runDueFilters()).isEqualTo(1);
        MailFilterRun firstRun = awaitLatestRunFinished(filter.id());
        assertThat(firstRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(firstRun.processedCount()).isEqualTo(1);
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(1);
        assertThat(mailFilterRunRepository.findRuns(filter.id(), 0, 20).totalElements())
                .isEqualTo(2);

        jdbcTemplate.update(
                "UPDATE mail_filter_run SET started_at = CURRENT_TIMESTAMP - interval '10 minutes' "
                        + "WHERE id = ?",
                firstRun.id());
        filter = mailFilterRepository.save(filter.deactivate());
        assertThat(scheduledExecutionUseCase.runDueFilters()).isZero();
        assertThat(mailFilterRunRepository.findRuns(filter.id(), 0, 20).totalElements())
                .isEqualTo(2);

        filter = mailFilterRepository.save(filter.activate());
        assertThat(scheduledExecutionUseCase.runDueFilters()).isEqualTo(1);
        MailFilterRun secondRun = awaitLatestRunFinished(filter.id());
        assertThat(secondRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(secondRun.id()).isNotEqualTo(firstRun.id());
        assertThat(mailFilterRunRepository.findRuns(filter.id(), 0, 20).totalElements())
                .isEqualTo(3);
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(1);
    }

    @Test
    void closesOrphanUnfinishedRunAndStartsNewScheduledRun() throws Exception {
        MailAccount account = saveAccount(
                "mf-sched-it-orphan", root.id(), MailAccountStatus.CONNECTED);
        MailMessageRecord message = saveMessage(account, "g-sched-orphan");
        MailFilter filter = saveActiveFilter(account, "mf-sched-it-orphan-filter", 5);
        MailFilterRun orphan = mailFilterRunRepository.startRun(MailFilterRun.start(
                filter.id(), MailFilterRunTrigger.SCHEDULED, null,
                Instant.now().minus(Duration.ofMinutes(10))));

        assertThat(scheduledExecutionUseCase.runDueFilters()).isEqualTo(1);

        MailFilterRun newRun = awaitLatestRunFinished(filter.id());
        assertThat(newRun.id()).isNotEqualTo(orphan.id());
        assertThat(newRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(newRun.processedCount()).isEqualTo(1);
        MailFilterRun closedOrphan = mailFilterRunRepository.findById(orphan.id()).orElseThrow();
        assertThat(closedOrphan.finishedAt()).isNotNull();
        assertThat(closedOrphan.result()).isEqualTo(MailFilterRunResult.FAILED);
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(filter.id(), message.id())).isEqualTo(1);
    }

    private MailFilterRun awaitLatestRunFinished(Long filterId) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        MailFilterRun latest = null;
        while (System.nanoTime() < deadline) {
            List<MailFilterRun> content =
                    mailFilterRunRepository.findRuns(filterId, 0, 1).content();
            if (!content.isEmpty()) {
                latest = content.get(0);
                if (latest.finishedAt() != null && !isLockActive(filterId)) {
                    return latest;
                }
            }
            Thread.sleep(25);
        }
        throw new AssertionError(
                "Mail filter scheduled run did not complete: filterId=" + filterId
                        + " latest=" + latest + " locked=" + isLockActive(filterId));
    }

    private boolean isLockActive(Long filterId) {
        Integer active = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM shedlock WHERE name = ? AND lock_until > CURRENT_TIMESTAMP",
                Integer.class,
                "mail-filter-run-" + filterId);
        return active != null && active > 0;
    }

    private void seedFinishedRun(MailFilter filter, Instant startedAt) {
        MailFilterRun started = mailFilterRunRepository.startRun(MailFilterRun.start(
                filter.id(), MailFilterRunTrigger.SCHEDULED, null, startedAt));
        mailFilterRunRepository.finishRun(started.finish(startedAt.plusSeconds(30), 0, 0));
    }

    private MailAccount saveAccount(String name, Long groupId, MailAccountStatus status) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, groupId, status, null, null, null, null,
                NOW, 0));
    }

    private MailFilter saveActiveFilter(MailAccount account, String name, int periodicity) {
        return mailFilterRepository.save(MailFilter.create(
                        account.id(),
                        name,
                        null,
                        criteria(),
                        IdempotentExampleProcessor.CODE,
                        periodicity,
                        NOW)
                .activate());
    }

    private MailMessageRecord saveMessage(MailAccount account, String gmailId) {
        return mailMessageRepository.saveMessageWithAttachments(
                new MailMessageRecord(
                        null,
                        account.id(),
                        gmailId,
                        "thread-" + gmailId,
                        "sender@example.com",
                        List.of("dest@example.com"),
                        "Factura " + gmailId,
                        NOW,
                        NOW,
                        false,
                        "snippet-" + gmailId),
                List.of());
    }

    private static MailFilterCriteria criteria() {
        return new MailFilterCriteria(
                null, new TextCriterion(MatchMode.CONTAINS, "Factura"), null, null, null);
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM mail_filter_execution WHERE filter_id IN "
                + "(SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-sched-it-%'))");
        jdbcTemplate.update("DELETE FROM mail_filter_run WHERE filter_id IN "
                + "(SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-sched-it-%'))");
        jdbcTemplate.update("DELETE FROM audit_log WHERE entity_type = 'MAIL_FILTER' "
                + "AND entity_id IN (SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-sched-it-%'))");
        jdbcTemplate.update("DELETE FROM shedlock WHERE name LIKE 'mail-filter-run-%'");
        jdbcTemplate.update("DELETE FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-sched-it-%')");
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-sched-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mf-sched-it-%'");
    }
}
