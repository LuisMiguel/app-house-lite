package com.apphouse.mailbox.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.support.PostgresTestSupport;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=mail-att-persist-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class MailAttachmentPersistenceIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant D1 = Instant.parse("2026-12-20T10:00:00Z");
    private static final Instant D2 = Instant.parse("2026-12-22T10:00:00Z");
    private static final Instant D3 = Instant.parse("2026-12-24T10:00:00Z");

    @Autowired
    private MailAttachmentSpringDataRepository attachmentSpringDataRepository;

    @Autowired
    private MailMessageRepository mailMessageRepository;

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private DataSource dataSource;

    private MailAttachmentRepository attachmentRepository;
    private JdbcTemplate jdbcTemplate;
    private Group team;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        attachmentRepository = new MailAttachmentPersistenceAdapter(
                attachmentSpringDataRepository, new MailAttachmentMapper());
        cleanTestData();
        Group root = groupRepository.findRoot().orElseThrow();
        team = saveGroup("mail-att-it-team", root.id());
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void persistsDownloadedErrorAndPurgedTransitionsWithErrorReason() {
        MailAccount account = saveAccount("mail-att-it-account-1");
        MailMessageRecord message = mailMessageRepository.saveMessageWithAttachments(
                message(account.id(), "g-1"),
                List.of(new MailAttachmentRecord(
                        null, null, "1.2", "att-1", "doc.pdf", "application/pdf", 10L,
                        null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null),
                new MailAttachmentRecord(
                        null, null, "1.3", "att-2", "other.txt", "text/plain", 5L,
                        null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null)));

        List<MailAttachmentRecord> loaded =
                mailMessageRepository.findAttachmentsByMessageId(message.id());
        MailAttachmentRecord initial = loaded.get(0);
        assertThat(initial.errorReason()).isNull();
        assertThat(attachmentRepository.findAttachmentById(initial.id()))
                .map(MailAttachmentRecord::status)
                .contains(MailAttachmentStatus.NOT_DOWNLOADED);
        assertThat(attachmentRepository.findAttachmentById(Long.MAX_VALUE)).isEmpty();

        MailAttachmentRecord downloaded = attachmentRepository.saveAttachment(
                initial.withDownloaded("1/2/" + initial.id() + "/doc.pdf",
                        "a".repeat(64), 123L, D1));
        assertThat(downloaded.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(downloaded.localPath()).isEqualTo("1/2/" + initial.id() + "/doc.pdf");
        assertThat(downloaded.sha256()).isEqualTo("a".repeat(64));
        assertThat(downloaded.sizeBytes()).isEqualTo(123L);
        assertThat(downloaded.downloadedAt()).isEqualTo(D1);
        assertThat(downloaded.errorReason()).isNull();

        MailAttachmentRecord reloaded = attachmentRepository
                .findAttachmentById(initial.id()).orElseThrow();
        assertThat(reloaded).isEqualTo(downloaded);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM mail_attachment WHERE id = ?",
                String.class, initial.id())).isEqualTo("DOWNLOADED");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT error_reason FROM mail_attachment WHERE id = ?",
                String.class, initial.id())).isNull();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT size_bytes FROM mail_attachment WHERE id = ?",
                Long.class, initial.id())).isEqualTo(123L);

        MailAttachmentRecord failed = attachmentRepository.saveAttachment(
                downloaded.withError("SIZE_LIMIT_EXCEEDED"));
        assertThat(failed.status()).isEqualTo(MailAttachmentStatus.ERROR);
        assertThat(failed.localPath()).isNull();
        assertThat(failed.errorReason()).isEqualTo("SIZE_LIMIT_EXCEEDED");
        MailAttachmentRecord reloadedError = attachmentRepository
                .findAttachmentById(initial.id()).orElseThrow();
        assertThat(reloadedError.status()).isEqualTo(MailAttachmentStatus.ERROR);
        assertThat(reloadedError.errorReason()).isEqualTo("SIZE_LIMIT_EXCEEDED");
        assertThat(reloadedError.localPath()).isNull();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT error_reason FROM mail_attachment WHERE id = ?",
                String.class, initial.id())).isEqualTo("SIZE_LIMIT_EXCEEDED");

        MailAttachmentRecord purged = attachmentRepository.saveAttachment(
                downloaded.withPurged());
        assertThat(purged.status()).isEqualTo(MailAttachmentStatus.PURGED);
        assertThat(purged.localPath()).isNull();
        assertThat(purged.errorReason()).isNull();
        assertThat(purged.filename()).isEqualTo("doc.pdf");
        assertThat(purged.sha256()).isEqualTo("a".repeat(64));
        assertThat(purged.downloadedAt()).isEqualTo(D1);
        MailAttachmentRecord reloadedPurged = attachmentRepository
                .findAttachmentById(initial.id()).orElseThrow();
        assertThat(reloadedPurged.status()).isEqualTo(MailAttachmentStatus.PURGED);
        assertThat(reloadedPurged.localPath()).isNull();
        assertThat(reloadedPurged.errorReason()).isNull();
        assertThat(loaded.get(1).id()).isNotEqualTo(initial.id());
    }

    @Test
    void findPurgeableReturnsDownloadedBeforeCutoffOrderedByIdAndLimited() {
        MailAccount account = saveAccount("mail-att-it-account-purge");
        MailMessageRecord message = mailMessageRepository.saveMessageWithAttachments(
                message(account.id(), "g-purge"),
                List.of(
                        attachment("p1"),
                        attachment("p2"),
                        attachment("p3"),
                        attachment("p4"),
                        attachment("p5")));
        List<MailAttachmentRecord> loaded =
                mailMessageRepository.findAttachmentsByMessageId(message.id());
        MailAttachmentRecord oldOne = attachmentRepository.saveAttachment(
                loaded.get(0).withDownloaded("a", "a".repeat(64), 1L, D1));
        MailAttachmentRecord oldTwo = attachmentRepository.saveAttachment(
                loaded.get(1).withDownloaded("b", "b".repeat(64), 1L, D2));
        attachmentRepository.saveAttachment(
                loaded.get(2).withDownloaded("c", "c".repeat(64), 1L, D3));
        attachmentRepository.saveAttachment(loaded.get(3).withError("DOWNLOAD_TIMEOUT"));
        attachmentRepository.saveAttachment(
                loaded.get(4).withDownloaded("e", "e".repeat(64), 1L, D1).withPurged());

        assertThat(attachmentRepository.findPurgeable(D2, 10))
                .extracting(MailAttachmentRecord::id)
                .containsExactly(oldOne.id(), oldTwo.id());
        assertThat(attachmentRepository.findPurgeable(D2, 1))
                .extracting(MailAttachmentRecord::id)
                .containsExactly(oldOne.id());
        assertThat(attachmentRepository.findPurgeable(D1, 10))
                .extracting(MailAttachmentRecord::id)
                .containsExactly(oldOne.id());
        assertThat(attachmentRepository.findPurgeable(D1.minusSeconds(1), 10)).isEmpty();
    }

    private static MailAttachmentRecord attachment(String partId) {
        return new MailAttachmentRecord(
                null, null, partId, null, "file-" + partId + ".pdf", "application/pdf", 1L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);
    }

    private MailAccount saveAccount(String name) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, team.id(),
                MailAccountStatus.PENDING_AUTH, null, null, null, null, NOW, 0));
    }

    private static MailMessageRecord message(Long accountId, String gmailMessageId) {
        return new MailMessageRecord(
                null, accountId, gmailMessageId, "thread-" + gmailMessageId,
                "sender@example.com", List.of("to@example.com"), "Subject", D1, NOW,
                true, "snippet");
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-att-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mail-att-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'mail-att-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
