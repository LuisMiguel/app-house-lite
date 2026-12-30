package com.apphouse.mailbox.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.application.service.MailAttachmentDownloadService;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailAttachmentContent;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Pruebas de integración del endpoint de descarga de adjuntos y del servicio de descarga sobre
 * PostgreSQL real, almacenamiento en disco temporal y un doble de Gmail.
 */
@SpringBootTest(properties = {
        "app.initial-admin-email=mail-att-dl-it-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mailbox.google.redirect-uri=http://localhost:8080/api/v1/mailbox/oauth/callback",
        "app.mailbox.token-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.mailbox.oauth.state-ttl=10m",
        "app.mailbox.attachments.download-cron=-",
        "app.mailbox.attachments.retention-cron=-"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
class MailAttachmentDownloadApiIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant OLD_DOWNLOAD = Instant.parse("2026-11-01T10:00:00Z");
    private static final String GMAIL_READONLY =
            "https://www.googleapis.com/auth/gmail.readonly";
    private static final String REFRESH_TOKEN = "mail-att-dl-it-refresh";
    private static final String ACCESS_TOKEN = "mail-att-dl-it-access";
    private static final long MAX_SIZE_BYTES = 32L;
    private static final Path BASE_DIR = createBaseDir();

    @DynamicPropertySource
    static void attachmentProperties(DynamicPropertyRegistry registry) {
        registry.add("app.mailbox.attachments.base-dir", BASE_DIR::toString);
        registry.add("app.mailbox.attachments.max-size-bytes", () -> Long.toString(MAX_SIZE_BYTES));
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
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private MailMessageRepository mailMessageRepository;

    @Autowired
    private MailAttachmentRepository mailAttachmentRepository;

    @Autowired
    private MailAttachmentStoragePort mailAttachmentStoragePort;

    @Autowired
    private MailAttachmentDownloadUseCase deliveryUseCase;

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
    private Group outside;
    private User admin;
    private User reader;
    private User noAccess;
    private User noRole;
    private User pending;
    private User outsideAdmin;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        clearBaseDir();
        reset(googleOAuthPort, mailboxGateway);
        given(googleOAuthPort.refreshAccessToken(REFRESH_TOKEN))
                .willReturn(new OAuthTokens(ACCESS_TOKEN, null, GMAIL_READONLY));

        Group root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("mail-att-dl-it-scope", root.id());
        outside = saveGroup("mail-att-dl-it-outside", root.id());

        admin = saveUserWithRole(
                "mail-att-dl-it-admin@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.ADMIN);
        reader = saveUserWithRole(
                "mail-att-dl-it-reader@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.READER);
        noAccess = saveUserWithRole(
                "mail-att-dl-it-noaccess@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.NO_ACCESS);
        noRole = saveUser("mail-att-dl-it-norole@example.com", UserStatus.APPROVED, scope.id());
        pending = saveUserWithRole(
                "mail-att-dl-it-pending@example.com", UserStatus.PENDING, scope.id(),
                ModuleRole.ADMIN);
        outsideAdmin = saveUserWithRole(
                "mail-att-dl-it-outside@example.com", UserStatus.APPROVED, outside.id(),
                ModuleRole.ADMIN);
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
        clearBaseDir();
    }

    @Test
    void endpointEnforcesSessionRoleScopeCsrfAndMissingAttachment() throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-dl-it-sec");
        SavedAttachment saved = saveSingleAttachment(
                account, "g-sec", "Sec message", "SEC-SENDER", "1.2", "sec.pdf", "application/pdf");
        String url = downloadUrl(saved.attachment().id());

        mockMvc.perform(post(url).with(csrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(post(url).with(user(pending.email())).with(csrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(post(url).with(user(noRole.email())).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(post(url).with(user(noAccess.email())).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(post(url).with(user(outsideAdmin.email())).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(post(url).with(user(admin.email())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));
        mockMvc.perform(post(downloadUrl(999_999L))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        verifyNoInteractions(googleOAuthPort, mailboxGateway);
        assertThat(auditCountForAttachment(saved.attachment().id())).isZero();

        byte[] bytes = bytes("ROLE-CONTENT");
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-sec", "1.2"))
                .willReturn(new MailAttachment("sec.pdf", "application/pdf", bytes));

        mockMvc.perform(post(url).with(user(reader.email())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(bytes));
        // La segunda petición (ADMIN) se sirve del almacenamiento local sin volver a Gmail.
        mockMvc.perform(post(url).with(user(admin.email())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(bytes));

        verify(mailboxGateway, times(1)).downloadAttachment(ACCESS_TOKEN, "g-sec", "1.2");
        assertThat(auditCountForAttachment(saved.attachment().id())).isEqualTo(2);
    }

    @Test
    void servesSafeHeadersStoredMimePartIdAndRecordsAuditAndCleanLogs() throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-dl-it-headers");
        String subjectMarker = "TOPSECRET-SUBJECT-022";
        String senderMarker = "topsecret-sender@example.com";
        String filenameMarker = "factura \"año\".pdf";
        byte[] bytes = bytes("TOPSECRET-CONTENT-022");
        SavedAttachment saved = saveSingleAttachment(
                account, "g-headers", subjectMarker, senderMarker, "1.2", filenameMarker,
                "application/pdf");
        long attachmentId = saved.attachment().id();
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-headers", "1.2"))
                .willReturn(new MailAttachment("ignored-from-gmail.bin", "application/pdf", bytes));

        Logger logger = (Logger) LoggerFactory.getLogger(MailAttachmentDownloadService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            MvcResult result = mockMvc.perform(post(downloadUrl(attachmentId))
                            .with(user(reader.email())).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(header().string(
                            HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE))
                    .andExpect(header().string(
                            HttpHeaders.CONTENT_LENGTH, Integer.toString(bytes.length)))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string(
                            HttpHeaders.CONTENT_DISPOSITION,
                            containsString("attachment; filename=\"factura _a_o_.pdf\"")))
                    .andExpect(header().string(
                            HttpHeaders.CONTENT_DISPOSITION,
                            containsString("filename*=UTF-8''factura%20%22a%C3%B1o%22.pdf")))
                    .andReturn();
            assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(bytes);
            String disposition = result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION);
            assertThat(disposition).doesNotContain("\r").doesNotContain("\n");

            MailAttachmentRecord record =
                    mailAttachmentRepository.findAttachmentById(attachmentId).orElseThrow();
            assertThat(record.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
            assertThat(record.sha256()).isEqualTo(sha256Hex(bytes));
            assertThat(record.sizeBytes()).isEqualTo(bytes.length);
            assertThat(record.downloadedAt()).isNotNull();
            assertThat(record.errorReason()).isNull();
            assertThat(record.localPath()).startsWith(
                    account.id() + "/" + saved.message().id() + "/" + attachmentId + "/");
            assertThat(record.localPath()).doesNotContain("..");
            Path stored = BASE_DIR.resolve(record.localPath()).normalize();
            assertThat(stored.startsWith(BASE_DIR)).isTrue();
            assertThat(Files.readAllBytes(stored)).isEqualTo(bytes);

            // El partId guardado es la única referencia usada; nunca el id inestable de Gmail.
            verify(mailboxGateway, times(1))
                    .downloadAttachment(ACCESS_TOKEN, "g-headers", "1.2");
            verify(mailboxGateway, never())
                    .downloadAttachment(anyString(), anyString(), eq("gmail-unstable-999"));

            Map<String, Object> audit = jdbcTemplate.queryForMap(
                    "SELECT actor_id, entity_type, entity_id, group_id, "
                            + "previous_value::text AS previous, new_value::text AS next "
                            + "FROM audit_log WHERE action = 'MAIL_ATTACHMENT_DOWNLOADED' "
                            + "AND entity_id = ?",
                    attachmentId);
            assertThat(((Number) audit.get("actor_id")).longValue())
                    .isEqualTo(reader.id());
            assertThat(audit.get("entity_type")).isEqualTo("MAIL_ATTACHMENT");
            assertThat(((Number) audit.get("entity_id")).longValue()).isEqualTo(attachmentId);
            assertThat(((Number) audit.get("group_id")).longValue()).isEqualTo(scope.id());
            assertThat(audit.get("previous")).isNull();
            String next = (String) audit.get("next");
            assertThat(next).contains("DOWNLOADED").contains("sizeBytes");
            assertThat(next)
                    .doesNotContain("TOPSECRET-CONTENT-022")
                    .doesNotContain("TOPSECRET-SUBJECT-022")
                    .doesNotContain("factura")
                    .doesNotContain("topsecret-sender");

            assertThat(appender.list).isNotEmpty();
            assertThat(appender.list).anySatisfy(event ->
                    assertThat(event.getFormattedMessage())
                            .contains("attachmentId=" + attachmentId)
                            .contains("DOWNLOADED"));
            for (ILoggingEvent event : appender.list) {
                assertThat(event.getFormattedMessage())
                        .doesNotContain("TOPSECRET-CONTENT-022")
                        .doesNotContain("TOPSECRET-SUBJECT-022")
                        .doesNotContain("factura")
                        .doesNotContain("topsecret-sender")
                        .doesNotContain(record.localPath());
            }
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void localDownloadWorksWithoutConnectedAccountButMissingLocalNeedsConnected() throws Exception {
        MailAccount account = saveNotConnectedAccount("mail-att-dl-it-local");
        SavedAttachment saved = saveSingleAttachment(
                account, "g-local", "Local message", "sender@example.com",
                "1.2", "local.pdf", "application/pdf");
        byte[] bytes = bytes("LOCAL-BYTES");
        String relative = mailAttachmentStoragePort.store(
                account.id(), saved.message().id(), saved.attachment().id(),
                saved.attachment().filename(), bytes);
        MailAttachmentRecord downloaded = saved.attachment().withDownloaded(
                relative, sha256Hex(bytes), bytes.length, OLD_DOWNLOAD);
        mailAttachmentRepository.saveAttachment(downloaded);

        mockMvc.perform(post(downloadUrl(saved.attachment().id()))
                        .with(user(reader.email())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE))
                .andExpect(content().bytes(bytes));
        verifyNoInteractions(googleOAuthPort, mailboxGateway);
        assertThat(auditCountForAttachment(saved.attachment().id())).isEqualTo(1);

        SavedAttachment missing = saveSingleAttachment(
                account, "g-local-missing", "Missing message", "sender@example.com",
                "1.3", "missing.pdf", "application/pdf");
        MailAttachmentRecord downloadedMissing = missing.attachment().withDownloaded(
                account.id() + "/" + missing.message().id() + "/"
                        + missing.attachment().id() + "/missing.pdf",
                sha256Hex(bytes), bytes.length, OLD_DOWNLOAD);
        mailAttachmentRepository.saveAttachment(downloadedMissing);

        mockMvc.perform(post(downloadUrl(missing.attachment().id()))
                        .with(user(reader.email())).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAIL_ACCOUNT_NOT_AVAILABLE"));
        verifyNoInteractions(googleOAuthPort, mailboxGateway);
    }

    @Test
    void missingOrPurgedFileIsDownloadedFromGmailAndPersisted() throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-dl-it-redownload");
        SavedAttachment missingFile = saveSingleAttachment(
                account, "g-redownload-1", "Missing file", "sender@example.com",
                "1.2", "missing.pdf", "application/pdf");
        mailAttachmentRepository.saveAttachment(missingFile.attachment().withDownloaded(
                account.id() + "/" + missingFile.message().id() + "/"
                        + missingFile.attachment().id() + "/missing.pdf",
                sha256Hex(bytes("old")), 3L, OLD_DOWNLOAD));

        SavedAttachment purged = saveSingleAttachment(
                account, "g-redownload-2", "Purged", "sender@example.com",
                "1.3", "purged.txt", "text/plain");
        mailAttachmentRepository.saveAttachment(
                purged.attachment().withDownloaded(
                        account.id() + "/" + purged.message().id() + "/"
                                + purged.attachment().id() + "/purged.txt",
                        sha256Hex(bytes("purged-old")), 10L, OLD_DOWNLOAD).withPurged());

        byte[] missingBytes = bytes("MISSING-RECOVERED");
        byte[] purgedBytes = bytes("PURGED-RECOVERED");
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-redownload-1", "1.2"))
                .willReturn(new MailAttachment("missing.pdf", "application/pdf", missingBytes));
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-redownload-2", "1.3"))
                .willReturn(new MailAttachment("purged.txt", "text/plain", purgedBytes));

        mockMvc.perform(post(downloadUrl(missingFile.attachment().id()))
                        .with(user(reader.email())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(missingBytes));
        mockMvc.perform(post(downloadUrl(purged.attachment().id()))
                        .with(user(reader.email())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(purgedBytes));

        for (Map.Entry<SavedAttachment, byte[]> entry : List.of(
                Map.entry(missingFile, missingBytes), Map.entry(purged, purgedBytes))) {
            MailAttachmentRecord reloaded = mailAttachmentRepository
                    .findAttachmentById(entry.getKey().attachment().id()).orElseThrow();
            assertThat(reloaded.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
            assertThat(reloaded.localPath()).isNotBlank();
            assertThat(reloaded.sha256()).isEqualTo(sha256Hex(entry.getValue()));
            assertThat(reloaded.sizeBytes()).isEqualTo(entry.getValue().length);
            assertThat(reloaded.errorReason()).isNull();
            assertThat(Files.exists(BASE_DIR.resolve(reloaded.localPath()))).isTrue();
        }
    }

    @Test
    void sizeLimitMarksErrorWithoutStoringAndAllowsExactLimit() throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-dl-it-size");
        SavedAttachment tooLarge = saveSingleAttachment(
                account, "g-size-1", "Too large", "sender@example.com",
                "1.2", "big.bin", "application/octet-stream");
        byte[] exceeded = new byte[(int) MAX_SIZE_BYTES + 1];
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-size-1", "1.2"))
                .willReturn(new MailAttachment(
                        "big.bin", "application/octet-stream", exceeded));

        mockMvc.perform(post(downloadUrl(tooLarge.attachment().id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));

        MailAttachmentRecord failed = mailAttachmentRepository
                .findAttachmentById(tooLarge.attachment().id()).orElseThrow();
        assertThat(failed.status()).isEqualTo(MailAttachmentStatus.ERROR);
        assertThat(failed.errorReason()).isEqualTo("SIZE_LIMIT_EXCEEDED");
        assertThat(failed.localPath()).isNull();
        assertThat(auditCountForAttachment(tooLarge.attachment().id())).isZero();
        assertThat(filesUnderBaseDir()).isEmpty();

        SavedAttachment exactLimit = saveSingleAttachment(
                account, "g-size-2", "Exact limit", "sender@example.com",
                "1.3", "limit.bin", "application/octet-stream");
        byte[] exact = new byte[(int) MAX_SIZE_BYTES];
        for (int i = 0; i < exact.length; i++) {
            exact[i] = (byte) (i + 1);
        }
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-size-2", "1.3"))
                .willReturn(new MailAttachment(
                        "limit.bin", "application/octet-stream", exact));

        mockMvc.perform(post(downloadUrl(exactLimit.attachment().id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(exact));

        MailAttachmentRecord downloaded = mailAttachmentRepository
                .findAttachmentById(exactLimit.attachment().id()).orElseThrow();
        assertThat(downloaded.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(downloaded.sizeBytes()).isEqualTo(MAX_SIZE_BYTES);
        assertThat(Files.readAllBytes(BASE_DIR.resolve(downloaded.localPath())))
                .isEqualTo(exact);
    }

    @Test
    void timeoutReturns504LeavesErrorWithoutFilesAndCanBeRetried() throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-dl-it-timeout");
        SavedAttachment saved = saveSingleAttachment(
                account, "g-timeout", "Timeout", "sender@example.com",
                "1.2", "slow.pdf", "application/pdf");
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-timeout", "1.2"))
                .willAnswer(invocation -> {
                    Thread.sleep(5_000);
                    return new MailAttachment(
                            "slow.pdf", "application/pdf", bytes("TOO-LATE"));
                });

        mockMvc.perform(post(downloadUrl(saved.attachment().id()))
                        .with(user(reader.email())).with(csrf()))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.code").value("ATTACHMENT_DOWNLOAD_TIMEOUT"));

        MailAttachmentRecord failed = mailAttachmentRepository
                .findAttachmentById(saved.attachment().id()).orElseThrow();
        assertThat(failed.status()).isEqualTo(MailAttachmentStatus.ERROR);
        assertThat(failed.errorReason()).isEqualTo("DOWNLOAD_TIMEOUT");
        assertThat(failed.localPath()).isNull();
        assertThat(filesUnderBaseDir()).isEmpty();

        reset(mailboxGateway);
        byte[] retryBytes = bytes("RETRY-OK");
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-timeout", "1.2"))
                .willReturn(new MailAttachment("slow.pdf", "application/pdf", retryBytes));
        mockMvc.perform(post(downloadUrl(saved.attachment().id()))
                        .with(user(reader.email())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(retryBytes));

        MailAttachmentRecord downloaded = mailAttachmentRepository
                .findAttachmentById(saved.attachment().id()).orElseThrow();
        assertThat(downloaded.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(downloaded.errorReason()).isNull();
        assertThat(Files.exists(BASE_DIR.resolve(downloaded.localPath()))).isTrue();
    }

    @Test
    void manipulatesLocalPathTraversalAndSanitizesTraversalFilename() throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-dl-it-traversal");
        Path outsideSecret = BASE_DIR.getParent().resolve(
                "hist022-outside-" + UUID.randomUUID() + ".txt");
        byte[] secretBytes = bytes("OUTSIDE-SECRET-DATA");
        Files.write(outsideSecret, secretBytes);
        try {
            SavedAttachment relative = saveSingleAttachment(
                    account, "g-trav-1", "Relative traversal", "sender@example.com",
                    "1.2", "a.pdf", "application/pdf");
            mailAttachmentRepository.saveAttachment(relative.attachment().withDownloaded(
                    "../" + outsideSecret.getFileName(), sha256Hex(secretBytes),
                    secretBytes.length, OLD_DOWNLOAD));

            SavedAttachment absolute = saveSingleAttachment(
                    account, "g-trav-2", "Absolute traversal", "sender@example.com",
                    "1.3", "b.pdf", "application/pdf");
            mailAttachmentRepository.saveAttachment(absolute.attachment().withDownloaded(
                    outsideSecret.toAbsolutePath().toString(), sha256Hex(secretBytes),
                    secretBytes.length, OLD_DOWNLOAD));

            SavedAttachment traversalName = saveSingleAttachment(
                    account, "g-trav-3", "Traversal filename", "sender@example.com",
                    "1.4", "../../evil-022.txt", "text/plain");

            byte[] relativeBytes = bytes("FROM-GMAIL-REL");
            byte[] absoluteBytes = bytes("FROM-GMAIL-ABS");
            byte[] filenameBytes = bytes("FROM-GMAIL-NAME");
            given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-trav-1", "1.2"))
                    .willReturn(new MailAttachment("a.pdf", "application/pdf", relativeBytes));
            given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-trav-2", "1.3"))
                    .willReturn(new MailAttachment("b.pdf", "application/pdf", absoluteBytes));
            given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-trav-3", "1.4"))
                    .willReturn(new MailAttachment(
                            "../../evil-022.txt", "text/plain", filenameBytes));

            mockMvc.perform(post(downloadUrl(relative.attachment().id()))
                            .with(user(reader.email())).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(content().bytes(relativeBytes));
            mockMvc.perform(post(downloadUrl(absolute.attachment().id()))
                            .with(user(reader.email())).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(content().bytes(absoluteBytes));
            mockMvc.perform(post(downloadUrl(traversalName.attachment().id()))
                            .with(user(reader.email())).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(content().bytes(filenameBytes));

            for (SavedAttachment saved : List.of(relative, absolute, traversalName)) {
                MailAttachmentRecord record = mailAttachmentRepository
                        .findAttachmentById(saved.attachment().id()).orElseThrow();
                assertThat(record.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
                assertThat(record.localPath()).doesNotContain("..").doesNotContain("\\");
                Path stored = BASE_DIR.resolve(record.localPath()).normalize();
                assertThat(stored.startsWith(BASE_DIR)).isTrue();
                assertThat(Files.exists(stored)).isTrue();
            }
            assertThat(Files.readAllBytes(outsideSecret)).isEqualTo(secretBytes);
            assertThat(Files.exists(BASE_DIR.getParent().resolve("evil-022.txt"))).isFalse();
        } finally {
            Files.deleteIfExists(outsideSecret);
            Files.deleteIfExists(BASE_DIR.getParent().resolve("evil-022.txt"));
        }
    }

    @Test
    void concurrentDownloadsCallGmailOnceAndLeaveCompleteSingleFile() throws Exception {
        MailAccount account = saveConnectedAccount("mail-att-dl-it-concurrency");
        SavedAttachment saved = saveSingleAttachment(
                account, "g-concurrent", "Concurrent", "sender@example.com",
                "1.2", "concurrent.pdf", "application/pdf");
        byte[] expected = bytes("CONCURRENT-CONTENT-022");
        AtomicInteger gatewayCalls = new AtomicInteger();
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-concurrent", "1.2"))
                .willAnswer(invocation -> {
                    gatewayCalls.incrementAndGet();
                    Thread.sleep(300);
                    return new MailAttachment("concurrent.pdf", "application/pdf", expected);
                });

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<byte[]>> futures = List.of(
                    pool.submit(() -> {
                        start.await(5, TimeUnit.SECONDS);
                        MailAttachmentContent content = deliveryUseCase.downloadForUser(
                                reader.email(), saved.attachment().id());
                        return content.content();
                    }),
                    pool.submit(() -> {
                        start.await(5, TimeUnit.SECONDS);
                        MailAttachmentContent content = deliveryUseCase.downloadForUser(
                                reader.email(), saved.attachment().id());
                        return content.content();
                    }));
            start.countDown();
            for (Future<byte[]> future : futures) {
                assertThat(future.get(15, TimeUnit.SECONDS)).isEqualTo(expected);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(gatewayCalls).hasValue(1);
        verify(mailboxGateway, times(1))
                .downloadAttachment(ACCESS_TOKEN, "g-concurrent", "1.2");
        MailAttachmentRecord record = mailAttachmentRepository
                .findAttachmentById(saved.attachment().id()).orElseThrow();
        assertThat(record.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(record.sha256()).isEqualTo(sha256Hex(expected));
        assertThat(record.sizeBytes()).isEqualTo(expected.length);
        List<Path> files = filesUnderBaseDir();
        assertThat(files).hasSize(1);
        assertThat(files.get(0).getFileName().toString()).doesNotEndWith(".tmp");
        assertThat(Files.readAllBytes(files.get(0))).isEqualTo(expected);
    }

    @Test
    void openApiDocumentsAttachmentDownloadContract() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/attachments/{id}/download'].post").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/attachments/{id}/download'].post"
                                + ".responses['200'].content['application/octet-stream']"
                                + ".schema.type").value("string"))
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/attachments/{id}/download'].post"
                                + ".responses['200'].content['application/octet-stream']"
                                + ".schema.format").value("binary"))
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/attachments/{id}/download'].post"
                                + ".responses['401']").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/attachments/{id}/download'].post"
                                + ".responses['403']").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/attachments/{id}/download'].post"
                                + ".responses['404']").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/attachments/{id}/download'].post"
                                + ".responses['409']").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/attachments/{id}/download'].post"
                                + ".responses['504']").exists());
    }

    private static Path createBaseDir() {
        try {
            return Files.createTempDirectory("hist022-att-download-it-").toAbsolutePath();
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

    private static String downloadUrl(Long attachmentId) {
        return "/api/v1/mailbox/attachments/" + attachmentId + "/download";
    }

    private SavedAttachment saveSingleAttachment(
            MailAccount account,
            String gmailMessageId,
            String subject,
            String sender,
            String partId,
            String filename,
            String mimeType) {
        MailMessageRecord message = new MailMessageRecord(
                null, account.id(), gmailMessageId, "thread-" + gmailMessageId, sender,
                List.of("dest@example.com"), subject, NOW, NOW, true, "snippet-" + gmailMessageId);
        MailAttachmentRecord attachment = new MailAttachmentRecord(
                null, null, partId, "gmail-unstable-999", filename, mimeType, 10L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);
        MailMessageRecord savedMessage = mailMessageRepository.saveMessageWithAttachments(
                message, List.of(attachment));
        MailAttachmentRecord savedAttachment = mailMessageRepository
                .findAttachmentsByMessageId(savedMessage.id()).stream()
                .filter(candidate -> partId.equals(candidate.partId()))
                .findFirst()
                .orElseThrow();
        return new SavedAttachment(savedMessage, savedAttachment);
    }

    private long auditCountForAttachment(Long attachmentId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM audit_log WHERE action = 'MAIL_ATTACHMENT_DOWNLOADED' "
                        + "AND entity_id = ?",
                Long.class,
                attachmentId);
        return count == null ? 0L : count;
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
        return saveAccount(name, scope.id(), MailAccountStatus.CONNECTED);
    }

    private MailAccount saveNotConnectedAccount(String name) {
        return saveAccount(name, scope.id(), MailAccountStatus.PENDING_AUTH);
    }

    private MailAccount saveAccount(String name, Long groupId, MailAccountStatus status) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, groupId, status,
                status == MailAccountStatus.CONNECTED ? tokenCipher.encrypt(REFRESH_TOKEN) : null,
                status == MailAccountStatus.CONNECTED ? NOW : null,
                null, null, NOW, 0));
    }

    private User saveUserWithRole(
            String email, UserStatus status, Long groupId, ModuleRole role) {
        User user = saveUser(email, status, groupId);
        Module mailbox = moduleRepository.findByCode("mailbox").orElseThrow();
        userModuleRoleRepository.save(new UserModuleRole(user.id(), mailbox.id(), role));
        return user;
    }

    private User saveUser(String email, UserStatus status, Long groupId) {
        return userRepository.save(new User(
                null, email, "Test", "User", status, groupId, NOW,
                status == UserStatus.APPROVED ? NOW : null, null));
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private void cleanTestData() {
        jdbcTemplate.update(
                "DELETE FROM audit_log WHERE entity_type IN ('MAIL_ATTACHMENT', 'MAIL_FILTER')");
        jdbcTemplate.update("DELETE FROM shedlock WHERE name LIKE 'mail-attachment-%'");
        jdbcTemplate.update("DELETE FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-att-dl-it-%')");
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-att-dl-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mail-att-dl-it-%'");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'mail-att-dl-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'mail-att-dl-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update(
                    "DELETE FROM app_group WHERE name LIKE 'mail-att-dl-it-%' "
                            + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                            + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }

    private record SavedAttachment(
            MailMessageRecord message, MailAttachmentRecord attachment) {
    }
}
