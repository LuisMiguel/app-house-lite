package com.apphouse.mailbox.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailSyncResult;
import com.apphouse.mailbox.domain.model.MailSyncState;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailSyncStateRepository;
import com.apphouse.support.PostgresTestSupport;
import java.time.Instant;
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
        "app.initial-admin-email=mail-persist-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class MailSyncStatePersistenceIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant WATERMARK = Instant.parse("2026-12-24T12:00:00Z");

    @Autowired
    private MailSyncStateRepository mailSyncStateRepository;

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group root;
    private Group team;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        root = groupRepository.findRoot().orElseThrow();
        team = saveGroup("mail-sync-it-team", root.id());
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void savesAndUpdatesSingleStatePerAccount() {
        MailAccount account = saveAccount("mail-sync-it-account-1");
        assertThat(mailSyncStateRepository.findByAccountId(account.id())).isEmpty();

        MailSyncState saved = mailSyncStateRepository.save(new MailSyncState(
                account.id(), null, NOW, MailSyncResult.FAILED, 0));

        assertThat(saved).isEqualTo(new MailSyncState(
                account.id(), null, NOW, MailSyncResult.FAILED, 0));
        assertThat(mailSyncStateRepository.findByAccountId(account.id())).contains(saved);

        MailSyncState updated = mailSyncStateRepository.save(new MailSyncState(
                account.id(), WATERMARK, NOW.plusSeconds(60), MailSyncResult.PARTIAL, 7));

        assertThat(mailSyncStateRepository.findByAccountId(account.id())).contains(updated);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM mail_sync_state WHERE account_id = ?",
                Integer.class, account.id());
        assertThat(rows).isEqualTo(1);
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT watermark, last_sync_at, result, new_messages_count "
                        + "FROM mail_sync_state WHERE account_id = ?", account.id());
        assertThat(row.get("result")).isEqualTo("PARTIAL");
        assertThat(row.get("new_messages_count")).isEqualTo(7);
        assertThat(((java.sql.Timestamp) row.get("watermark")).toInstant()).isEqualTo(WATERMARK);
    }

    @Test
    void persistsAttachmentsReconciledAtAndPreservesItWhenRecordingLaterOutcome() {
        MailAccount account = saveAccount("mail-sync-it-account-reconciled");
        Instant reconciled = NOW.minusSeconds(300);

        MailSyncState marked = mailSyncStateRepository.save(new MailSyncState(
                account.id(), WATERMARK, NOW, MailSyncResult.SUCCESS, 3, reconciled));
        assertThat(marked.attachmentsReconciledAt()).isEqualTo(reconciled);
        assertThat(mailSyncStateRepository.findByAccountId(account.id())).contains(marked);
        java.sql.Timestamp stored = jdbcTemplate.queryForObject(
                "SELECT attachments_reconciled_at FROM mail_sync_state WHERE account_id = ?",
                java.sql.Timestamp.class, account.id());
        assertThat(stored.toInstant()).isEqualTo(reconciled);

        MailSyncState outcome = marked.withOutcome(
                WATERMARK.plusSeconds(60), NOW.plusSeconds(120), MailSyncResult.FAILED, 0);
        MailSyncState saved = mailSyncStateRepository.save(outcome);
        assertThat(saved.attachmentsReconciledAt()).isEqualTo(reconciled);
        assertThat(mailSyncStateRepository.findByAccountId(account.id())).contains(saved);
    }

    @Test
    void enforcesForeignKeyChecksAndCascadesOnAccountDeletion() {
        assertThatThrownBy(() -> mailSyncStateRepository.save(new MailSyncState(
                999999L, null, NOW, MailSyncResult.SUCCESS, 0)))
                .isInstanceOf(DataIntegrityViolationException.class);

        MailAccount account = saveAccount("mail-sync-it-account-constraints");
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO mail_sync_state (account_id, last_sync_at, result, new_messages_count) "
                        + "VALUES (?, CURRENT_TIMESTAMP, ?, 0)",
                account.id(), "UNKNOWN"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO mail_sync_state (account_id, last_sync_at, result, new_messages_count) "
                        + "VALUES (?, CURRENT_TIMESTAMP, ?, -1)",
                account.id(), "SUCCESS"))
                .isInstanceOf(DataIntegrityViolationException.class);

        mailSyncStateRepository.save(new MailSyncState(
                account.id(), WATERMARK, NOW, MailSyncResult.SUCCESS, 2));
        assertThat(mailSyncStateRepository.findByAccountId(account.id())).isPresent();

        mailAccountRepository.deleteById(account.id());

        assertThat(mailAccountRepository.findById(account.id())).isEmpty();
        assertThat(mailSyncStateRepository.findByAccountId(account.id())).isEmpty();
    }

    private MailAccount saveAccount(String name) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, team.id(),
                MailAccountStatus.PENDING_AUTH, null, null, null, null, NOW, 0));
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mail-sync-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'mail-sync-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
