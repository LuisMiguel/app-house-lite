package com.apphouse.mailbox.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAccountUsagePort;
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
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = {
        "app.initial-admin-email=mailbox-init-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mailbox.google.redirect-uri=http://localhost:8080/api/v1/mailbox/oauth/callback",
        "app.mailbox.token-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.mailbox.oauth.state-ttl=10m"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
class MailboxApiIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final String GMAIL_READONLY =
            "https://www.googleapis.com/auth/gmail.readonly";
    private static final String FRONTEND_REDIRECT =
            "http://localhost:4200/mantenimiento/correo?result=";

    @MockitoBean
    private GoogleOAuthPort googleOAuthPort;

    @MockitoBean
    private MailAccountUsagePort mailAccountUsagePort;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MailAccountRepository mailAccountRepository;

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
    private Group child;
    private Group outside;
    private User admin;
    private User reader;
    private User noAccess;
    private User noRole;
    private User pending;
    private User outsideAdmin;
    private User rootAdmin;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        reset(googleOAuthPort, mailAccountUsagePort);
        cleanTestData();
        root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("mailbox-it-scope", root.id());
        child = saveGroup("mailbox-it-child", scope.id());
        outside = saveGroup("mailbox-it-outside", root.id());

        admin = saveUserWithRole(
                "mailbox-it-admin@example.com", UserStatus.APPROVED, scope.id(), ModuleRole.ADMIN);
        reader = saveUserWithRole(
                "mailbox-it-reader@example.com", UserStatus.APPROVED, scope.id(), ModuleRole.READER);
        noAccess = saveUserWithRole(
                "mailbox-it-noaccess@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.NO_ACCESS);
        noRole = saveUser("mailbox-it-norole@example.com", UserStatus.APPROVED, scope.id());
        pending = saveUserWithRole(
                "mailbox-it-pending@example.com", UserStatus.PENDING, scope.id(),
                ModuleRole.ADMIN);
        outsideAdmin = saveUserWithRole(
                "mailbox-it-outside-admin@example.com", UserStatus.APPROVED, outside.id(),
                ModuleRole.ADMIN);
        rootAdmin = saveUserWithRole(
                "mailbox-it-root-admin@example.com", UserStatus.APPROVED, root.id(),
                ModuleRole.ADMIN);

        given(googleOAuthPort.authorizationUrl(anyString(), anyString())).willAnswer(invocation ->
                "https://accounts.google.com/o/oauth2/v2/auth?prompt=select_account%20consent"
                        + "&login_hint=" + java.net.URLEncoder.encode(
                                invocation.getArgument(1), StandardCharsets.UTF_8)
                        + "&state=" + invocation.getArgument(0));
        given(mailAccountUsagePort.hasData(anyLong())).willReturn(false);
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void listWithoutSessionReturns401Uniform() throws Exception {
        mockMvc.perform(get("/api/v1/mailbox/accounts"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/mailbox/accounts"));
    }

    @Test
    void createGetListAndValidationWithoutSensitiveFields() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/v1/mailbox/accounts")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-created\","
                                + "\"email\":\"  Created@Example.com  \","
                                + "\"description\":\"  Team mailbox  \","
                                + "\"groupId\":" + child.id() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("mailbox-it-created"))
                .andExpect(jsonPath("$.email").value("created@example.com"))
                .andExpect(jsonPath("$.description").value("Team mailbox"))
                .andExpect(jsonPath("$.groupId").value(child.id()))
                .andExpect(jsonPath("$.status").value("PENDING_AUTH"))
                .andExpect(jsonPath("$.connectedAt").doesNotExist())
                .andExpect(jsonPath("$.lastErrorAt").doesNotExist())
                .andExpect(jsonPath("$.lastErrorMessage").doesNotExist())
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.refreshTokenEncrypted").doesNotExist())
                .andReturn();
        long id = ((Number) JsonPath.read(
                created.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + id).with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("mailbox-it-created"))
                .andExpect(jsonPath("$.email").value("created@example.com"))
                .andExpect(jsonPath("$.description").value("Team mailbox"))
                .andExpect(jsonPath("$.status").value("PENDING_AUTH"));

        mockMvc.perform(get("/api/v1/mailbox/accounts").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id))
                .andExpect(jsonPath("$.content[0].email").value("created@example.com"))
                .andExpect(jsonPath("$.content[0].description").value("Team mailbox"))
                .andExpect(jsonPath("$.content[0].refreshToken").doesNotExist())
                .andExpect(jsonPath("$.content[0].refreshTokenEncrypted").doesNotExist());

        expectCreateValidation("{\"email\":\"valid@example.com\",\"groupId\":" + child.id() + "}",
                "name", "REQUIRED");
        expectCreateValidation("{\"name\":\"  \",\"email\":\"valid@example.com\",\"groupId\":"
                + child.id() + "}", "name", "REQUIRED");
        expectCreateValidation("{\"name\":\"" + "x".repeat(121)
                + "\",\"email\":\"valid@example.com\",\"groupId\":" + child.id() + "}",
                "name", "SIZE");
        expectCreateValidation("{\"name\":\"mailbox-it-no-group\","
                + "\"email\":\"valid@example.com\"}", "groupId", "REQUIRED");
        expectCreateValidation("{\"name\":\"mailbox-it-no-email\",\"groupId\":"
                + child.id() + "}", "email", "REQUIRED");
        expectCreateValidation("{\"name\":\"mailbox-it-bad-email\","
                + "\"email\":\"not-an-email\",\"groupId\":" + child.id() + "}",
                "email", "PATTERN");
        expectCreateValidation("{\"name\":\"mailbox-it-long-email\","
                + "\"email\":\"" + "x".repeat(309) + "@example.com\",\"groupId\":"
                + child.id() + "}", "email", "SIZE");
        expectCreateValidation("{\"name\":\"mailbox-it-long-desc\","
                + "\"email\":\"longdesc@example.com\",\"description\":\""
                + "x".repeat(501) + "\",\"groupId\":" + child.id() + "}",
                "description", "SIZE");
    }

    @Test
    void createWithDuplicatedEmailReturns409CaseInsensitive() throws Exception {
        createAccount(admin.email(), "mailbox-it-duplicated-a", "dup@example.com", null,
                child.id());

        mockMvc.perform(post("/api/v1/mailbox/accounts")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-duplicated-b\","
                                + "\"email\":\"DUP@EXAMPLE.COM\",\"groupId\":"
                                + child.id() + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("MAIL_ACCOUNT_EMAIL_DUPLICATED"));
    }

    @Test
    void fullOAuthFlowConnectsEncryptsTokenAndAuditsWithoutSensitiveData() throws Exception {
        long id = createAccount(admin.email(), "mailbox-it-flow", child.id());
        MockHttpSession session = new MockHttpSession();
        String state = authorize(admin.email(), id, session);
        given(googleOAuthPort.exchangeAuthorizationCode("code-secret"))
                .willReturn(new OAuthTokens("access-secret", "refresh-secret-integration",
                        GMAIL_READONLY));
        given(googleOAuthPort.fetchProfileEmail("access-secret"))
                .willReturn("MAILBOX-IT-FLOW@EXAMPLE.COM");

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(session)
                        .param("state", state)
                        .param("code", "code-secret")
                        .param("next", "https://evil.example"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "CONNECTED&account=" + id));

        MvcResult accountResponse = mockMvc.perform(
                        get("/api/v1/mailbox/accounts/" + id).with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("mailbox-it-flow@example.com"))
                .andExpect(jsonPath("$.status").value("CONNECTED"))
                .andExpect(jsonPath("$.connectedAt").exists())
                .andExpect(jsonPath("$.lastErrorAt").doesNotExist())
                .andExpect(jsonPath("$.lastErrorMessage").doesNotExist())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.refreshTokenEncrypted").doesNotExist())
                .andReturn();
        assertThat(accountResponse.getResponse().getContentAsString())
                .doesNotContain("refresh-secret-integration")
                .doesNotContain("access-secret")
                .doesNotContain("code-secret");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT email, status, refresh_token_encrypted FROM mail_account WHERE id = ?",
                id);
        assertThat(row.get("email")).isEqualTo("mailbox-it-flow@example.com");
        assertThat(row.get("status")).isEqualTo("CONNECTED");
        String encrypted = (String) row.get("refresh_token_encrypted");
        assertThat(encrypted)
                .isNotBlank()
                .isNotEqualTo("refresh-secret-integration")
                .doesNotContain("refresh-secret-integration");
        assertThat(tokenCipher.decrypt(encrypted)).isEqualTo("refresh-secret-integration");

        List<Map<String, Object>> audits = jdbcTemplate.queryForList(
                "SELECT action, group_id, previous_value::text AS previous, "
                        + "new_value::text AS next FROM audit_log "
                        + "WHERE entity_type = 'MAIL_ACCOUNT' AND entity_id = ? ORDER BY id",
                id);
        assertThat(audits).extracting(rowMap -> rowMap.get("action"))
                .containsExactly("MAIL_ACCOUNT_CREATED", "MAIL_ACCOUNT_CONNECTED");
        assertThat(audits).extracting(rowMap -> rowMap.get("group_id"))
                .containsOnly(child.id());
        assertThat(audits.toString())
                .doesNotContain("refresh-secret-integration")
                .doesNotContain("code-secret")
                .doesNotContain("mailbox-it-flow@example.com");

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(session)
                        .param("state", state)
                        .param("code", "code-secret"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "ERROR&account="));
    }

    @Test
    void callbackDeniedLeavesAccountUnchangedAndAuditsUserDenied() throws Exception {
        long id = createAccount(admin.email(), "mailbox-it-denied", child.id());
        MockHttpSession session = new MockHttpSession();
        String state = authorize(admin.email(), id, session);

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(session)
                        .param("state", state)
                        .param("error", "access_denied"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "DENIED&account=" + id));

        assertAccountState(id, "PENDING_AUTH", "mailbox-it-denied@example.com", null, null);
        verify(googleOAuthPort, never()).exchangeAuthorizationCode(any());
        verify(googleOAuthPort, never()).fetchProfileEmail(any());
        Map<String, Object> audit = jdbcTemplate.queryForMap(
                "SELECT action, previous_value::text AS previous, new_value::text AS next "
                        + "FROM audit_log WHERE entity_type = 'MAIL_ACCOUNT' AND entity_id = ? "
                        + "AND action = 'MAIL_ACCOUNT_ERROR'",
                id);
        assertThat(String.valueOf(audit.get("next"))).contains("USER_DENIED");

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(session)
                        .param("state", state)
                        .param("error", "access_denied"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "ERROR&account="));
    }

    @Test
    void callbackInvalidStateIgnoresRequestParamsAndDoesNotTouchAccounts() throws Exception {
        long id = createAccount(admin.email(), "mailbox-it-invalid-state", child.id());
        String encryptedBefore = encryptedToken(id);

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(new MockHttpSession())
                        .param("state", "unknown-state")
                        .param("code", "code-x")
                        .param("account", "999")
                        .param("redirect", "https://evil.example"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "ERROR&account="));

        assertAccountState(id, "PENDING_AUTH", "mailbox-it-invalid-state@example.com", null, null);
        assertThat(encryptedToken(id)).isEqualTo(encryptedBefore);
        verify(googleOAuthPort, never()).exchangeAuthorizationCode(any());
        verify(googleOAuthPort, never()).fetchProfileEmail(any());
    }

    @Test
    void callbackEmailMismatchOnPendingAccountAuditsErrorAndDoesNotConnect() throws Exception {
        long id = createAccount(admin.email(), "mailbox-it-mismatch-pending", child.id());
        MockHttpSession session = new MockHttpSession();
        String state = authorize(admin.email(), id, session);
        given(googleOAuthPort.exchangeAuthorizationCode(anyString()))
                .willReturn(new OAuthTokens("access-mismatch-pending", "token-b",
                        GMAIL_READONLY));
        given(googleOAuthPort.fetchProfileEmail("access-mismatch-pending"))
                .willReturn("other@gmail.com");

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(session)
                        .param("state", state)
                        .param("code", "code-mismatch-pending"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "ERROR&account=" + id));

        assertAccountState(id, "PENDING_AUTH", "mailbox-it-mismatch-pending@example.com", null,
                "MAIL_ACCOUNT_EMAIL_MISMATCH");
        mockMvc.perform(get("/api/v1/mailbox/accounts/" + id).with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastErrorMessage")
                        .value("MAIL_ACCOUNT_EMAIL_MISMATCH"))
                .andExpect(jsonPath("$.lastErrorAt").exists());
        List<Map<String, Object>> audits = jdbcTemplate.queryForList(
                "SELECT action FROM audit_log WHERE entity_type = 'MAIL_ACCOUNT' "
                        + "AND entity_id = ? ORDER BY id", id);
        assertThat(audits).extracting(rowMap -> rowMap.get("action"))
                .containsExactly("MAIL_ACCOUNT_CREATED", "MAIL_ACCOUNT_ERROR");
    }

    @Test
    void callbackEmailMismatchOnReconnectPreservesConnectionData() throws Exception {
        long id = createAccount(admin.email(), "mailbox-it-mismatch", child.id());
        connectAccount(admin.email(), id, new MockHttpSession(),
                "mailbox-it-mismatch@example.com", "token-1");
        Map<String, Object> before = row(id);

        MockHttpSession session = new MockHttpSession();
        String state = authorize(admin.email(), id, session);
        given(googleOAuthPort.exchangeAuthorizationCode(anyString()))
                .willReturn(new OAuthTokens("access-mismatch", "token-2", GMAIL_READONLY));
        given(googleOAuthPort.fetchProfileEmail("access-mismatch"))
                .willReturn("other@gmail.com");

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(session)
                        .param("state", state)
                        .param("code", "code-mismatch"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "ERROR&account=" + id));

        Map<String, Object> after = row(id);
        assertThat(after.get("status")).isEqualTo("CONNECTED");
        assertThat(after.get("email")).isEqualTo("mailbox-it-mismatch@example.com");
        assertThat(after.get("refresh_token_encrypted"))
                .isEqualTo(before.get("refresh_token_encrypted"));
        assertThat(after.get("connected_at")).isEqualTo(before.get("connected_at"));
        assertThat(after.get("last_error_message")).isEqualTo("MAIL_ACCOUNT_EMAIL_MISMATCH");
        assertThat(after.get("last_error_at")).isNotNull();
        assertThat(tokenCipher.decrypt((String) after.get("refresh_token_encrypted")))
                .isEqualTo("token-1");
    }

    @Test
    void callbackRejectedTokenMovesToErrorAndAllowsReconnect() throws Exception {
        long id = createAccount(admin.email(), "mailbox-it-revoked", child.id());
        connectAccount(admin.email(), id, new MockHttpSession(),
                "mailbox-it-revoked@example.com", "token-1");
        String encryptedBefore = encryptedToken(id);

        MockHttpSession session = new MockHttpSession();
        String state = authorize(admin.email(), id, session);
        given(googleOAuthPort.exchangeAuthorizationCode(anyString()))
                .willThrow(new GoogleAuthRejectedException("invalid_grant"));

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(session)
                        .param("state", state)
                        .param("code", "code-rejected"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "ERROR&account=" + id));

        Map<String, Object> after = row(id);
        assertThat(after.get("status")).isEqualTo("ERROR");
        assertThat(after.get("email")).isEqualTo("mailbox-it-revoked@example.com");
        assertThat(after.get("refresh_token_encrypted")).isEqualTo(encryptedBefore);
        assertThat(after.get("connected_at")).isNotNull();
        assertThat(after.get("last_error_message"))
                .isEqualTo("MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED");
        assertThat(after.get("last_error_at")).isNotNull();

        MockHttpSession reconnectSession = new MockHttpSession();
        String reconnectState = authorize(admin.email(), id, reconnectSession);
        reset(googleOAuthPort);
        given(googleOAuthPort.exchangeAuthorizationCode(anyString()))
                .willReturn(new OAuthTokens("access-reconnect", "token-2", GMAIL_READONLY));
        given(googleOAuthPort.fetchProfileEmail("access-reconnect"))
                .willReturn("MAILBOX-IT-REVOKED@EXAMPLE.COM");

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(reconnectSession)
                        .param("state", reconnectState)
                        .param("code", "code-reconnect"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "CONNECTED&account=" + id));

        Map<String, Object> reconnected = row(id);
        assertThat(reconnected.get("status")).isEqualTo("CONNECTED");
        assertThat(reconnected.get("email")).isEqualTo("mailbox-it-revoked@example.com");
        assertThat(reconnected.get("last_error_at")).isNull();
        assertThat(reconnected.get("last_error_message")).isNull();
        assertThat(tokenCipher.decrypt((String) reconnected.get("refresh_token_encrypted")))
                .isEqualTo("token-2");
    }

    @Test
    void callbackGoogleErrorMovesAccountToError() throws Exception {
        long id = createAccount(admin.email(), "mailbox-it-google-error", child.id());
        MockHttpSession session = new MockHttpSession();
        String state = authorize(admin.email(), id, session);

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(session)
                        .param("state", state)
                        .param("error", "server_error"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "ERROR&account=" + id));

        assertAccountState(id, "ERROR", "mailbox-it-google-error@example.com", null,
                "MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR");
    }

    @Test
    void updateAccountValidatesTransitionsOptimisticLockAndInput() throws Exception {
        long id = createAccount(admin.email(), "mailbox-it-update", child.id());

        mockMvc.perform(put("/api/v1/mailbox/accounts/" + id)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-updated\","
                                + "\"email\":\"hacked@example.com\","
                                + "\"description\":\"  New description  \","
                                + "\"status\":\"DISABLED\",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("mailbox-it-updated"))
                .andExpect(jsonPath("$.email").value("mailbox-it-update@example.com"))
                .andExpect(jsonPath("$.description").value("New description"))
                .andExpect(jsonPath("$.status").value("DISABLED"))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/mailbox/accounts/" + id)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-updated\",\"status\":\"CONNECTED\","
                                + "\"version\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAIL_ACCOUNT_INVALID_STATE_TRANSITION"));

        long second = createAccount(admin.email(), "mailbox-it-update-2", child.id());
        mockMvc.perform(put("/api/v1/mailbox/accounts/" + second)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-updated-2\",\"status\":\"CONNECTED\","
                                + "\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAIL_ACCOUNT_INVALID_STATE_TRANSITION"));

        mockMvc.perform(put("/api/v1/mailbox/accounts/" + second)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-renamed-2\",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_AUTH"))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/mailbox/accounts/" + second)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-stale\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));

        mockMvc.perform(put("/api/v1/mailbox/accounts/" + second)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-renamed-2\","
                                + "\"description\":\"Temporary description\",\"version\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Temporary description"))
                .andExpect(jsonPath("$.version").value(2));

        mockMvc.perform(put("/api/v1/mailbox/accounts/" + second)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-renamed-2\",\"version\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").doesNotExist())
                .andExpect(jsonPath("$.email").value("mailbox-it-update-2@example.com"))
                .andExpect(jsonPath("$.version").value(3));

        mockMvc.perform(put("/api/v1/mailbox/accounts/999999")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-missing\",\"version\":0}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(put("/api/v1/mailbox/accounts/" + second)
                        .with(user(reader.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-reader\",\"version\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(put("/api/v1/mailbox/accounts/" + second)
                        .with(user(admin.email()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-no-csrf\",\"version\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));

        expectUpdateValidation("{\"name\":\"mailbox-it-x\"}", "version", "REQUIRED");
        expectUpdateValidation("{\"name\":\" \",\"version\":1}", "name", "REQUIRED");
        expectUpdateValidation("{\"name\":\"" + "x".repeat(121) + "\",\"version\":1}",
                "name", "SIZE");
        expectUpdateValidation("{\"name\":\"mailbox-it-x\",\"version\":-1}",
                "version", "SIZE");
        expectUpdateValidation("{\"name\":\"mailbox-it-x\",\"description\":\""
                + "x".repeat(501) + "\",\"version\":1}", "description", "SIZE");

        long connectedId = createAccount(admin.email(), "mailbox-it-reenable", child.id());
        connectAccount(admin.email(), connectedId, new MockHttpSession(),
                "mailbox-it-reenable@example.com", "token-re");
        mockMvc.perform(put("/api/v1/mailbox/accounts/" + connectedId)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-reenable\",\"status\":\"DISABLED\","
                                + "\"version\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2));
        mockMvc.perform(put("/api/v1/mailbox/accounts/" + connectedId)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-reenable\",\"status\":\"CONNECTED\","
                                + "\"version\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONNECTED"))
                .andExpect(jsonPath("$.version").value(3));
    }

    @Test
    void authorizeRejectsDisabledMissingAndUnauthorizedAccounts() throws Exception {
        long id = createAccount(admin.email(), "mailbox-it-auth-state", child.id());
        mockMvc.perform(put("/api/v1/mailbox/accounts/" + id)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-auth-state\",\"status\":\"DISABLED\","
                                + "\"version\":0}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/mailbox/accounts/" + id + "/authorize")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAIL_ACCOUNT_INVALID_STATE_TRANSITION"));

        mockMvc.perform(post("/api/v1/mailbox/accounts/999999/authorize")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        verify(googleOAuthPort, never()).authorizationUrl(anyString(), anyString());
    }

    @Test
    void authorizeUrlIncludesPromptAndEncodedLoginHint() throws Exception {
        String email = "user+tag@example.com";
        long id = createAccount(admin.email(), "mailbox-it-authorize-url", email, null,
                child.id());

        MvcResult result = mockMvc.perform(
                        post("/api/v1/mailbox/accounts/" + id + "/authorize")
                                .with(user(admin.email()))
                                .with(csrf()))
                .andExpect(status().isOk())
                .andReturn();
        String authorizationUrl = JsonPath.read(
                result.getResponse().getContentAsString(), "$.authorizationUrl");

        assertThat(queryParam(authorizationUrl, "prompt")).isEqualTo("select_account consent");
        assertThat(queryParam(authorizationUrl, "login_hint")).isEqualTo(email);
        assertThat(authorizationUrl).contains("login_hint=" + java.net.URLEncoder.encode(
                email, StandardCharsets.UTF_8));
        verify(googleOAuthPort).authorizationUrl(anyString(), org.mockito.ArgumentMatchers.eq(email));
    }

    @Test
    void rolesScopeAndCsrfAreEnforcedOnAllEndpoints() throws Exception {
        MailAccount scopeAccount = saveAccountDirect("mailbox-it-scope-account", scope.id());
        MailAccount childAccount = saveAccountDirect("mailbox-it-child-account", child.id());
        MailAccount outsideAccount = saveAccountDirect("mailbox-it-outside-account", outside.id());

        mockMvc.perform(get("/api/v1/mailbox/accounts").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(scopeAccount.id()))
                .andExpect(jsonPath("$.content[1].id").value(childAccount.id()));

        mockMvc.perform(get("/api/v1/mailbox/accounts?page=0&size=1")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(1));

        mockMvc.perform(get("/api/v1/mailbox/accounts?page=1&size=1")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(childAccount.id()));

        mockMvc.perform(get("/api/v1/mailbox/accounts?page=-1")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mailbox/accounts?size=0")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mailbox/accounts?size=101")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/mailbox/accounts").with(user(outsideAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(outsideAccount.id()));
        mockMvc.perform(get("/api/v1/mailbox/accounts").with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(get("/api/v1/mailbox/accounts").with(user(pending.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/mailbox/accounts").with(user(noAccess.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/mailbox/accounts").with(user(noRole.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/mailbox/accounts/" + scopeAccount.id())
                        .with(user(outsideAdmin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/mailbox/accounts/999999")
                        .with(user(reader.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/mailbox/accounts")
                        .with(user(reader.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-reader-create\","
                                + "\"email\":\"reader-create@example.com\",\"groupId\":"
                                + child.id() + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/v1/mailbox/accounts")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-outside-create\","
                                + "\"email\":\"outside-create@example.com\",\"groupId\":"
                                + outside.id() + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/mailbox/accounts")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-missing-group\","
                                + "\"email\":\"missing-group@example.com\",\"groupId\":999999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/mailbox/accounts")
                        .with(user(admin.email()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"mailbox-it-no-csrf-create\","
                                + "\"email\":\"no-csrf-create@example.com\",\"groupId\":"
                                + child.id() + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));

        mockMvc.perform(post("/api/v1/mailbox/accounts/" + scopeAccount.id() + "/authorize")
                        .with(user(reader.email()))
                        .with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(post("/api/v1/mailbox/accounts/" + scopeAccount.id() + "/authorize")
                        .with(user(outsideAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(post("/api/v1/mailbox/accounts/" + scopeAccount.id() + "/authorize")
                        .with(user(admin.email())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));

        mockMvc.perform(delete("/api/v1/mailbox/accounts/" + scopeAccount.id())
                        .with(user(reader.email()))
                        .with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/mailbox/accounts/" + scopeAccount.id())
                        .with(user(outsideAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/mailbox/accounts/" + scopeAccount.id())
                        .with(user(admin.email())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));
        mockMvc.perform(delete("/api/v1/mailbox/accounts/999999")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isNotFound());

        verify(googleOAuthPort, never()).revokeToken(anyString());
    }

    @Test
    void deleteRequiresNoDataRevokesTokenBestEffortAndAudits() throws Exception {
        long emptyId = createAccount(admin.email(), "mailbox-it-delete-empty", child.id());
        mockMvc.perform(delete("/api/v1/mailbox/accounts/" + emptyId)
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(mailAccountRepository.findById(emptyId)).isEmpty();
        verify(googleOAuthPort, never()).revokeToken(anyString());

        long withDataId = createAccount(admin.email(), "mailbox-it-delete-data", child.id());
        connectAccount(admin.email(), withDataId, new MockHttpSession(),
                "mailbox-it-delete-data@example.com", "delete-refresh-token");
        given(mailAccountUsagePort.hasData(withDataId)).willReturn(true);

        mockMvc.perform(delete("/api/v1/mailbox/accounts/" + withDataId)
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAIL_ACCOUNT_HAS_DATA"));
        assertThat(mailAccountRepository.findById(withDataId)).isPresent();
        verify(googleOAuthPort, never()).revokeToken("delete-refresh-token");

        given(mailAccountUsagePort.hasData(withDataId)).willReturn(false);
        mockMvc.perform(delete("/api/v1/mailbox/accounts/" + withDataId)
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(mailAccountRepository.findById(withDataId)).isEmpty();
        verify(googleOAuthPort).revokeToken("delete-refresh-token");

        long revokeFailsId = createAccount(admin.email(), "mailbox-it-delete-revoke-fail",
                child.id());
        connectAccount(admin.email(), revokeFailsId, new MockHttpSession(),
                "mailbox-it-delete-revoke-fail@example.com", "revoke-fail-token");
        doThrow(new IllegalStateException("google down"))
                .when(googleOAuthPort).revokeToken("revoke-fail-token");

        mockMvc.perform(delete("/api/v1/mailbox/accounts/" + revokeFailsId)
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(mailAccountRepository.findById(revokeFailsId)).isEmpty();

        List<Map<String, Object>> audits = jdbcTemplate.queryForList(
                "SELECT action FROM audit_log WHERE entity_type = 'MAIL_ACCOUNT' "
                        + "AND entity_id = ? ORDER BY id", revokeFailsId);
        assertThat(audits).extracting(rowMap -> rowMap.get("action"))
                .contains("MAIL_ACCOUNT_DELETED");
        List<String> allAuditValues = jdbcTemplate.queryForList(
                "SELECT coalesce(previous_value::text, '') || coalesce(new_value::text, '') "
                        + "FROM audit_log WHERE entity_type = 'MAIL_ACCOUNT'",
                String.class);
        assertThat(allAuditValues.toString())
                .doesNotContain("delete-refresh-token")
                .doesNotContain("revoke-fail-token");
    }

    @Test
    void openApiContractDocumentsMailboxEndpointsAndSchemasWithoutToken() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/accounts'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/accounts'].get.responses['200']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/accounts'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/accounts'].post.responses['201']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/accounts'].post.responses['409']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/accounts/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/accounts/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/accounts/{id}'].put.responses['409']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/accounts/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/accounts/{id}/authorize'].post")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/oauth/callback'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mailbox/oauth/callback'].get.responses['302']")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.MailAccountResponse").exists())
                .andExpect(jsonPath("$.components.schemas.MailAccountPageResponse").exists())
                .andExpect(jsonPath("$.components.schemas.CreateMailAccountRequest").exists())
                .andExpect(jsonPath("$.components.schemas.UpdateMailAccountRequest").exists())
                .andExpect(jsonPath("$.components.schemas.AuthorizationUrlResponse").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse").exists())
                .andExpect(jsonPath(
                        "$.components.schemas.CreateMailAccountRequest.properties.email").exists())
                .andExpect(jsonPath(
                        "$.components.schemas.CreateMailAccountRequest.properties.description")
                        .exists())
                .andExpect(jsonPath(
                        "$.components.schemas.UpdateMailAccountRequest.properties.description")
                        .exists())
                .andExpect(jsonPath(
                        "$.components.schemas.UpdateMailAccountRequest.properties.email")
                        .doesNotExist())
                .andExpect(jsonPath(
                        "$.components.schemas.MailAccountResponse.properties.email").exists())
                .andExpect(jsonPath(
                        "$.components.schemas.MailAccountResponse.properties.description").exists())
                .andExpect(jsonPath(
                        "$.components.schemas.MailAccountResponse.properties.refreshToken")
                        .doesNotExist())
                .andExpect(jsonPath(
                        "$.components.schemas.MailAccountResponse.properties.refreshTokenEncrypted")
                        .doesNotExist());
    }

    private void expectCreateValidation(String body, String field, String code) throws Exception {
        mockMvc.perform(post("/api/v1/mailbox/accounts")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field))
                .andExpect(jsonPath("$.fieldErrors[0].code").value(code));
    }

    private void expectUpdateValidation(String body, String field, String code) throws Exception {
        mockMvc.perform(put("/api/v1/mailbox/accounts/1")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field))
                .andExpect(jsonPath("$.fieldErrors[0].code").value(code));
    }

    private long createAccount(String actorEmail, String name, Long groupId) throws Exception {
        return createAccount(actorEmail, name, defaultEmail(name), null, groupId);
    }

    private long createAccount(
            String actorEmail, String name, String email, String description, Long groupId)
            throws Exception {
        String descriptionField = description == null
                ? ""
                : ",\"description\":\"" + description + "\"";
        MvcResult result = mockMvc.perform(post("/api/v1/mailbox/accounts")
                        .with(user(actorEmail))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"email\":\"" + email + "\""
                                + descriptionField + ",\"groupId\":" + groupId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(
                result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private static String defaultEmail(String name) {
        return name + "@example.com";
    }

    private String authorize(String actorEmail, long id, MockHttpSession session)
            throws Exception {
        MvcResult result = mockMvc.perform(
                        post("/api/v1/mailbox/accounts/" + id + "/authorize")
                                .with(user(actorEmail))
                                .with(csrf())
                                .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorizationUrl").isString())
                .andReturn();
        String authorizationUrl = JsonPath.read(
                result.getResponse().getContentAsString(), "$.authorizationUrl");
        return queryParam(authorizationUrl, "state");
    }

    private void connectAccount(
            String actorEmail, long id, MockHttpSession session, String email, String refreshToken)
            throws Exception {
        String state = authorize(actorEmail, id, session);
        given(googleOAuthPort.exchangeAuthorizationCode(anyString()))
                .willReturn(new OAuthTokens("access-connect", refreshToken, GMAIL_READONLY));
        given(googleOAuthPort.fetchProfileEmail("access-connect")).willReturn(email);

        mockMvc.perform(get("/api/v1/mailbox/oauth/callback")
                        .session(session)
                        .param("state", state)
                        .param("code", "code-connect"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        FRONTEND_REDIRECT + "CONNECTED&account=" + id));
    }

    private void assertAccountState(
            long id, String status, String email, String token, String lastError)
            throws Exception {
        Map<String, Object> row = row(id);
        assertThat(row.get("status")).isEqualTo(status);
        assertThat(row.get("email")).isEqualTo(email);
        assertThat(row.get("refresh_token_encrypted")).isEqualTo(token);
        assertThat(row.get("last_error_message")).isEqualTo(lastError);
    }

    private Map<String, Object> row(long id) {
        return jdbcTemplate.queryForMap(
                "SELECT email, status, refresh_token_encrypted, connected_at, last_error_at, "
                        + "last_error_message FROM mail_account WHERE id = ?", id);
    }

    private String encryptedToken(long id) {
        return jdbcTemplate.queryForObject(
                "SELECT refresh_token_encrypted FROM mail_account WHERE id = ?", String.class, id);
    }

    private static String queryParam(String url, String name) {
        String rawQuery = URI.create(url).getRawQuery();
        for (String pair : rawQuery.split("&")) {
            String[] parts = pair.split("=", 2);
            if (URLDecoder.decode(parts[0], StandardCharsets.UTF_8).equals(name)) {
                return parts.length > 1
                        ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                        : "";
            }
        }
        throw new IllegalArgumentException("Missing query parameter " + name);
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

    private MailAccount saveAccountDirect(String name, Long groupId) {
        return mailAccountRepository.save(new MailAccount(
                null, name, defaultEmail(name), null, groupId, MailAccountStatus.PENDING_AUTH,
                null, null, null, null, NOW, 0));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mailbox-it-%'");
        jdbcTemplate.update(
                "DELETE FROM audit_log WHERE entity_type = 'MAIL_ACCOUNT'");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'mailbox-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'mailbox-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'mailbox-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
