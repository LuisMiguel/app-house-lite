package com.apphouse.mailbox.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAccountErrorReasons;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessage;
import com.apphouse.mailbox.domain.model.MailMessagePart;
import com.apphouse.mailbox.domain.model.MailMessageQuery;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.model.MailMessageSummary;
import com.apphouse.mailbox.domain.model.MailSyncResult;
import com.apphouse.mailbox.domain.model.MailSyncState;
import com.apphouse.mailbox.domain.model.MailboxGatewayException;
import com.apphouse.mailbox.domain.model.MailboxMessagePage;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailSyncAsyncExecutor;
import com.apphouse.mailbox.domain.port.out.MailSyncStateRepository;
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
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "app.initial-admin-email=mail-sync-it-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mailbox.google.redirect-uri=http://localhost:8080/api/v1/mailbox/oauth/callback",
        "app.mailbox.token-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.mailbox.oauth.state-ttl=10m"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
class MailSyncApiIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant EARLIER = Instant.parse("2026-12-25T08:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-25T09:00:00Z");
    private static final String GMAIL_READONLY =
            "https://www.googleapis.com/auth/gmail.readonly";
    private static final String REFRESH_TOKEN = "mail-sync-it-refresh";
    private static final String ACCESS_TOKEN = "mail-sync-it-access";

    @MockitoBean
    private GoogleOAuthPort googleOAuthPort;

    @MockitoBean
    private MailboxGateway mailboxGateway;

    @MockitoBean
    private MailSyncAsyncExecutor mailSyncAsyncExecutor;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private MailMessageRepository mailMessageRepository;

    @Autowired
    private MailSyncStateRepository mailSyncStateRepository;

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
    private Group root;
    private Group scope;
    private Group outside;
    private User admin;
    private User reader;
    private User noRole;
    private User pending;
    private User outsideAdmin;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        reset(googleOAuthPort, mailboxGateway, mailSyncAsyncExecutor);
        doAnswer(invocation -> {
            Runnable task = invocation.getArgument(0);
            task.run();
            return null;
        }).when(mailSyncAsyncExecutor).submit(any(Runnable.class));
        root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("mail-sync-it-scope", root.id());
        outside = saveGroup("mail-sync-it-outside", root.id());

        admin = saveUserWithRole(
                "mail-sync-it-admin@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.ADMIN);
        reader = saveUserWithRole(
                "mail-sync-it-reader@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.READER);
        noRole = saveUser("mail-sync-it-norole@example.com", UserStatus.APPROVED, scope.id());
        pending = saveUserWithRole(
                "mail-sync-it-pending@example.com", UserStatus.PENDING, scope.id(),
                ModuleRole.ADMIN);
        outsideAdmin = saveUserWithRole(
                "mail-sync-it-outside@example.com", UserStatus.APPROVED, outside.id(),
                ModuleRole.ADMIN);

        given(googleOAuthPort.refreshAccessToken(REFRESH_TOKEN))
                .willReturn(new OAuthTokens(ACCESS_TOKEN, null, GMAIL_READONLY));
        given(mailboxGateway.listMessages(eq(ACCESS_TOKEN), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(List.of(), null));
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void endpointsEnforceSessionRoleScopeAndCsrfPrecedence() throws Exception {
        MailAccount account = saveConnectedAccount("mail-sync-it-sec", scope.id(), REFRESH_TOKEN);
        String syncPath = "/api/v1/mailbox/accounts/" + account.id() + "/sync";
        String statePath = "/api/v1/mailbox/accounts/" + account.id() + "/sync-state";
        String messagesPath = "/api/v1/mailbox/accounts/" + account.id() + "/messages";

        mockMvc.perform(post(syncPath).with(csrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(post(syncPath).with(user(pending.email())).with(csrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(post(syncPath).with(user(reader.email())).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(post(syncPath).with(user(admin.email())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));
        mockMvc.perform(post(syncPath).with(user(noRole.email())).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(post(syncPath).with(user(outsideAdmin.email())).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(post("/api/v1/mailbox/accounts/999999/sync")
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get(statePath))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(statePath).with(user(pending.email())))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(statePath).with(user(noRole.email())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(statePath).with(user(outsideAdmin.email())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(statePath).with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(account.id()));

        mockMvc.perform(get(messagesPath))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(messagesPath).with(user(noRole.email())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(messagesPath).with(user(outsideAdmin.email())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/mailbox/accounts/999999/messages")
                        .with(user(reader.email())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(messagesPath).with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/mailbox/messages/999999").with(user(reader.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/mailbox/messages/999999"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(googleOAuthPort, mailboxGateway);
        verify(mailSyncAsyncExecutor, never()).submit(any());
    }

    @Test
    void manualSyncReturns202PersistsMessagesAndExposesStateListAndDetail() throws Exception {
        MailAccount account = saveConnectedAccount("mail-sync-it-ok", scope.id(), REFRESH_TOKEN);
        MailMessagePart rootAttachment = new MailMessagePart(
                "root", "image/png", "root.png", 7L, "att-root", null);
        MailMessagePart attachment = new MailMessagePart(
                "1.2", "application/pdf", "doc.pdf", 42L, "att-1", null);
        MailMessagePart inlinePart = new MailMessagePart(
                "1.1", "text/plain", null, 0L, null, null);
        MailMessagePart orphanAttachment = new MailMessagePart(
                null, "text/plain", "orphan.txt", 1L, "att-2", null);
        MailMessageSummary withAttachment = new MailMessageSummary(
                "g1", "thread-1", "Invoice 100% ready", "Alice <alice@example.com>",
                List.of("to@example.com", "cc@example.com"), EARLIER, "snippet one", true,
                List.of(rootAttachment, new MailMessagePart(
                        "1", "multipart/mixed", null, 0L, null,
                        List.of(attachment, inlinePart, orphanAttachment))));
        MailMessageSummary withoutAttachment = new MailMessageSummary(
                "g2", "thread-2", "Weekly report", "Bob <bob@example.com>",
                List.of("to@example.com"), LATER, "snippet two", false, List.of());
        given(mailboxGateway.listMessages(eq(ACCESS_TOKEN), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(
                        List.of(withoutAttachment, withAttachment), null));

        mockMvc.perform(post("/api/v1/mailbox/accounts/" + account.id() + "/sync")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));
        verify(mailSyncAsyncExecutor).submit(any(Runnable.class));
        verify(mailboxGateway).listMessages(eq(ACCESS_TOKEN), any(MailMessageQuery.class));

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/sync-state")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(account.id()))
                .andExpect(jsonPath("$.watermark").value("2026-12-25T09:00:00Z"))
                .andExpect(jsonPath("$.lastSyncAt").exists())
                .andExpect(jsonPath("$.result").value("SUCCESS"))
                .andExpect(jsonPath("$.newMessagesCount").value(2))
                .andExpect(jsonPath("$.inProgress").value(false));

        MvcResult page = mockMvc.perform(
                        get("/api/v1/mailbox/accounts/" + account.id() + "/messages")
                                .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].subject").value("Weekly report"))
                .andExpect(jsonPath("$.content[0].sender").value("Bob <bob@example.com>"))
                .andExpect(jsonPath("$.content[0].recipients[0]").value("to@example.com"))
                .andExpect(jsonPath("$.content[0].hasAttachments").value(false))
                .andExpect(jsonPath("$.content[0].receivedAt")
                        .value("2026-12-25T09:00:00Z"))
                .andExpect(jsonPath("$.content[0].readAt").exists())
                .andExpect(jsonPath("$.content[0].accountId").value(account.id()))
                .andExpect(jsonPath("$.content[0].gmailMessageId").doesNotExist())
                .andExpect(jsonPath("$.content[1].subject").value("Invoice 100% ready"))
                .andExpect(jsonPath("$.content[1].snippet").value("snippet one"))
                .andExpect(jsonPath("$.content[1].hasAttachments").value(true))
                .andExpect(jsonPath("$.content[1].recipients.length()").value(2))
                .andExpect(jsonPath("$.content[1].gmailMessageId").doesNotExist())
                .andReturn();
        long messageId = ((Number) JsonPath.read(
                page.getResponse().getContentAsString(), "$.content[1].id")).longValue();

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/messages")
                        .with(user(reader.email()))
                        .param("page", "1")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].subject").value("Invoice 100% ready"));

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/messages")
                        .with(user(reader.email()))
                        .param("sender", "alice")
                        .param("subject", "100%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].sent").doesNotExist())
                .andExpect(jsonPath("$.content[0].sender")
                        .value("Alice <alice@example.com>"));

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/messages")
                        .with(user(reader.email()))
                        .param("from", "2026-12-25T09:00:00Z")
                        .param("to", "2026-12-25T09:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].subject").value("Weekly report"));

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/messages")
                        .with(user(reader.email()))
                        .param("subject", "not-present"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/messages")
                        .with(user(reader.email()))
                        .param("from", "2026-12-26T00:00:00Z")
                        .param("to", "2026-12-25T00:00:00Z"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/messages")
                        .with(user(reader.email()))
                        .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/messages")
                        .with(user(reader.email()))
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/messages")
                        .with(user(reader.email()))
                        .param("from", "not-a-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

        mockMvc.perform(get("/api/v1/mailbox/messages/" + messageId)
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(messageId))
                .andExpect(jsonPath("$.accountId").value(account.id()))
                .andExpect(jsonPath("$.subject").value("Invoice 100% ready"))
                .andExpect(jsonPath("$.recipients[0]").value("to@example.com"))
                .andExpect(jsonPath("$.recipients[1]").value("cc@example.com"))
                .andExpect(jsonPath("$.attachments.length()").value(2))
                .andExpect(jsonPath("$.attachments[0].partId").value("root"))
                .andExpect(jsonPath("$.attachments[0].filename").value("root.png"))
                .andExpect(jsonPath("$.attachments[0].mimeType").value("image/png"))
                .andExpect(jsonPath("$.attachments[0].sizeBytes").value(7))
                .andExpect(jsonPath("$.attachments[0].sha256").doesNotExist())
                .andExpect(jsonPath("$.attachments[0].downloadedAt").doesNotExist())
                .andExpect(jsonPath("$.attachments[0].status").value("NOT_DOWNLOADED"))
                .andExpect(jsonPath("$.attachments[0].gmailAttachmentId").doesNotExist())
                .andExpect(jsonPath("$.attachments[0].localPath").doesNotExist())
                .andExpect(jsonPath("$.attachments[1].partId").value("1.2"))
                .andExpect(jsonPath("$.attachments[1].filename").value("doc.pdf"))
                .andExpect(jsonPath("$.attachments[1].mimeType").value("application/pdf"))
                .andExpect(jsonPath("$.attachments[1].sizeBytes").value(42))
                .andExpect(jsonPath("$.attachments[1].sha256").doesNotExist())
                .andExpect(jsonPath("$.attachments[1].downloadedAt").doesNotExist())
                .andExpect(jsonPath("$.attachments[1].status").value("NOT_DOWNLOADED"))
                .andExpect(jsonPath("$.attachments[1].gmailAttachmentId").doesNotExist())
                .andExpect(jsonPath("$.attachments[1].localPath").doesNotExist())
                .andExpect(jsonPath("$.gmailMessageId").doesNotExist());

        mockMvc.perform(get("/api/v1/mailbox/messages/" + messageId)
                        .with(user(outsideAdmin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/mailbox/messages/" + messageId)
                        .with(user(noRole.email())))
                .andExpect(status().isNotFound());
    }

    @Test
    void syncStateReportsNeverSyncedAndInProgressFromLockTable() throws Exception {
        MailAccount account = saveConnectedAccount("mail-sync-it-state", scope.id(), REFRESH_TOKEN);

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/sync-state")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(account.id()))
                .andExpect(jsonPath("$.watermark").doesNotExist())
                .andExpect(jsonPath("$.lastSyncAt").doesNotExist())
                .andExpect(jsonPath("$.result").doesNotExist())
                .andExpect(jsonPath("$.newMessagesCount").value(0))
                .andExpect(jsonPath("$.inProgress").value(false));

        jdbcTemplate.update(
                "INSERT INTO shedlock (name, lock_until, locked_at, locked_by) "
                        + "VALUES (?, CURRENT_TIMESTAMP + interval '5 minutes', "
                        + "CURRENT_TIMESTAMP, ?)",
                "mail-sync-" + account.id(), "mail-sync-it-test");

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/sync-state")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inProgress").value(true))
                .andExpect(jsonPath("$.newMessagesCount").value(0));
    }

    @Test
    void manualSyncReturns409WhenLockHeldOrAccountNotConnected() throws Exception {
        MailAccount pendingAccount =
                saveAccount("mail-sync-it-pending-acc", scope.id(), MailAccountStatus.PENDING_AUTH,
                        null);

        mockMvc.perform(post("/api/v1/mailbox/accounts/" + pendingAccount.id() + "/sync")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("MAIL_ACCOUNT_INVALID_STATE_TRANSITION"));

        MailAccount connected =
                saveConnectedAccount("mail-sync-it-locked", scope.id(), REFRESH_TOKEN);
        jdbcTemplate.update(
                "INSERT INTO shedlock (name, lock_until, locked_at, locked_by) "
                        + "VALUES (?, CURRENT_TIMESTAMP + interval '5 minutes', "
                        + "CURRENT_TIMESTAMP, ?)",
                "mail-sync-" + connected.id(), "mail-sync-it-test");

        mockMvc.perform(post("/api/v1/mailbox/accounts/" + connected.id() + "/sync")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SYNC_IN_PROGRESS"));

        verifyNoInteractions(googleOAuthPort, mailboxGateway);
        verify(mailSyncAsyncExecutor, never()).submit(any());
    }

    @Test
    void rejectedRefreshMovesAccountToErrorAndRecordsFailedSyncState() throws Exception {
        MailAccount account =
                saveConnectedAccount("mail-sync-it-rejected", scope.id(), REFRESH_TOKEN);
        String encryptedBefore = mailAccountRepository.findById(account.id()).orElseThrow()
                .refreshTokenEncrypted();
        doThrow(new GoogleAuthRejectedException("invalid_grant"))
                .when(googleOAuthPort).refreshAccessToken(REFRESH_TOKEN);

        mockMvc.perform(post("/api/v1/mailbox/accounts/" + account.id() + "/sync")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT status, email, refresh_token_encrypted, last_error_at, last_error_message "
                        + "FROM mail_account WHERE id = ?",
                account.id());
        assertThat(row.get("status")).isEqualTo("ERROR");
        assertThat(row.get("email")).isEqualTo("mail-sync-it-rejected@example.com");
        assertThat(row.get("refresh_token_encrypted")).isEqualTo(encryptedBefore);
        assertThat(row.get("last_error_at")).isNotNull();
        assertThat(row.get("last_error_message"))
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED);

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id() + "/sync-state")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("FAILED"))
                .andExpect(jsonPath("$.newMessagesCount").value(0))
                .andExpect(jsonPath("$.watermark").doesNotExist())
                .andExpect(jsonPath("$.lastSyncAt").exists())
                .andExpect(jsonPath("$.inProgress").value(false));

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + account.id())
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.lastErrorMessage")
                        .value(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED));

        verify(mailboxGateway, never()).listMessages(anyString(), any());

        MailAccount errorAccount =
                saveConnectedAccount("mail-sync-it-rejected-2", scope.id(), REFRESH_TOKEN);
        doThrow(new GoogleAuthRejectedException("invalid_grant"))
                .when(googleOAuthPort).refreshAccessToken(REFRESH_TOKEN);
        mockMvc.perform(post("/api/v1/mailbox/accounts/" + errorAccount.id() + "/sync")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isAccepted());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM mail_account WHERE id = ?", String.class, errorAccount.id()))
                .isEqualTo("ERROR");
    }

    @Test
    void openApiContractDocumentsSyncAndMessageOperationsWithoutInternalIds() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/accounts/{id}/sync'].post").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/accounts/{id}/sync'].post.responses['202']")
                        .exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/accounts/{id}/sync'].post.responses['401']")
                        .exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/accounts/{id}/sync'].post.responses['403']")
                        .exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/accounts/{id}/sync'].post.responses['404']")
                        .exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/accounts/{id}/sync'].post.responses['409']")
                        .exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/accounts/{id}/sync-state'].get").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/accounts/{id}/messages'].get").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/messages/{id}'].get").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mailbox/accounts/{id}/messages'].get.parameters[*].name")
                        .value(org.hamcrest.Matchers.hasItems(
                                "id", "page", "size", "sender", "subject", "from", "to")))
                .andExpect(jsonPath("$.components.schemas.MailSyncStateResponse").exists())
                .andExpect(jsonPath("$.components.schemas.MailMessagePageResponse").exists())
                .andExpect(jsonPath("$.components.schemas.MailMessageResponse").exists())
                .andExpect(jsonPath("$.components.schemas.MailMessageDetailResponse").exists())
                .andExpect(jsonPath("$.components.schemas.MailMessageAttachmentResponse").exists())
                .andExpect(jsonPath(
                        "$.components.schemas.MailMessageResponse.properties.gmailMessageId")
                        .doesNotExist())
                .andExpect(jsonPath(
                        "$.components.schemas.MailMessageAttachmentResponse.properties.partId")
                        .exists())
                .andExpect(jsonPath(
                        "$.components.schemas.MailMessageAttachmentResponse.properties"
                                + ".gmailAttachmentId")
                        .doesNotExist())
                .andExpect(jsonPath(
                        "$.components.schemas.MailMessageAttachmentResponse.properties.localPath")
                        .doesNotExist());
    }

    @Test
    void reconciliationOnNextSyncAddsMissingAttachmentsAndPreservesExistingOnes()
            throws Exception {
        MailAccount account =
                saveConnectedAccount("mail-sync-it-reconcile", scope.id(), REFRESH_TOKEN);
        MailAttachmentRecord existing = new MailAttachmentRecord(
                null, null, "1.2", "att-old", "existing.pdf", "application/pdf", 10L,
                "a".repeat(64), "/tmp/existing.pdf", MailAttachmentStatus.DOWNLOADED,
                NOW.minusSeconds(120), null);
        MailMessageRecord toReconcile = saveStoredMessage(
                account, "old-reconcile", false, List.of());
        MailMessageRecord preserved = saveStoredMessage(
                account, "old-preserved", true, List.of(existing));
        mailSyncStateRepository.save(new MailSyncState(
                account.id(), EARLIER, NOW.minusSeconds(3600), MailSyncResult.SUCCESS, 1));
        given(mailboxGateway.getMessage(ACCESS_TOKEN, "old-reconcile"))
                .willReturn(new MailMessage(
                        "old-reconcile", "thread-old-reconcile", "Old subject",
                        "Old Sender <old@example.com>", List.of("to@example.com"),
                        EARLIER.minusSeconds(60), "old snippet", true, null,
                        List.of(new MailMessagePart(
                                "root", "application/pdf", "root.pdf", 42L, "att-root", null))));

        mockMvc.perform(post("/api/v1/mailbox/accounts/" + account.id() + "/sync")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));

        ArgumentCaptor<MailMessageQuery> query =
                ArgumentCaptor.forClass(MailMessageQuery.class);
        verify(mailboxGateway).listMessages(eq(ACCESS_TOKEN), query.capture());
        assertThat(query.getValue().search())
                .isEqualTo("after:" + EARLIER.getEpochSecond());
        verify(mailboxGateway).getMessage(ACCESS_TOKEN, "old-reconcile");
        verify(mailboxGateway, never()).getMessage(ACCESS_TOKEN, "old-preserved");

        Map<String, Object> stateRow = jdbcTemplate.queryForMap(
                "SELECT watermark, result, attachments_reconciled_at "
                        + "FROM mail_sync_state WHERE account_id = ?",
                account.id());
        assertThat(((java.sql.Timestamp) stateRow.get("watermark")).toInstant())
                .isEqualTo(EARLIER);
        assertThat(stateRow.get("result")).isEqualTo("SUCCESS");
        assertThat(stateRow.get("attachments_reconciled_at")).isNotNull();

        mockMvc.perform(get("/api/v1/mailbox/messages/" + toReconcile.id())
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasAttachments").value(true))
                .andExpect(jsonPath("$.attachments.length()").value(1))
                .andExpect(jsonPath("$.attachments[0].partId").value("root"))
                .andExpect(jsonPath("$.attachments[0].filename").value("root.pdf"))
                .andExpect(jsonPath("$.attachments[0].status").value("NOT_DOWNLOADED"));

        List<MailAttachmentRecord> preservedAttachments =
                mailMessageRepository.findAttachmentsByMessageId(preserved.id());
        assertThat(preservedAttachments).hasSize(1);
        MailAttachmentRecord kept = preservedAttachments.get(0);
        assertThat(kept.partId()).isEqualTo("1.2");
        assertThat(kept.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(kept.sha256()).isEqualTo("a".repeat(64));
        assertThat(kept.localPath()).isEqualTo("/tmp/existing.pdf");
        assertThat(kept.downloadedAt()).isEqualTo(NOW.minusSeconds(120));
        assertThat(kept.errorReason()).isNull();
        assertThat(mailMessageRepository.findById(preserved.id()).orElseThrow()
                .hasAttachments()).isTrue();
    }

    @Test
    void reconciliationFailureLeavesMarkUnsetAndRetriesOnNextSync() throws Exception {
        MailAccount account = saveConnectedAccount(
                "mail-sync-it-reconcile-retry", scope.id(), REFRESH_TOKEN);
        MailMessageRecord pending = saveStoredMessage(
                account, "old-retry", false, List.of());
        mailSyncStateRepository.save(new MailSyncState(
                account.id(), EARLIER, NOW.minusSeconds(3600), MailSyncResult.SUCCESS, 1));
        given(mailboxGateway.getMessage(ACCESS_TOKEN, "old-retry"))
                .willThrow(new MailboxGatewayException("temporary failure"));

        mockMvc.perform(post("/api/v1/mailbox/accounts/" + account.id() + "/sync")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isAccepted());

        Map<String, Object> failedRow = jdbcTemplate.queryForMap(
                "SELECT result, attachments_reconciled_at FROM mail_sync_state "
                        + "WHERE account_id = ?",
                account.id());
        assertThat(failedRow.get("result")).isEqualTo("SUCCESS");
        assertThat(failedRow.get("attachments_reconciled_at")).isNull();
        assertThat(mailMessageRepository.findById(pending.id()).orElseThrow()
                .hasAttachments()).isFalse();
        assertThat(mailMessageRepository.findAttachmentsByMessageId(pending.id())).isEmpty();

        org.mockito.Mockito.doReturn(new MailMessage(
                        "old-retry", "thread-old-retry", "Old subject",
                        "Old Sender <old@example.com>", List.of("to@example.com"),
                        EARLIER.minusSeconds(60), "old snippet", true, null,
                        List.of(new MailMessagePart(
                                "1.2", "application/pdf", "late.pdf", 12L,
                                "att-late", null))))
                .when(mailboxGateway).getMessage(ACCESS_TOKEN, "old-retry");

        mockMvc.perform(post("/api/v1/mailbox/accounts/" + account.id() + "/sync")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isAccepted());

        Map<String, Object> retriedRow = jdbcTemplate.queryForMap(
                "SELECT attachments_reconciled_at FROM mail_sync_state "
                        + "WHERE account_id = ?",
                account.id());
        assertThat(retriedRow.get("attachments_reconciled_at")).isNotNull();
        assertThat(mailMessageRepository.findById(pending.id()).orElseThrow()
                .hasAttachments()).isTrue();
        assertThat(mailMessageRepository.findAttachmentsByMessageId(pending.id()))
                .extracting(MailAttachmentRecord::partId)
                .containsExactly("1.2");
    }

    private MailMessageRecord saveStoredMessage(
            MailAccount account,
            String gmailMessageId,
            boolean hasAttachments,
            List<MailAttachmentRecord> attachments) {
        return mailMessageRepository.saveMessageWithAttachments(
                new MailMessageRecord(
                        null, account.id(), gmailMessageId, "thread-" + gmailMessageId,
                        "Old Sender <old@example.com>", List.of("to@example.com"),
                        "Old subject " + gmailMessageId, EARLIER.minusSeconds(60), EARLIER,
                        hasAttachments, "old snippet"),
                attachments);
    }

    private MailAccount saveConnectedAccount(String name, Long groupId, String plainToken) {
        return saveAccount(name, groupId, MailAccountStatus.CONNECTED,
                tokenCipher.encrypt(plainToken));
    }

    private MailAccount saveAccount(
            String name, Long groupId, MailAccountStatus status, String encryptedToken) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, groupId, status, encryptedToken,
                status == MailAccountStatus.CONNECTED ? NOW : null, null, null, NOW, 0));
    }

    private User saveUserWithRole(
            String email, UserStatus status, Long groupId, ModuleRole role) {
        User user = saveUser(email, status, groupId);
        Module mailboxModule = moduleRepository.findByCode("mailbox").orElseThrow();
        userModuleRoleRepository.save(new UserModuleRole(user.id(), mailboxModule.id(), role));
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
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-sync-it-%')");
        jdbcTemplate.update("DELETE FROM mail_sync_state WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-sync-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mail-sync-it-%'");
        jdbcTemplate.update("DELETE FROM shedlock WHERE name LIKE 'mail-sync-%'");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'mail-sync-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'mail-sync-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'mail-sync-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
