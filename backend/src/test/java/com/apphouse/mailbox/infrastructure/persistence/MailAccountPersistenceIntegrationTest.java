package com.apphouse.mailbox.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountEmailDuplicatedException;
import com.apphouse.mailbox.domain.model.MailAccountPage;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.support.PostgresTestSupport;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=mail-persist-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class MailAccountPersistenceIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant CONNECTED_AT = Instant.parse("2026-12-24T10:00:00Z");

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group root;
    private Group team;
    private Group child;
    private Group outside;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        root = groupRepository.findRoot().orElseThrow();
        team = saveGroup("mail-it-team", root.id());
        child = saveGroup("mail-it-child", team.id());
        outside = saveGroup("mail-it-outside", root.id());
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void savesAndLoadsAllColumnsWithGeneratedIdentityAndZeroVersion() {
        MailAccount saved = mailAccountRepository.save(new MailAccount(
                null, "mail-it-full", "User@Gmail.com", " Team mailbox ", team.id(),
                MailAccountStatus.CONNECTED, "encrypted-token", CONNECTED_AT, NOW,
                "MAIL_ACCOUNT_EMAIL_MISMATCH", NOW, 0));

        assertThat(saved.id()).isNotNull();
        assertThat(saved.version()).isZero();
        assertThat(saved.email()).isEqualTo("user@gmail.com");
        assertThat(saved.description()).isEqualTo("Team mailbox");

        MailAccount reloaded = mailAccountRepository.findById(saved.id()).orElseThrow();
        assertThat(reloaded.name()).isEqualTo("mail-it-full");
        assertThat(reloaded.email()).isEqualTo("user@gmail.com");
        assertThat(reloaded.description()).isEqualTo("Team mailbox");
        assertThat(reloaded.groupId()).isEqualTo(team.id());
        assertThat(reloaded.status()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(reloaded.refreshTokenEncrypted()).isEqualTo("encrypted-token");
        assertThat(reloaded.connectedAt()).isEqualTo(CONNECTED_AT);
        assertThat(reloaded.lastErrorAt()).isEqualTo(NOW);
        assertThat(reloaded.lastErrorMessage()).isEqualTo("MAIL_ACCOUNT_EMAIL_MISMATCH");
        assertThat(reloaded.createdAt()).isEqualTo(NOW);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT name, email, description, status, refresh_token_encrypted, version "
                        + "FROM mail_account WHERE id = ?", saved.id());
        assertThat(row.get("name")).isEqualTo("mail-it-full");
        assertThat(row.get("email")).isEqualTo("user@gmail.com");
        assertThat(row.get("description")).isEqualTo("Team mailbox");
        assertThat(row.get("status")).isEqualTo("CONNECTED");
        assertThat(row.get("refresh_token_encrypted")).isEqualTo("encrypted-token");
        assertThat(row.get("version")).isEqualTo(0);
    }

    @Test
    void rejectsMissingGroupForeignKeyAndMissingNameOrInvalidStatus() {
        MailAccount orphan = new MailAccount(
                null, "mail-it-orphan", "orphan@example.com", null, 999999L,
                MailAccountStatus.PENDING_AUTH, null, null, null, null, NOW, 0);

        assertThatThrownBy(() -> mailAccountRepository.save(orphan))
                .isInstanceOf(DataIntegrityViolationException.class)
                .isNotInstanceOf(MailAccountEmailDuplicatedException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO mail_account (name, group_id, status, created_at, version) "
                        + "VALUES (?, ?, ?, CURRENT_TIMESTAMP, 0)",
                "mail-it-bad-status", team.id(), "UNKNOWN"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void emailIsUniqueCaseInsensitiveAndSchemaStillAllowsLegacyNulls() {
        mailAccountRepository.save(new MailAccount(
                null, "mail-it-email-1", "Mixed@Case.com", null, team.id(),
                MailAccountStatus.CONNECTED, "enc", CONNECTED_AT, null, null, NOW, 0));

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO mail_account (name, email, group_id, status, created_at, version) "
                        + "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, 0)",
                "mail-it-email-raw", "MIXED@CASE.COM", team.id(), "PENDING_AUTH"))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> mailAccountRepository.save(new MailAccount(
                null, "mail-it-email-2", "MIXED@CASE.COM", null, child.id(),
                MailAccountStatus.PENDING_AUTH, null, null, null, null, NOW, 0)))
                .isInstanceOf(MailAccountEmailDuplicatedException.class);

        jdbcTemplate.update(
                "INSERT INTO mail_account (name, email, group_id, status, created_at, version) "
                        + "VALUES (?, NULL, ?, ?, CURRENT_TIMESTAMP, 0)",
                "mail-it-null-1", team.id(), "PENDING_AUTH");
        jdbcTemplate.update(
                "INSERT INTO mail_account (name, email, group_id, status, created_at, version) "
                        + "VALUES (?, NULL, ?, ?, CURRENT_TIMESTAMP, 0)",
                "mail-it-null-2", child.id(), "PENDING_AUTH");

        assertThat(mailAccountRepository.findByEmailIgnoreCase("mixed@case.com"))
                .map(MailAccount::name)
                .contains("mail-it-email-1");
        assertThat(mailAccountRepository.findByEmailIgnoreCase("missing@case.com")).isEmpty();
    }

    @Test
    void migrationV13AddsOnlyNullableDescriptionColumn() {
        Integer applied = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history "
                        + "WHERE version = '13' AND success = true",
                Integer.class);
        Map<String, Object> description = jdbcTemplate.queryForMap(
                "SELECT data_type, character_maximum_length, is_nullable "
                        + "FROM information_schema.columns "
                        + "WHERE table_name = 'mail_account' AND column_name = 'description'");
        Map<String, Object> email = jdbcTemplate.queryForMap(
                "SELECT data_type, character_maximum_length, is_nullable "
                        + "FROM information_schema.columns "
                        + "WHERE table_name = 'mail_account' AND column_name = 'email'");

        assertThat(applied).isEqualTo(1);
        assertThat(description)
                .containsEntry("data_type", "character varying")
                .containsEntry("character_maximum_length", 500)
                .containsEntry("is_nullable", "YES");
        assertThat(email)
                .containsEntry("data_type", "character varying")
                .containsEntry("character_maximum_length", 320)
                .containsEntry("is_nullable", "YES");
    }

    @Test
    void optimisticLockDetectsStaleVersionAndIncrementsOnUpdate() {
        MailAccount saved = mailAccountRepository.save(new MailAccount(
                null, "mail-it-optimistic", "optimistic@example.com", null, team.id(),
                MailAccountStatus.PENDING_AUTH, null, null, null, null, NOW, 0));

        MailAccount updated = mailAccountRepository.save(
                saved.withDetails("mail-it-renamed", "mail-it-description", null, 0));
        assertThat(updated.version()).isEqualTo(1);
        assertThat(updated.name()).isEqualTo("mail-it-renamed");
        assertThat(updated.description()).isEqualTo("mail-it-description");

        assertThatThrownBy(() -> mailAccountRepository.save(
                saved.withDetails("mail-it-stale", null, null, 0)))
                .isInstanceOf(OptimisticLockingFailureException.class);

        MailAccount reloaded = mailAccountRepository.findById(saved.id()).orElseThrow();
        assertThat(reloaded.name()).isEqualTo("mail-it-renamed");
        assertThat(reloaded.version()).isEqualTo(1);
    }

    @Test
    void findVisiblePageFiltersSubtreeAndPaginatesOrderedByIdAscending() {
        MailAccount first = saveAccount("mail-it-page-1", team.id());
        MailAccount second = saveAccount("mail-it-page-2", child.id());
        saveAccount("mail-it-page-outside", outside.id());
        MailAccount fourth = saveAccount("mail-it-page-4", team.id());

        MailAccountPage page = mailAccountRepository.findVisiblePage(
                Set.of(team.id(), child.id()), 0, 2);

        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.content()).extracting(MailAccount::id)
                .containsExactly(first.id(), second.id());

        MailAccountPage pageTwo = mailAccountRepository.findVisiblePage(
                Set.of(team.id(), child.id()), 1, 2);

        assertThat(pageTwo.content()).extracting(MailAccount::id)
                .containsExactly(fourth.id());

        MailAccountPage pageBeyond = mailAccountRepository.findVisiblePage(
                Set.of(team.id(), child.id()), 5, 2);
        assertThat(pageBeyond.content()).isEmpty();
        assertThat(pageBeyond.totalElements()).isEqualTo(3);

        MailAccountPage emptyScope = mailAccountRepository.findVisiblePage(Set.of(), 0, 20);
        assertThat(emptyScope.content()).isEmpty();
        assertThat(emptyScope.totalElements()).isZero();
    }

    @Test
    void deleteRemovesAccountAndGroupDeletionIsRestrictedByForeignKey() {
        MailAccount saved = saveAccount("mail-it-delete", child.id());

        assertThatThrownBy(() -> groupRepository.deleteById(child.id()))
                .isInstanceOf(DataIntegrityViolationException.class);

        mailAccountRepository.deleteById(saved.id());

        assertThat(mailAccountRepository.findById(saved.id())).isEmpty();
        groupRepository.deleteById(child.id());
        assertThat(groupRepository.findById(child.id())).isEmpty();
    }

    private MailAccount saveAccount(String name, Long groupId) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, groupId, MailAccountStatus.PENDING_AUTH,
                null, null, null, null, NOW, 0));
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mail-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'mail-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
