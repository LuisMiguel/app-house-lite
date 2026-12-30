package com.apphouse.mailfilters.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import com.apphouse.mailfilters.domain.model.MailFilterExecutionPage;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionView;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunInProgressException;
import com.apphouse.mailfilters.domain.model.MailFilterRunPage;
import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterHistoryPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.support.PostgresTestSupport;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=mail-filter-exec-persist-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mail-filters.execution.poll-cron=-"
})
class MailFilterExecutionPersistenceIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-26T10:01:00Z");
    private static final Instant T2 = Instant.parse("2026-12-26T10:02:00Z");
    private static final Instant T3 = Instant.parse("2026-12-26T10:03:00Z");
    private static final Instant T4 = Instant.parse("2026-12-26T10:04:00Z");
    private static final Instant D1 = Instant.parse("2026-12-20T08:00:00Z");
    private static final Instant D2 = Instant.parse("2026-12-21T08:00:00Z");
    private static final Instant D3 = Instant.parse("2026-12-22T08:00:00Z");
    private static final MailFilterCriteria CRITERIA = new MailFilterCriteria(
            new TextCriterion(MatchMode.CONTAINS, "invoice"), null, null, null, null);

    @Autowired
    private MailFilterRepository mailFilterRepository;

    @Autowired
    private MailFilterRunRepository mailFilterRunRepository;

    @Autowired
    private MailFilterExecutionRepository mailFilterExecutionRepository;

    @Autowired
    private MailFilterHistoryPort mailFilterHistoryPort;

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private MailMessageRepository mailMessageRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group team;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        Group root = groupRepository.findRoot().orElseThrow();
        team = groupRepository.save(new Group(
                null, "mail-filter-exec-it-team", "desc", root.id(), NOW));
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void persistsRunsWithUniqueUnfinishedConstraintOrderingAndPages() {
        MailAccount account = saveAccount("mail-filter-exec-it-run-account");
        MailFilter filterA = saveFilter(account.id(), "Run filter A");
        MailFilter filterB = saveFilter(account.id(), "Run filter B");

        MailFilterRun run1 = mailFilterRunRepository.startRun(
                MailFilterRun.start(filterA.id(), MailFilterRunTrigger.SCHEDULED, null, T1));

        assertThat(run1.id()).isNotNull();
        assertThat(run1.filterId()).isEqualTo(filterA.id());
        assertThat(run1.startedAt()).isEqualTo(T1);
        assertThat(run1.finishedAt()).isNull();
        assertThat(run1.trigger()).isEqualTo(MailFilterRunTrigger.SCHEDULED);
        assertThat(run1.actorId()).isNull();
        assertThat(run1.processedCount()).isZero();
        assertThat(run1.errorCount()).isZero();
        assertThat(run1.result()).isNull();
        assertThat(mailFilterRunRepository.findById(run1.id())).contains(run1);

        assertThat(mailFilterRunRepository.existsUnfinishedByFilterId(filterA.id())).isTrue();
        assertThat(mailFilterRunRepository.existsByFilterId(filterA.id())).isTrue();
        assertThat(mailFilterRunRepository.existsByFilterId(filterB.id())).isFalse();
        assertThat(mailFilterRunRepository.findUnfinishedByFilterId(filterA.id()))
                .containsExactly(run1);
        assertThat(mailFilterRunRepository.findLatestStartedAt(filterA.id())).contains(T1);
        assertThat(mailFilterRunRepository.findLatestStartedAt(filterB.id())).isEmpty();

        assertThatThrownBy(() -> mailFilterRunRepository.startRun(
                MailFilterRun.start(filterA.id(), MailFilterRunTrigger.MANUAL, 9L, T2)))
                .isInstanceOf(MailFilterRunInProgressException.class);

        MailFilterRun runB = mailFilterRunRepository.startRun(
                MailFilterRun.start(filterB.id(), MailFilterRunTrigger.MANUAL, 9L, T2));
        assertThat(runB.actorId()).isEqualTo(9L);

        MailFilterRun run1Finished = mailFilterRunRepository.finishRun(run1.finish(T2, 5, 1));
        assertThat(run1Finished.finishedAt()).isEqualTo(T2);
        assertThat(run1Finished.result()).isEqualTo(MailFilterRunResult.PARTIAL);
        assertThat(mailFilterRunRepository.findById(run1.id()))
                .map(MailFilterRun::result).contains(MailFilterRunResult.PARTIAL);
        assertThat(mailFilterRunRepository.existsUnfinishedByFilterId(filterA.id())).isFalse();
        assertThat(mailFilterRunRepository.findUnfinishedByFilterId(filterA.id())).isEmpty();

        MailFilterRun run2 = mailFilterRunRepository.startRun(
                MailFilterRun.start(filterA.id(), MailFilterRunTrigger.SCHEDULED, null, T3));
        mailFilterRunRepository.finishRun(run2.finish(T4, 2, 0));

        MailFilterRunPage firstPage = mailFilterRunRepository.findRuns(filterA.id(), 0, 1);
        assertThat(firstPage.content()).extracting(MailFilterRun::id)
                .containsExactly(run2.id());
        assertThat(firstPage.totalElements()).isEqualTo(2);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(firstPage.page()).isZero();
        assertThat(firstPage.size()).isEqualTo(1);

        MailFilterRunPage secondPage = mailFilterRunRepository.findRuns(filterA.id(), 1, 1);
        assertThat(secondPage.content()).extracting(MailFilterRun::id)
                .containsExactly(run1.id());
        assertThat(mailFilterRunRepository.findLatestStartedAt(filterA.id())).contains(T3);
        assertThat(mailFilterRunRepository.findRuns(filterA.id(), 5, 1).content()).isEmpty();
    }

    @Test
    void persistsExecutionsWithCompositeKeyStatusFilterJoinAndCounts() {
        MailAccount account = saveAccount("mail-filter-exec-it-page-account");
        MailFilter filterA = saveFilter(account.id(), "Execution filter A");
        MailFilter filterB = saveFilter(account.id(), "Execution filter B");
        MailMessageRecord m1 = saveMessage(
                account.id(), "exec-m1", D1, "old@example.com", "Old subject");
        MailMessageRecord m2 = saveMessage(
                account.id(), "exec-m2", D2, "mid@example.com", "Middle subject");
        MailMessageRecord m3 = saveMessage(
                account.id(), "exec-m3", D3, "new1@example.com", "Newest first");
        MailMessageRecord m4 = saveMessage(
                account.id(), "exec-m4", D3, "new2@example.com", "Newest second");

        mailFilterExecutionRepository.save(MailFilterExecution.pending(filterA.id(), m1.id(), T1)
                .processed(T2, 1));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(filterA.id(), m2.id(), T1)
                .failed(T2, 2, "PROCESSOR_EXCEPTION", T3));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(filterA.id(), m3.id(), T1)
                .failed(T2, 5, "PROCESSOR_EXCEPTION", null));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(filterA.id(), m4.id(), T1));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(filterB.id(), m1.id(), T1)
                .processed(T2, 1));

        assertThat(mailFilterExecutionRepository.find(filterA.id(), m1.id()))
                .map(MailFilterExecution::status).contains(MailFilterExecutionStatus.PROCESSED);
        assertThat(mailFilterExecutionRepository.find(filterA.id(), 999999L)).isEmpty();
        assertThat(mailFilterExecutionRepository.findStatus(filterA.id(), m2.id()))
                .contains(MailFilterExecutionStatus.ERROR);
        assertThat(mailFilterExecutionRepository.findStatus(filterA.id(), 999999L)).isEmpty();
        assertThat(mailFilterExecutionRepository.existsByFilterId(filterA.id())).isTrue();
        assertThat(mailFilterExecutionRepository.existsByFilterId(999999L)).isFalse();

        MailFilterExecutionPage all = mailFilterExecutionRepository.findPage(
                filterA.id(), null, 0, 20);
        assertThat(all.content()).extracting(MailFilterExecutionView::messageId)
                .containsExactly(m4.id(), m3.id(), m2.id(), m1.id());
        assertThat(all.content().get(0))
                .isEqualTo(new MailFilterExecutionView(
                        m4.id(), MailFilterExecutionStatus.PENDING, 0, null, null, T1, null,
                        "Newest second", "new2@example.com", D3));
        assertThat(all.content().get(1).status()).isEqualTo(MailFilterExecutionStatus.FAILED);
        assertThat(all.content().get(1).attempts()).isEqualTo(5);
        assertThat(all.content().get(1).lastError()).isEqualTo("PROCESSOR_EXCEPTION");
        assertThat(all.content().get(2).lastError()).isEqualTo("PROCESSOR_EXCEPTION");
        assertThat(all.content().get(2).nextAttemptAt()).isEqualTo(T3);
        assertThat(all.content().get(3).processedAt()).isEqualTo(T2);
        assertThat(all.totalElements()).isEqualTo(4);
        assertThat(all.totalPages()).isEqualTo(1);

        MailFilterExecutionPage errors = mailFilterExecutionRepository.findPage(
                filterA.id(), MailFilterExecutionStatus.ERROR, 0, 20);
        assertThat(errors.content()).extracting(MailFilterExecutionView::messageId)
                .containsExactly(m2.id());

        MailFilterExecutionPage firstPage = mailFilterExecutionRepository.findPage(
                filterA.id(), null, 0, 2);
        assertThat(firstPage.content()).extracting(MailFilterExecutionView::messageId)
                .containsExactly(m4.id(), m3.id());
        assertThat(firstPage.totalElements()).isEqualTo(4);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        MailFilterExecutionPage secondPage = mailFilterExecutionRepository.findPage(
                filterA.id(), null, 1, 2);
        assertThat(secondPage.content()).extracting(MailFilterExecutionView::messageId)
                .containsExactly(m2.id(), m1.id());

        Map<MailFilterExecutionStatus, Long> counts =
                mailFilterExecutionRepository.countByStatus(filterA.id());
        assertThat(counts)
                .containsEntry(MailFilterExecutionStatus.PROCESSED, 1L)
                .containsEntry(MailFilterExecutionStatus.ERROR, 1L)
                .containsEntry(MailFilterExecutionStatus.FAILED, 1L)
                .containsEntry(MailFilterExecutionStatus.PENDING, 1L)
                .hasSize(4);
        assertThat(mailFilterExecutionRepository.countByStatus(filterB.id()))
                .containsExactly(Map.entry(MailFilterExecutionStatus.PROCESSED, 1L));
        assertThat(mailFilterExecutionRepository.countByStatus(999999L)).isEmpty();

        MailFilterExecution updated = mailFilterExecutionRepository.save(
                MailFilterExecution.pending(filterA.id(), m4.id(), T1).processed(T4, 1));
        assertThat(updated.status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(mailFilterExecutionRepository.find(filterA.id(), m4.id()))
                .map(MailFilterExecution::status).contains(MailFilterExecutionStatus.PROCESSED);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM mail_filter WHERE id = ?", filterA.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM mail_message WHERE id = ?", m1.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void resetForReprocessResetsRetryableOrAllRowsAndIsolatesOtherFilters() {
        MailAccount account = saveAccount("mail-filter-exec-it-reset-account");
        MailFilter filterA = saveFilter(account.id(), "Reset filter A");
        MailFilter filterB = saveFilter(account.id(), "Reset filter B");
        MailMessageRecord m1 = saveMessage(
                account.id(), "reset-m1", D1, "a@example.com", "Subject 1");
        MailMessageRecord m2 = saveMessage(
                account.id(), "reset-m2", D2, "b@example.com", "Subject 2");
        MailMessageRecord m3 = saveMessage(
                account.id(), "reset-m3", D3, "c@example.com", "Subject 3");
        MailMessageRecord m4 = saveMessage(
                account.id(), "reset-m4", D3, "d@example.com", "Subject 4");

        mailFilterExecutionRepository.save(new MailFilterExecution(
                filterA.id(), m1.id(), MailFilterExecutionStatus.PENDING, 0, null, null, T1, null));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(filterA.id(), m2.id(), T1)
                .processed(T2, 1));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(filterA.id(), m3.id(), T1)
                .failed(T2, 2, "PROCESSOR_EXCEPTION", T3));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(filterA.id(), m4.id(), T1)
                .failed(T2, 5, "PROCESSOR_EXCEPTION", null));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(filterB.id(), m1.id(), T1)
                .processed(T2, 1));

        assertThat(mailFilterExecutionRepository.resetForReprocess(filterA.id(), false, NOW))
                .isEqualTo(2);

        assertThat(mailFilterExecutionRepository.find(filterA.id(), m1.id()))
                .map(MailFilterExecution::nextAttemptAt).contains(T1);
        assertThat(mailFilterExecutionRepository.find(filterA.id(), m2.id()))
                .map(MailFilterExecution::status).contains(MailFilterExecutionStatus.PROCESSED);
        assertThat(mailFilterExecutionRepository.find(filterA.id(), m3.id())).get()
                .satisfies(execution -> {
                    assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.PENDING);
                    assertThat(execution.attempts()).isZero();
                    assertThat(execution.lastError()).isNull();
                    assertThat(execution.lastAttemptAt()).isNull();
                    assertThat(execution.nextAttemptAt()).isEqualTo(NOW);
                    assertThat(execution.processedAt()).isNull();
                });
        assertThat(mailFilterExecutionRepository.find(filterA.id(), m4.id()))
                .map(MailFilterExecution::status).contains(MailFilterExecutionStatus.PENDING);
        assertThat(mailFilterExecutionRepository.find(filterB.id(), m1.id()))
                .map(MailFilterExecution::status).contains(MailFilterExecutionStatus.PROCESSED);

        assertThat(mailFilterExecutionRepository.resetForReprocess(filterA.id(), true, T4))
                .isEqualTo(4);

        for (MailMessageRecord message : List.of(m1, m2, m3, m4)) {
            assertThat(mailFilterExecutionRepository.find(filterA.id(), message.id())).get()
                    .satisfies(execution -> {
                        assertThat(execution.status())
                                .isEqualTo(MailFilterExecutionStatus.PENDING);
                        assertThat(execution.attempts()).isZero();
                        assertThat(execution.lastError()).isNull();
                        assertThat(execution.lastAttemptAt()).isNull();
                        assertThat(execution.nextAttemptAt()).isEqualTo(T4);
                        assertThat(execution.processedAt()).isNull();
                    });
        }
        assertThat(mailFilterExecutionRepository.find(filterB.id(), m1.id()))
                .map(MailFilterExecution::status).contains(MailFilterExecutionStatus.PROCESSED);
        assertThat(mailFilterExecutionRepository.resetForReprocess(filterB.id(), true, T4))
                .isEqualTo(1);
        assertThat(mailFilterExecutionRepository.resetForReprocess(999999L, true, T4))
                .isZero();
    }

    @Test
    void historyAdapterReflectsRunsAndExecutions() {
        MailAccount account = saveAccount("mail-filter-exec-it-history-account");
        MailFilter withRun = saveFilter(account.id(), "History run filter");
        MailFilter withExecution = saveFilter(account.id(), "History execution filter");
        MailFilter withoutHistory = saveFilter(account.id(), "History empty filter");
        MailMessageRecord message = saveMessage(
                account.id(), "history-m1", D1, "a@example.com", "Subject");

        assertThat(mailFilterHistoryPort.hasProcessingHistory(withRun.id())).isFalse();
        assertThat(mailFilterHistoryPort.hasProcessingHistory(withExecution.id())).isFalse();
        assertThat(mailFilterHistoryPort.hasProcessingHistory(withoutHistory.id())).isFalse();

        mailFilterRunRepository.startRun(
                MailFilterRun.start(withRun.id(), MailFilterRunTrigger.SCHEDULED, null, T1));
        mailFilterExecutionRepository.save(
                MailFilterExecution.pending(withExecution.id(), message.id(), T1));

        assertThat(mailFilterHistoryPort.hasProcessingHistory(withRun.id())).isTrue();
        assertThat(mailFilterHistoryPort.hasProcessingHistory(withExecution.id())).isTrue();
        assertThat(mailFilterHistoryPort.hasProcessingHistory(withoutHistory.id())).isFalse();
    }

    private MailAccount saveAccount(String name) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, team.id(),
                MailAccountStatus.PENDING_AUTH, null, null, null, null, NOW, 0));
    }

    private MailFilter saveFilter(Long accountId, String name) {
        return mailFilterRepository.save(MailFilter.create(
                accountId, name, null, CRITERIA, "EXAMPLE_A", 5, NOW));
    }

    private MailMessageRecord saveMessage(
            Long accountId, String gmailId, Instant receivedAt, String sender, String subject) {
        return mailMessageRepository.saveMessageWithAttachments(
                new MailMessageRecord(
                        null, accountId, gmailId, "thread-" + gmailId, sender,
                        List.of("to@example.com"), subject, receivedAt, NOW, false, "snippet"),
                List.of());
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM mail_filter_execution WHERE filter_id IN "
                + "(SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-filter-exec-it-%'))");
        jdbcTemplate.update("DELETE FROM mail_filter_run WHERE filter_id IN "
                + "(SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-filter-exec-it-%'))");
        jdbcTemplate.update("DELETE FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-filter-exec-it-%')");
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-filter-exec-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mail-filter-exec-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group "
                    + "WHERE name LIKE 'mail-filter-exec-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
