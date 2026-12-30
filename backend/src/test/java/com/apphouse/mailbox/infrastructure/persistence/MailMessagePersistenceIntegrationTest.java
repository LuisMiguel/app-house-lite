package com.apphouse.mailbox.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageFilter;
import com.apphouse.mailbox.domain.model.MailMessagePage;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAccountUsagePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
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
        "app.initial-admin-email=mail-persist-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class MailMessagePersistenceIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant D1 = Instant.parse("2026-12-20T10:00:00Z");
    private static final Instant D2 = Instant.parse("2026-12-21T10:00:00Z");
    private static final Instant D3 = Instant.parse("2026-12-22T10:00:00Z");

    @Autowired
    private MailMessageRepository mailMessageRepository;

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private MailAccountUsagePort mailAccountUsagePort;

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
        team = saveGroup("mail-msg-it-team", root.id());
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void persistsMessageAndAttachmentsAtomicallyWithDefaults() {
        MailAccount account = saveAccount("mail-msg-it-account-1");
        MailMessageRecord message = new MailMessageRecord(
                null, account.id(), "g-1", "thread-1", "Sender <sender@example.com>",
                List.of("to@example.com", "cc@example.com"), "Subject", D1, NOW, true,
                "snippet");
        List<MailAttachmentRecord> attachments = List.of(
                new MailAttachmentRecord(
                        null, null, "1.2", "att-1", "doc.pdf", "application/pdf", 42L,
                        null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null),
                new MailAttachmentRecord(
                        null, null, "1.3", null, null, "text/plain", 0L,
                        null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null));

        MailMessageRecord saved =
                mailMessageRepository.saveMessageWithAttachments(message, attachments);

        assertThat(saved.id()).isNotNull();
        assertThat(saved.accountId()).isEqualTo(account.id());
        assertThat(saved.gmailMessageId()).isEqualTo("g-1");
        assertThat(saved.threadId()).isEqualTo("thread-1");
        assertThat(saved.sender()).isEqualTo("Sender <sender@example.com>");
        assertThat(saved.recipients()).containsExactly("to@example.com", "cc@example.com");
        assertThat(saved.subject()).isEqualTo("Subject");
        assertThat(saved.receivedAt()).isEqualTo(D1);
        assertThat(saved.readAt()).isEqualTo(NOW);
        assertThat(saved.hasAttachments()).isTrue();
        assertThat(saved.snippet()).isEqualTo("snippet");

        assertThat(mailMessageRepository.findById(saved.id())).contains(saved);
        assertThat(mailMessageRepository.findById(Long.MAX_VALUE)).isEmpty();
        assertThat(mailMessageRepository.existsByAccountIdAndGmailMessageId(account.id(), "g-1"))
                .isTrue();
        assertThat(mailMessageRepository.existsByAccountIdAndGmailMessageId(account.id(), "other"))
                .isFalse();
        assertThat(mailMessageRepository.existsByAccountId(account.id())).isTrue();
        assertThat(mailMessageRepository.existsByAccountId(Long.MAX_VALUE)).isFalse();

        List<MailAttachmentRecord> loaded =
                mailMessageRepository.findAttachmentsByMessageId(saved.id());
        assertThat(loaded).hasSize(2);
        MailAttachmentRecord first = loaded.get(0);
        assertThat(first.id()).isNotNull().isGreaterThan(0L);
        assertThat(first.messageId()).isEqualTo(saved.id());
        assertThat(first.partId()).isEqualTo("1.2");
        assertThat(first.gmailAttachmentId()).isEqualTo("att-1");
        assertThat(first.filename()).isEqualTo("doc.pdf");
        assertThat(first.mimeType()).isEqualTo("application/pdf");
        assertThat(first.sizeBytes()).isEqualTo(42L);
        assertThat(first.sha256()).isNull();
        assertThat(first.localPath()).isNull();
        assertThat(first.status()).isEqualTo(MailAttachmentStatus.NOT_DOWNLOADED);
        assertThat(first.downloadedAt()).isNull();
        assertThat(loaded.get(1).id()).isGreaterThan(first.id());
        assertThat(loaded.get(1).partId()).isEqualTo("1.3");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT recipients, has_attachments FROM mail_message WHERE id = ?", saved.id());
        assertThat(row.get("recipients")).isEqualTo("to@example.com, cc@example.com");
        assertThat(row.get("has_attachments")).isEqualTo(true);
    }

    @Test
    void rejectsDuplicateGmailMessagePerAccountButAllowsSameIdInOtherAccount() {
        MailAccount first = saveAccount("mail-msg-it-account-dup-1");
        MailAccount second = saveAccount("mail-msg-it-account-dup-2");
        mailMessageRepository.saveMessageWithAttachments(message(first.id(), "same-gmail", D1),
                List.of());

        assertThatThrownBy(() -> mailMessageRepository.saveMessageWithAttachments(
                message(first.id(), "same-gmail", D2), List.of()))
                .isInstanceOf(DataIntegrityViolationException.class);

        MailMessageRecord otherAccount =
                mailMessageRepository.saveMessageWithAttachments(
                        message(second.id(), "same-gmail", D2), List.of());
        assertThat(otherAccount.id()).isNotNull();
        assertThat(mailMessageRepository.existsByAccountIdAndGmailMessageId(first.id(), "same-gmail"))
                .isTrue();
        assertThat(mailMessageRepository.existsByAccountIdAndGmailMessageId(second.id(), "same-gmail"))
                .isTrue();
    }

    @Test
    void enforcesConstraintsCascadesAttachmentsAndRestrictsAccountDeletion() {
        MailAccount account = saveAccount("mail-msg-it-account-constraints");
        MailMessageRecord saved = mailMessageRepository.saveMessageWithAttachments(
                message(account.id(), "constraints-1", D1),
                List.of(new MailAttachmentRecord(
                        null, null, "1.2", "att-1", "doc.pdf", "application/pdf", 42L,
                        null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null)));

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO mail_attachment (message_id, part_id, size_bytes, status) "
                        + "VALUES (?, ?, ?, ?)",
                saved.id(), "x", -1L, "NOT_DOWNLOADED"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO mail_attachment (message_id, part_id, size_bytes, status) "
                        + "VALUES (?, ?, ?, ?)",
                saved.id(), "y", 0L, "UNKNOWN"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO mail_message (account_id, gmail_message_id, received_at, read_at) "
                        + "VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                999999L, "orphan"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> mailMessageRepository.saveMessageWithAttachments(
                message(account.id(), "duplicate-part", D2),
                List.of(
                        new MailAttachmentRecord(
                                null, null, "p1", null, "a.pdf", "application/pdf", 1L,
                                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null),
                        new MailAttachmentRecord(
                                null, null, "p1", null, "b.pdf", "application/pdf", 1L,
                                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null))))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(mailMessageRepository.existsByAccountIdAndGmailMessageId(account.id(),
                "duplicate-part")).isFalse();

        assertThatThrownBy(() -> mailAccountRepository.deleteById(account.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(mailAccountRepository.findById(account.id())).isPresent();

        jdbcTemplate.update("DELETE FROM mail_message WHERE id = ?", saved.id());
        assertThat(mailMessageRepository.findById(saved.id())).isEmpty();
        assertThat(mailMessageRepository.findAttachmentsByMessageId(saved.id())).isEmpty();
        mailAccountRepository.deleteById(account.id());
        assertThat(mailAccountRepository.findById(account.id())).isEmpty();
    }

    @Test
    void findPageFiltersWildcardsEscapedAppliesInclusiveDateRangeAndOrderPagination() {
        MailAccount account = saveAccount("mail-msg-it-account-page");
        MailAccount other = saveAccount("mail-msg-it-account-page-other");
        mailMessageRepository.saveMessageWithAttachments(
                message(account.id(), "a1", D1, "Alice <alice@example.com>",
                        "Invoice 100% done"), List.of());
        mailMessageRepository.saveMessageWithAttachments(
                message(account.id(), "a2", D2, "bob_ops@example.com", "Weekly report"),
                List.of());
        mailMessageRepository.saveMessageWithAttachments(
                message(account.id(), "a3", D3, "Alice <alice@example.com>",
                        "Invoice 1000 done"), List.of());
        mailMessageRepository.saveMessageWithAttachments(
                message(account.id(), "a4", D3, "bobXops@example.com", "Other"), List.of());
        mailMessageRepository.saveMessageWithAttachments(
                message(other.id(), "b1", D3, "Alice <alice@example.com>",
                        "Invoice 100% done"), List.of());

        MailMessagePage all = mailMessageRepository.findPage(
                account.id(), MailMessageFilter.empty(), 0, 20);
        assertThat(all.totalElements()).isEqualTo(4);
        assertThat(all.totalPages()).isEqualTo(1);
        assertThat(all.content()).extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("a4", "a3", "a2", "a1");

        MailMessagePage firstPage = mailMessageRepository.findPage(
                account.id(), MailMessageFilter.empty(), 0, 2);
        assertThat(firstPage.page()).isZero();
        assertThat(firstPage.size()).isEqualTo(2);
        assertThat(firstPage.totalElements()).isEqualTo(4);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(firstPage.content()).extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("a4", "a3");
        MailMessagePage secondPage = mailMessageRepository.findPage(
                account.id(), MailMessageFilter.empty(), 1, 2);
        assertThat(secondPage.content()).extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("a2", "a1");
        MailMessagePage beyond = mailMessageRepository.findPage(
                account.id(), MailMessageFilter.empty(), 5, 2);
        assertThat(beyond.content()).isEmpty();
        assertThat(beyond.totalElements()).isEqualTo(4);

        MailMessagePage alice = mailMessageRepository.findPage(
                account.id(), new MailMessageFilter("ALICE", null, null, null), 0, 20);
        assertThat(alice.content()).extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("a3", "a1");

        MailMessagePage literalPercent = mailMessageRepository.findPage(
                account.id(), new MailMessageFilter(null, "100%", null, null), 0, 20);
        assertThat(literalPercent.content()).extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("a1");

        MailMessagePage literalUnderscore = mailMessageRepository.findPage(
                account.id(), new MailMessageFilter("bob_", null, null, null), 0, 20);
        assertThat(literalUnderscore.content()).extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("a2");

        MailMessagePage literalBackslash = mailMessageRepository.findPage(
                account.id(), new MailMessageFilter("\\", null, null, null), 0, 20);
        assertThat(literalBackslash.content()).isEmpty();

        MailMessagePage range = mailMessageRepository.findPage(
                account.id(), new MailMessageFilter(null, null, D2, D3), 0, 20);
        assertThat(range.content()).extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("a4", "a3", "a2");

        MailMessagePage combined = mailMessageRepository.findPage(
                account.id(), new MailMessageFilter("alice", "invoice", D2, D3), 0, 20);
        assertThat(combined.content()).extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("a3");
        assertThat(combined.totalElements()).isEqualTo(1);
    }

    @Test
    void usageAdapterReportsDataOnlyForAccountWithMessages() {
        MailAccount withMessages = saveAccount("mail-msg-it-account-usage-1");
        MailAccount empty = saveAccount("mail-msg-it-account-usage-2");

        assertThat(mailAccountUsagePort.hasData(withMessages.id())).isFalse();
        assertThat(mailAccountUsagePort.hasData(empty.id())).isFalse();

        mailMessageRepository.saveMessageWithAttachments(
                message(withMessages.id(), "usage-1", D1), List.of());

        assertThat(mailAccountUsagePort.hasData(withMessages.id())).isTrue();
        assertThat(mailAccountUsagePort.hasData(empty.id())).isFalse();
    }

    @Test
    void findMatchCandidatesPrefiltersByAccountDateAndAttachmentOrderingAndPagination() {
        MailAccount account = saveAccount("mail-msg-it-account-match");
        MailAccount other = saveAccount("mail-msg-it-account-match-other");
        MailMessageRecord old = mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "m1", D1, false), List.of());
        MailMessageRecord midAttach = mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "m2", D2, true), List.of());
        MailMessageRecord midNoAttach = mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "m3", D2, false), List.of());
        MailMessageRecord newestAttach = mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "m4", D3, true), List.of());
        mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(other.id(), "o1", D3, true), List.of());

        List<MailMessageRecord> all = mailMessageRepository.findMatchCandidates(
                account.id(), null, null, 0, 10);
        assertThat(all).extracting(MailMessageRecord::id)
                .containsExactly(newestAttach.id(), midNoAttach.id(), midAttach.id(), old.id());
        assertThat(mailMessageRepository.findMatchCandidates(account.id(), null, null, 0, 2))
                .extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("m4", "m3");
        assertThat(mailMessageRepository.findMatchCandidates(account.id(), null, null, 1, 2))
                .extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("m2", "m1");
        assertThat(mailMessageRepository.findMatchCandidates(account.id(), null, null, 2, 2))
                .isEmpty();

        assertThat(mailMessageRepository.findMatchCandidates(account.id(), D2, null, 0, 10))
                .extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("m4", "m3", "m2");
        assertThat(mailMessageRepository.findMatchCandidates(account.id(), null, true, 0, 10))
                .extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("m4", "m2");
        assertThat(mailMessageRepository.findMatchCandidates(account.id(), null, false, 0, 10))
                .extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("m3", "m1");
        assertThat(mailMessageRepository.findMatchCandidates(account.id(), D3, true, 0, 10))
                .extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("m4");
    }

    @Test
    void findAttachmentsByMessageIdsReturnsBatchOrderedByIdAndHandlesEmptyInput() {
        MailAccount account = saveAccount("mail-msg-it-account-batch");
        MailMessageRecord first = mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "batch-1", D1, true),
                List.of(attachment("p1", "a.pdf"), attachment("p2", "b.pdf")));
        MailMessageRecord second = mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "batch-2", D2, true),
                List.of(attachment("p3", "c.pdf")));

        List<MailAttachmentRecord> batch = mailMessageRepository.findAttachmentsByMessageIds(
                List.of(first.id(), second.id()));
        assertThat(batch).extracting(MailAttachmentRecord::partId)
                .containsExactly("p1", "p2", "p3");
        assertThat(batch).extracting(MailAttachmentRecord::messageId)
                .containsExactly(first.id(), first.id(), second.id());
        assertThat(mailMessageRepository.findAttachmentsByMessageIds(List.of())).isEmpty();
        assertThat(mailMessageRepository.findAttachmentsByMessageIds(null)).isEmpty();
        assertThat(mailMessageRepository.findAttachmentsByMessageIds(List.of(second.id())))
                .extracting(MailAttachmentRecord::partId)
                .containsExactly("p3");
    }

    @Test
    void findReconciliationCandidatesReturnsOnlyMessagesWithoutAttachmentsOrderedById() {
        MailAccount account = saveAccount("mail-msg-it-account-reconcile-candidates");
        MailAccount other = saveAccount("mail-msg-it-account-reconcile-candidates-other");
        MailMessageRecord first = mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "c1", D1, false), List.of());
        mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "c2", D2, true), List.of());
        mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "c3", D2, false),
                List.of(attachment("1", "existing.pdf")));
        MailMessageRecord fourth = mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "c4", D3, false), List.of());
        mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(other.id(), "o1", D3, false), List.of());

        assertThat(mailMessageRepository.findReconciliationCandidates(account.id(), null, 100))
                .extracting(MailMessageRecord::id)
                .containsExactly(first.id(), fourth.id());
        assertThat(mailMessageRepository.findReconciliationCandidates(account.id(), null, 1))
                .extracting(MailMessageRecord::id)
                .containsExactly(first.id());
        assertThat(mailMessageRepository.findReconciliationCandidates(
                account.id(), first.id(), 100))
                .extracting(MailMessageRecord::id)
                .containsExactly(fourth.id());
        assertThat(mailMessageRepository.findReconciliationCandidates(
                account.id(), fourth.id(), 100)).isEmpty();
        assertThat(mailMessageRepository.findReconciliationCandidates(account.id(), null, 0))
                .isEmpty();
    }

    @Test
    void reconcileMessageAttachmentsUpdatesFlagInsertsMissingPreservesExistingAndIsIdempotent() {
        MailAccount account = saveAccount("mail-msg-it-account-reconcile");
        Instant downloadedAt = D1.plusSeconds(120);
        MailAttachmentRecord existing = new MailAttachmentRecord(
                null, null, "1", "att-1", "existing.pdf", "application/pdf", 10L,
                "a".repeat(64), "/tmp/existing.pdf", MailAttachmentStatus.DOWNLOADED,
                downloadedAt, null);
        MailMessageRecord message = mailMessageRepository.saveMessageWithAttachments(
                messageWithAttachments(account.id(), "r1", D1, false), List.of(existing));

        MailAttachmentRecord conflictingExisting = new MailAttachmentRecord(
                null, null, "1", "att-other", "overwrite.pdf", "text/plain", 99L,
                null, null, MailAttachmentStatus.ERROR, null, "SIZE_LIMIT_EXCEEDED");
        MailAttachmentRecord missing = new MailAttachmentRecord(
                null, null, "2", "att-2", "missing.pdf", "application/pdf", 20L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);
        MailAttachmentRecord duplicateMissing = new MailAttachmentRecord(
                null, null, "2", "att-dup", "duplicate.pdf", "application/pdf", 21L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);

        boolean reconciled = mailMessageRepository.reconcileMessageAttachments(
                message.id(), true,
                List.of(conflictingExisting, missing, duplicateMissing));

        assertThat(reconciled).isTrue();
        assertThat(mailMessageRepository.findById(message.id()))
                .get()
                .extracting(MailMessageRecord::hasAttachments)
                .isEqualTo(true);
        List<MailAttachmentRecord> loaded =
                mailMessageRepository.findAttachmentsByMessageId(message.id());
        assertThat(loaded).hasSize(2);
        MailAttachmentRecord preserved = loaded.get(0);
        assertThat(preserved.partId()).isEqualTo("1");
        assertThat(preserved.gmailAttachmentId()).isEqualTo("att-1");
        assertThat(preserved.filename()).isEqualTo("existing.pdf");
        assertThat(preserved.sizeBytes()).isEqualTo(10L);
        assertThat(preserved.sha256()).isEqualTo("a".repeat(64));
        assertThat(preserved.localPath()).isEqualTo("/tmp/existing.pdf");
        assertThat(preserved.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(preserved.downloadedAt()).isEqualTo(downloadedAt);
        assertThat(preserved.errorReason()).isNull();
        MailAttachmentRecord inserted = loaded.get(1);
        assertThat(inserted.partId()).isEqualTo("2");
        assertThat(inserted.gmailAttachmentId()).isEqualTo("att-2");
        assertThat(inserted.filename()).isEqualTo("missing.pdf");
        assertThat(inserted.sizeBytes()).isEqualTo(20L);
        assertThat(inserted.status()).isEqualTo(MailAttachmentStatus.NOT_DOWNLOADED);
        assertThat(inserted.sha256()).isNull();
        assertThat(inserted.localPath()).isNull();
        assertThat(inserted.downloadedAt()).isNull();
        assertThat(inserted.errorReason()).isNull();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT has_attachments FROM mail_message WHERE id = ?",
                Boolean.class, message.id())).isTrue();

        assertThat(mailMessageRepository.reconcileMessageAttachments(
                message.id(), true, List.of(conflictingExisting, missing))).isTrue();
        assertThat(mailMessageRepository.findAttachmentsByMessageId(message.id())).hasSize(2);
        assertThat(mailMessageRepository.reconcileMessageAttachments(
                Long.MAX_VALUE, true, List.of(missing))).isFalse();
        assertThat(mailMessageRepository.reconcileMessageAttachments(
                message.id(), false, null)).isTrue();
        assertThat(mailMessageRepository.findById(message.id()))
                .get()
                .extracting(MailMessageRecord::hasAttachments)
                .isEqualTo(false);
    }

    private MailAccount saveAccount(String name) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, team.id(),
                MailAccountStatus.PENDING_AUTH, null, null, null, null, NOW, 0));
    }

    private static MailMessageRecord message(Long accountId, String gmailMessageId, Instant date) {
        return message(accountId, gmailMessageId, date, "sender@example.com", "Subject");
    }

    private static MailMessageRecord messageWithAttachments(
            Long accountId, String gmailMessageId, Instant date, boolean hasAttachments) {
        return new MailMessageRecord(
                null, accountId, gmailMessageId, "thread-" + gmailMessageId,
                "sender@example.com", List.of("to@example.com"), "Subject", date, NOW,
                hasAttachments, "snippet");
    }

    private static MailAttachmentRecord attachment(String partId, String filename) {
        return new MailAttachmentRecord(
                null, null, partId, null, filename, "application/pdf", 10L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);
    }

    private static MailMessageRecord message(
            Long accountId, String gmailMessageId, Instant date, String sender, String subject) {
        return new MailMessageRecord(
                null, accountId, gmailMessageId, "thread-" + gmailMessageId, sender,
                List.of("to@example.com"), subject, date, NOW, false, "snippet");
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-msg-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mail-msg-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'mail-msg-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
