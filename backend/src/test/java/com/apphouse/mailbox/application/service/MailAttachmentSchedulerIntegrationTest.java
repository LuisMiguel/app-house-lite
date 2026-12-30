package com.apphouse.mailbox.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.application.service.MailAttachmentRetentionService;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.mailbox.infrastructure.scheduler.MailAttachmentRetentionScheduler;
import com.apphouse.mailfilters.application.service.MailAttachmentAutoDownloadService;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import com.apphouse.mailfilters.infrastructure.scheduler.MailAttachmentDownloadScheduler;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Pruebas de integración de los schedulers de descarga programada y retención de adjuntos con
 * PostgreSQL real, almacenamiento temporal, filtros creados por API y un doble de Gmail.
 */
@SpringBootTest(properties = {
        "app.initial-admin-email=mail-att-sched-it-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mailbox.google.redirect-uri=http://localhost:8080/api/v1/mailbox/oauth/callback",
        "app.mailbox.token-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.mailbox.oauth.state-ttl=10m",
        "app.mail-filters.min-periodicity-minutes=5",
        "app.mailbox.attachments.download-cron=-",
        "app.mailbox.attachments.retention-cron=-",
        "app.mail-filters.execution.poll-cron=-"
})
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(MailAttachmentSchedulerIntegrationTest.TestProcessorConfiguration.class)
class MailAttachmentSchedulerIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final String GMAIL_READONLY =
            "https://www.googleapis.com/auth/gmail.readonly";
    private static final String REFRESH_TOKEN = "mail-att-sched-it-refresh";
    private static final String ACCESS_TOKEN = "mail-att-sched-it-access";
    private static final Path BASE_DIR = createBaseDir();

    @DynamicPropertySource
    static void attachmentProperties(DynamicPropertyRegistry registry) {
        registry.add("app.mailbox.attachments.base-dir", BASE_DIR::toString);
        registry.add("app.mailbox.attachments.max-size-bytes", () -> "1024");
        registry.add("app.mailbox.attachments.download-timeout", () -> "2s");
        registry.add("app.mailbox.attachments.retention-days", () -> "30");
    }

    @MockitoBean
    private GoogleOAuthPort googleOAuthPort;

    @MockitoBean
    private MailboxGateway mailboxGateway;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MailAttachmentDownloadScheduler downloadScheduler;

    @Autowired
    private MailAttachmentRetentionScheduler retentionScheduler;

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private MailMessageRepository mailMessageRepository;

    @Autowired
    private MailAttachmentRepository mailAttachmentRepository;

    @Autowired
    private MailAttachmentStoragePort mailAttachmentStoragePort;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserModuleRoleRepository userModuleRoleRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private ModuleRepository moduleRepository;

    @Autowired
    private TokenCipher tokenCipher;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group scope;
    private User filterAdmin;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        clearBaseDir();
        reset(googleOAuthPort, mailboxGateway);
        given(googleOAuthPort.refreshAccessToken(REFRESH_TOKEN))
                .willReturn(new OAuthTokens(ACCESS_TOKEN, null, GMAIL_READONLY));

        Group root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("mail-att-sched-it-scope", root.id());
        filterAdmin = saveUserWithRole(
                "mail-att-sched-it-admin@example.com", UserStatus.APPROVED, scope.id(),
                "mail-filters", ModuleRole.ADMIN);
        saveUserWithRole(
                filterAdmin.email(), UserStatus.APPROVED, scope.id(),
                "mailbox", ModuleRole.ADMIN);
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
        clearBaseDir();
    }

    @Test
    void scheduledDownloadWaitsForActivationProcessesOnlyMatchesDeduplicatesAndLogsWithoutContent()
            throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-sched-it-active");
        SavedMessage matching = saveMessage(
                account, "g-match", "Factura luz TOPSECRET-SUBJECT-022",
                "TOPSECRET-SENDER",
                new AttachmentSpec("1.2", "TOPSECRET-FILENAME-022.pdf", "application/pdf"),
                new AttachmentSpec("1.3", "TOPSECRET-FILENAME-022.txt", "text/plain"));
        SavedMessage other = saveMessage(
                account, "g-other", "Newsletter mensual", "news@example.com",
                new AttachmentSpec("2.1", "other.pdf", "application/pdf"));
        long firstFilter = createFilter(account.id(), "Facturas 1", "Factura");

        downloadScheduler.downloadPendingMatches();
        verifyNoInteractions(googleOAuthPort, mailboxGateway);
        assertThat(attachmentStatus(matching, "1.2"))
                .isEqualTo(MailAttachmentStatus.NOT_DOWNLOADED);
        assertThat(attachmentStatus(other, "2.1"))
                .isEqualTo(MailAttachmentStatus.NOT_DOWNLOADED);

        activateFilter(firstFilter);
        long secondFilter = createFilter(account.id(), "Facturas 2", "Factura");
        activateFilter(secondFilter);

        byte[] contentOne = bytes("CONTENT-ONE-022");
        byte[] contentTwo = bytes("CONTENT-TWO-022");
        byte[] otherContent = bytes("OTHER-CONTENT");
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-match", "1.2"))
                .willReturn(new MailAttachment(
                        "TOPSECRET-FILENAME-022.pdf", "application/pdf", contentOne));
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-match", "1.3"))
                .willReturn(new MailAttachment(
                        "TOPSECRET-FILENAME-022.txt", "text/plain", contentTwo));
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-other", "2.1"))
                .willReturn(new MailAttachment("other.pdf", "application/pdf", otherContent));

        Logger logger =
                (Logger) LoggerFactory.getLogger(MailAttachmentAutoDownloadService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            downloadScheduler.downloadPendingMatches();
        } finally {
            logger.detachAppender(appender);
        }

        MailAttachmentRecord one = reload(matching, "1.2");
        MailAttachmentRecord two = reload(matching, "1.3");
        MailAttachmentRecord untouched = reload(other, "2.1");
        assertThat(one.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(two.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(one.sha256()).isEqualTo(sha256Hex(contentOne));
        assertThat(one.sizeBytes()).isEqualTo(contentOne.length);
        assertThat(two.sha256()).isEqualTo(sha256Hex(contentTwo));
        assertThat(Files.readAllBytes(BASE_DIR.resolve(one.localPath())))
                .isEqualTo(contentOne);
        assertThat(Files.readAllBytes(BASE_DIR.resolve(two.localPath())))
                .isEqualTo(contentTwo);
        assertThat(untouched.status()).isEqualTo(MailAttachmentStatus.NOT_DOWNLOADED);
        assertThat(untouched.localPath()).isNull();
        assertThat(filesUnderBaseDir()).hasSize(2);

        verify(mailboxGateway, times(1))
                .downloadAttachment(ACCESS_TOKEN, "g-match", "1.2");
        verify(mailboxGateway, times(1))
                .downloadAttachment(ACCESS_TOKEN, "g-match", "1.3");
        verify(mailboxGateway, never())
                .downloadAttachment(anyString(), eq("g-other"), anyString());
        assertThat(auditCount()).isZero();

        assertThat(appender.list).isNotEmpty();
        assertThat(appender.list).anySatisfy(event ->
                assertThat(event.getFormattedMessage())
                        .contains("accountId=" + account.id())
                        .contains("downloaded=2"));
        for (ILoggingEvent event : appender.list) {
            assertThat(event.getFormattedMessage())
                    .doesNotContain("TOPSECRET-SUBJECT-022")
                    .doesNotContain("TOPSECRET-SENDER")
                    .doesNotContain("TOPSECRET-FILENAME-022")
                    .doesNotContain("CONTENT-ONE-022")
                    .doesNotContain("other.pdf");
        }

        downloadScheduler.downloadPendingMatches();
        verify(mailboxGateway, times(1))
                .downloadAttachment(ACCESS_TOKEN, "g-match", "1.2");
        verify(mailboxGateway, times(1))
                .downloadAttachment(ACCESS_TOKEN, "g-match", "1.3");
    }

    @Test
    void scheduledDownloadIsolatesFailuresAndRetriesErrorAttachments() throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-sched-it-retry");
        SavedMessage message = saveMessage(
                account, "g-retry", "Factura reintento", "sender@example.com",
                new AttachmentSpec("1.2", "retry.pdf", "application/pdf"),
                new AttachmentSpec("1.3", "other.txt", "text/plain"));
        activateFilter(createFilter(account.id(), "Facturas retry", "Factura"));

        AtomicInteger firstCalls = new AtomicInteger();
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-retry", "1.2"))
                .willAnswer(invocation -> {
                    if (firstCalls.getAndIncrement() == 0) {
                        throw new RuntimeException("gmail transient TOPSECRET-ERR");
                    }
                    return new MailAttachment(
                            "retry.pdf", "application/pdf", bytes("RETRY-DATA"));
                });
        byte[] otherBytes = bytes("OTHER-DATA");
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-retry", "1.3"))
                .willReturn(new MailAttachment("other.txt", "text/plain", otherBytes));

        Logger autoDownloadLogger =
                (Logger) LoggerFactory.getLogger(MailAttachmentAutoDownloadService.class);
        Logger downloadLogger =
                (Logger) LoggerFactory.getLogger(MailAttachmentDownloadService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        ListAppender<ILoggingEvent> downloadAppender = new ListAppender<>();
        appender.start();
        downloadAppender.start();
        autoDownloadLogger.addAppender(appender);
        downloadLogger.addAppender(downloadAppender);
        try {
            downloadScheduler.downloadPendingMatches();
        } finally {
            autoDownloadLogger.detachAppender(appender);
            downloadLogger.detachAppender(downloadAppender);
        }

        MailAttachmentRecord failed = reload(message, "1.2");
        MailAttachmentRecord downloaded = reload(message, "1.3");
        assertThat(failed.status()).isEqualTo(MailAttachmentStatus.ERROR);
        assertThat(failed.errorReason()).isEqualTo("GMAIL_DOWNLOAD_FAILED");
        assertThat(failed.localPath()).isNull();
        assertThat(downloaded.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(Files.readAllBytes(BASE_DIR.resolve(downloaded.localPath())))
                .isEqualTo(otherBytes);
        assertThat(filesUnderBaseDir()).hasSize(1);
        assertThat(downloadAppender.list).anySatisfy(event ->
                assertThat(event.getFormattedMessage())
                        .contains("attachmentId=" + message.attachment("1.2").id())
                        .contains("GMAIL_DOWNLOAD_FAILED"));
        for (ILoggingEvent event : appender.list) {
            assertThat(event.getFormattedMessage()).doesNotContain("TOPSECRET-ERR");
        }
        for (ILoggingEvent event : downloadAppender.list) {
            assertThat(event.getFormattedMessage()).doesNotContain("TOPSECRET-ERR");
        }

        downloadScheduler.downloadPendingMatches();
        MailAttachmentRecord retried = reload(message, "1.2");
        assertThat(retried.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(retried.errorReason()).isNull();
        assertThat(retried.sizeBytes()).isEqualTo(bytes("RETRY-DATA").length);
        assertThat(Files.readAllBytes(BASE_DIR.resolve(retried.localPath())))
                .isEqualTo(bytes("RETRY-DATA"));
        assertThat(firstCalls).hasValue(2);
        verify(mailboxGateway, times(1))
                .downloadAttachment(ACCESS_TOKEN, "g-retry", "1.3");
        assertThat(filesUnderBaseDir()).hasSize(2);
    }

    @Test
    void scheduledDownloadSkipsAccountWhenAccountLockIsHeld() throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-sched-it-lock");
        SavedMessage message = saveMessage(
                account, "g-lock", "Factura bloqueada", "sender@example.com",
                new AttachmentSpec("1.2", "lock.pdf", "application/pdf"));
        activateFilter(createFilter(account.id(), "Facturas lock", "Factura"));
        jdbcTemplate.update(
                "INSERT INTO shedlock (name, lock_until, locked_at, locked_by) "
                        + "VALUES (?, CURRENT_TIMESTAMP + interval '5 minutes', "
                        + "CURRENT_TIMESTAMP, ?)",
                "mail-attachment-account-" + account.id(), "mail-att-sched-it-test");

        Logger logger =
                (Logger) LoggerFactory.getLogger(MailAttachmentAutoDownloadService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            downloadScheduler.downloadPendingMatches();
        } finally {
            logger.detachAppender(appender);
        }

        verifyNoInteractions(googleOAuthPort, mailboxGateway);
        assertThat(attachmentStatus(message, "1.2"))
                .isEqualTo(MailAttachmentStatus.NOT_DOWNLOADED);
        assertThat(appender.list).anySatisfy(event ->
                assertThat(event.getFormattedMessage())
                        .contains("accountId=" + account.id())
                        .contains("lock-held"));

        jdbcTemplate.update(
                "UPDATE shedlock SET lock_until = CURRENT_TIMESTAMP - interval '1 second' "
                        + "WHERE name = ?",
                "mail-attachment-account-" + account.id());
        byte[] bytes = bytes("LOCK-RELEASED");
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-lock", "1.2"))
                .willReturn(new MailAttachment("lock.pdf", "application/pdf", bytes));

        downloadScheduler.downloadPendingMatches();

        MailAttachmentRecord downloaded = reload(message, "1.2");
        assertThat(downloaded.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(Files.readAllBytes(BASE_DIR.resolve(downloaded.localPath())))
                .isEqualTo(bytes);
    }

    @Test
    void scheduledDownloadIgnoresAccountsThatAreNotConnected() throws Exception {
        MailAccount account = saveNotConnectedAccount("mail-att-sched-it-pending");
        SavedMessage message = saveMessage(
                account, "g-pending", "Factura pendiente", "sender@example.com",
                new AttachmentSpec("1.2", "pending.pdf", "application/pdf"));
        activateFilter(createFilter(account.id(), "Facturas pending", "Factura"));

        downloadScheduler.downloadPendingMatches();

        verifyNoInteractions(googleOAuthPort, mailboxGateway);
        assertThat(attachmentStatus(message, "1.2"))
                .isEqualTo(MailAttachmentStatus.NOT_DOWNLOADED);
    }

    @Test
    void retentionPurgesExpiredFilesKeepingMetadataAndNextDownloadRefreshesPurged()
            throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-sched-it-retention");
        SavedMessage message = saveMessage(
                account, "g-retention", "Factura retention TOPSECRET-SUBJECT-022",
                "sender@example.com",
                new AttachmentSpec("1.2", "TOPSECRET-FILENAME-022.pdf", "application/pdf"),
                new AttachmentSpec("1.3", "fresh.txt", "text/plain"));
        activateFilter(createFilter(account.id(), "Facturas retention", "Factura"));

        byte[] expiredContent = bytes("EXPIRED-CONTENT-022");
        byte[] freshContent = bytes("FRESH-CONTENT-022");
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-retention", "1.2"))
                .willReturn(new MailAttachment(
                        "TOPSECRET-FILENAME-022.pdf", "application/pdf", expiredContent));
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-retention", "1.3"))
                .willReturn(new MailAttachment("fresh.txt", "text/plain", freshContent));
        downloadScheduler.downloadPendingMatches();

        MailAttachmentRecord expiredDownloaded = reload(message, "1.2");
        MailAttachmentRecord freshDownloaded = reload(message, "1.3");
        Path expiredFile = BASE_DIR.resolve(expiredDownloaded.localPath());
        Path freshFile = BASE_DIR.resolve(freshDownloaded.localPath());
        assertThat(Files.exists(expiredFile)).isTrue();
        assertThat(Files.exists(freshFile)).isTrue();

        jdbcTemplate.update(
                "UPDATE mail_attachment SET downloaded_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minusSeconds(31L * 24 * 60 * 60)),
                expiredDownloaded.id());
        MailAttachmentRecord beforePurge = reload(message, "1.2");

        Logger logger = (Logger) LoggerFactory.getLogger(MailAttachmentRetentionService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            retentionScheduler.purgeExpiredAttachments();
        } finally {
            logger.detachAppender(appender);
        }

        MailAttachmentRecord purged = reload(message, "1.2");
        assertThat(purged.status()).isEqualTo(MailAttachmentStatus.PURGED);
        assertThat(purged.localPath()).isNull();
        assertThat(purged.errorReason()).isNull();
        assertThat(purged.filename()).isEqualTo(beforePurge.filename());
        assertThat(purged.mimeType()).isEqualTo(beforePurge.mimeType());
        assertThat(purged.sizeBytes()).isEqualTo(beforePurge.sizeBytes());
        assertThat(purged.sha256()).isEqualTo(beforePurge.sha256());
        assertThat(purged.downloadedAt()).isEqualTo(beforePurge.downloadedAt());
        assertThat(Files.exists(expiredFile)).isFalse();
        assertThat(Files.exists(freshFile)).isTrue();
        MailAttachmentRecord fresh = reload(message, "1.3");
        assertThat(fresh.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(auditCount()).isZero();
        assertThat(appender.list).anySatisfy(event ->
                assertThat(event.getFormattedMessage())
                        .contains("attachmentId=" + beforePurge.id())
                        .contains("PURGED"));
        for (ILoggingEvent event : appender.list) {
            assertThat(event.getFormattedMessage())
                    .doesNotContain("TOPSECRET-SUBJECT-022")
                    .doesNotContain("TOPSECRET-FILENAME-022")
                    .doesNotContain("EXPIRED-CONTENT-022")
                    .doesNotContain(expiredDownloaded.localPath());
        }

        byte[] refreshedContent = bytes("REFRESHED-CONTENT-022");
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-retention", "1.2"))
                .willReturn(new MailAttachment(
                        "TOPSECRET-FILENAME-022.pdf", "application/pdf", refreshedContent));
        downloadScheduler.downloadPendingMatches();

        MailAttachmentRecord refreshed = reload(message, "1.2");
        assertThat(refreshed.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(refreshed.errorReason()).isNull();
        assertThat(refreshed.sha256()).isEqualTo(sha256Hex(refreshedContent));
        assertThat(refreshed.sizeBytes()).isEqualTo(refreshedContent.length);
        assertThat(Files.readAllBytes(BASE_DIR.resolve(refreshed.localPath())))
                .isEqualTo(refreshedContent);
        verify(mailboxGateway, times(2))
                .downloadAttachment(ACCESS_TOKEN, "g-retention", "1.2");
        verify(mailboxGateway, times(1))
                .downloadAttachment(ACCESS_TOKEN, "g-retention", "1.3");
    }

    @Test
    void retentionSchedulerHonorsDistributedLock() throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-sched-it-ret-lock");
        SavedMessage message = saveMessage(
                account, "g-ret-lock", "Factura retencion bloqueo", "sender@example.com",
                new AttachmentSpec("1.2", "ret-lock.pdf", "application/pdf"));
        MailAttachmentRecord attachment = message.attachment("1.2");
        byte[] content = bytes("RET-LOCK-CONTENT");
        String relative = mailAttachmentStoragePort.store(
                account.id(), message.message().id(), attachment.id(),
                attachment.filename(), content);
        mailAttachmentRepository.saveAttachment(attachment.withDownloaded(
                relative, sha256Hex(content), content.length,
                Instant.now().minusSeconds(31L * 24 * 60 * 60)));
        Path file = BASE_DIR.resolve(relative);

        jdbcTemplate.update(
                "INSERT INTO shedlock (name, lock_until, locked_at, locked_by) "
                        + "VALUES ('mail-attachment-retention', "
                        + "CURRENT_TIMESTAMP + interval '5 minutes', CURRENT_TIMESTAMP, ?)",
                "mail-att-sched-it-test");
        retentionScheduler.purgeExpiredAttachments();

        MailAttachmentRecord stillDownloaded = reload(message, "1.2");
        assertThat(stillDownloaded.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(Files.exists(file)).isTrue();

        jdbcTemplate.update(
                "UPDATE shedlock SET lock_until = CURRENT_TIMESTAMP - interval '1 second' "
                        + "WHERE name = 'mail-attachment-retention'");
        retentionScheduler.purgeExpiredAttachments();

        MailAttachmentRecord purged = reload(message, "1.2");
        assertThat(purged.status()).isEqualTo(MailAttachmentStatus.PURGED);
        assertThat(Files.exists(file)).isFalse();
    }

    private long createFilter(Long accountId, String name, String subjectContains)
            throws Exception {
        String body = "{"
                + "\"name\":\"" + name + "\","
                + "\"accountId\":" + accountId + ","
                + "\"criteria\":{\"subject\":{\"mode\":\"CONTAINS\",\"value\":\""
                + subjectContains + "\"}},"
                + "\"processorCode\":\"TEST_PROCESSOR\","
                + "\"periodicityMinutes\":5"
                + "}";
        MvcResult result = mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(filterAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(false))
                .andReturn();
        return ((Number) JsonPath.read(
                result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private void activateFilter(long filterId) throws Exception {
        mockMvc.perform(post("/api/v1/mail-filters/" + filterId + "/activate")
                        .with(user(filterAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
    }

    private SavedMessage saveMessage(
            MailAccount account,
            String gmailMessageId,
            String subject,
            String sender,
            AttachmentSpec... specs) {
        MailMessageRecord message = new MailMessageRecord(
                null, account.id(), gmailMessageId, "thread-" + gmailMessageId, sender,
                List.of("dest@example.com"), subject, NOW, NOW, specs.length > 0,
                "snippet-" + gmailMessageId);
        List<MailAttachmentRecord> attachments = Arrays.stream(specs)
                .map(spec -> new MailAttachmentRecord(
                        null, null, spec.partId(), "gmail-unstable-" + spec.partId(),
                        spec.filename(), spec.mimeType(), 10L,
                        null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null))
                .toList();
        MailMessageRecord savedMessage = mailMessageRepository.saveMessageWithAttachments(
                message, attachments);
        Map<String, MailAttachmentRecord> byPart = new LinkedHashMap<>();
        for (MailAttachmentRecord attachment :
                mailMessageRepository.findAttachmentsByMessageId(savedMessage.id())) {
            byPart.put(attachment.partId(), attachment);
        }
        return new SavedMessage(savedMessage, byPart);
    }

    private MailAttachmentRecord reload(SavedMessage saved, String partId) {
        return mailAttachmentRepository
                .findAttachmentById(saved.attachment(partId).id())
                .orElseThrow();
    }

    private MailAttachmentStatus attachmentStatus(SavedMessage saved, String partId) {
        return reload(saved, partId).status();
    }

    private long auditCount() {
        Long count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM audit_log WHERE action = 'MAIL_ATTACHMENT_DOWNLOADED'",
                Long.class);
        return count == null ? 0L : count;
    }

    private static Path createBaseDir() {
        try {
            return Files.createTempDirectory("hist022-att-scheduler-it-").toAbsolutePath();
        } catch (IOException ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static String sha256Hex(byte[] content) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(content));
    }

    private static List<Path> filesUnderBaseDir() {
        if (!Files.exists(BASE_DIR)) {
            return List.of();
        }
        try (Stream<Path> paths = Files.walk(BASE_DIR)) {
            return paths
                    .filter(path -> !path.equals(BASE_DIR))
                    .filter(path -> Files.isRegularFile(path))
                    .sorted()
                    .toList();
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot list attachment temp files", ex);
        }
    }

    private static void clearBaseDir() {
        if (!Files.exists(BASE_DIR)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(BASE_DIR)) {
            paths.sorted(Comparator.reverseOrder())
                    .filter(path -> !path.equals(BASE_DIR))
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                            // Best effort cleanup of test files.
                        }
                    });
        } catch (IOException ignored) {
            // Best effort cleanup of test files.
        }
    }

    private MailAccount saveConnectedAccount(String name) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, scope.id(),
                MailAccountStatus.CONNECTED, tokenCipher.encrypt(REFRESH_TOKEN), NOW, null, null,
                NOW, 0));
    }

    private MailAccount saveNotConnectedAccount(String name) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, scope.id(),
                MailAccountStatus.PENDING_AUTH, null, null, null, null, NOW, 0));
    }

    private User saveUserWithRole(
            String email, UserStatus status, Long groupId, String moduleCode, ModuleRole role) {
        User user = findOrSaveUser(email, status, groupId);
        Module module = moduleRepository.findByCode(moduleCode).orElseThrow();
        boolean exists = userModuleRoleRepository
                .findByUserId(user.id()).stream()
                .anyMatch(relation -> relation.moduleId().equals(module.id()));
        if (!exists) {
            userModuleRoleRepository.save(new UserModuleRole(user.id(), module.id(), role));
        }
        return user;
    }

    private User findOrSaveUser(String email, UserStatus status, Long groupId) {
        return userRepository.findByEmail(email).orElseGet(() -> userRepository.save(new User(
                null, email, "Test", "User", status, groupId, NOW,
                status == UserStatus.APPROVED ? NOW : null, null)));
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private void cleanTestData() {
        jdbcTemplate.update(
                "DELETE FROM audit_log WHERE entity_type IN ('MAIL_ATTACHMENT', 'MAIL_FILTER')");
        jdbcTemplate.update("DELETE FROM shedlock WHERE name LIKE 'mail-attachment-%'");
        jdbcTemplate.update("DELETE FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-att-sched-it-%')");
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-att-sched-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mail-att-sched-it-%'");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'mail-att-sched-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'mail-att-sched-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update(
                    "DELETE FROM app_group WHERE name LIKE 'mail-att-sched-it-%' "
                            + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                            + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }

    private record AttachmentSpec(String partId, String filename, String mimeType) {
    }

    private record SavedMessage(
            MailMessageRecord message, Map<String, MailAttachmentRecord> attachmentsById) {

        MailAttachmentRecord attachment(String partId) {
            MailAttachmentRecord attachment = attachmentsById.get(partId);
            if (attachment == null) {
                throw new IllegalArgumentException("Missing test attachment " + partId);
            }
            return attachment;
        }
    }

    @TestConfiguration
    static class TestProcessorConfiguration {

        @Bean
        MailProcessor testAttachmentProcessor() {
            return new MailProcessor() {
                @Override
                public String getCode() {
                    return "TEST_PROCESSOR";
                }

                @Override
                public ProcessingResult process(MailProcessingContext context) {
                    return ProcessingResult.success();
                }
            };
        }
    }
}
