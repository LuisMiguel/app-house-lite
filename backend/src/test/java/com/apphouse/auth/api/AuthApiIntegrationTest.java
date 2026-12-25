package com.apphouse.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.apphouse.auth.infrastructure.security.OAuth2LoginSuccessHandler;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserRepository;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.HashMap;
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
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.test.web.support.WebTestUtils;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "app.initial-admin-email=admin@test.local")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class AuthApiIntegrationTest extends PostgresTestSupport {

    private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant APPROVED_AT = Instant.parse("2026-01-02T00:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OAuth2LoginSuccessHandler successHandler;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private ServletContext servletContext;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        // `with(csrf())` sustituye el repositorio CSRF del CsrfFilter compartido por uno de sesión;
        // se restaura el repositorio cookie real del backend para el resto de peticiones.
        WebTestUtils.setCsrfTokenRepository(
                new MockHttpServletRequest(servletContext, "GET", "/api/v1/ping"),
                CookieCsrfTokenRepository.withHttpOnlyFalse());
        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.update(
                "DELETE FROM user_module_role WHERE user_id IN "
                        + "(SELECT id FROM app_user WHERE email LIKE 'auth-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'auth-it-%'");
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void meWithoutSessionReturns401Uniform() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/auth/me"))
                .andExpect(content().string(not(containsString("gmail.com"))));
    }

    @Test
    void approvedGoogleLoginCreatesSessionAndMeReturnsUserWithGroup() throws Exception {
        Long rootGroupId = groupRepository.findRoot().orElseThrow().id();
        saveUser("auth-it-approved@gmail.com", UserStatus.APPROVED, rootGroupId);

        LoginResult login = simulateLogin(claims(
                "auth-it-approved@gmail.com", true, "Ada", "Lovelace"));

        assertThat(login.response().getStatus()).isEqualTo(302);
        assertThat(login.response().getRedirectedUrl()).isEqualTo("/");
        assertThat(login.session()).isNotNull();

        mockMvc.perform(get("/api/v1/auth/me").session(login.session()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.email").value("auth-it-approved@gmail.com"))
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(jsonPath("$.lastName").value("Lovelace"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.group.id").value(rootGroupId))
                .andExpect(jsonPath("$.group.name").value("Root"))
                .andExpect(jsonPath("$.group.version").value(0));
    }

    @Test
    void newGoogleUserIsPersistedPendingAndRejectedWith403Uniform() throws Exception {
        String email = "auth-it-new@gmail.com";

        LoginResult login = simulateLogin(claims(email, true, "Grace", "Hopper"));

        assertThat(login.response().getStatus()).isEqualTo(403);
        assertThat(login.response().getContentType()).contains(MediaType.APPLICATION_JSON_VALUE);
        String body = login.response().getContentAsString();
        assertThat(body).contains("\"code\":\"FORBIDDEN\"");
        assertThat(body).contains("\"message\":\"Acceso denegado\"");
        assertThat(body).doesNotContain(email);
        assertThat(body).doesNotContain("USER_PENDING");
        assertThat(login.session()).isNotNull();
        assertThat(login.session().isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        User persisted = userRepository.findByEmail(email).orElseThrow();
        assertThat(persisted.status()).isEqualTo(UserStatus.PENDING);
        assertThat(persisted.firstName()).isEqualTo("Grace");
        assertThat(persisted.lastName()).isEqualTo("Hopper");
        assertThat(persisted.groupId()).isNull();
        assertThat(persisted.createdAt()).isNotNull();
        assertThat(persisted.approvedAt()).isNull();
        assertThat(persisted.version()).isZero();
    }

    @Test
    void unverifiedEmailIsRejectedWith403AndDoesNotCreateUser() throws Exception {
        String email = "auth-it-unverified@gmail.com";

        LoginResult login = simulateLogin(claims(email, false, "Alan", "Turing"));

        assertThat(login.response().getStatus()).isEqualTo(403);
        assertThat(login.response().getContentAsString()).contains("FORBIDDEN");
        assertThat(login.response().getContentAsString()).doesNotContain("EMAIL_NOT_VERIFIED");
        assertThat(userRepository.findByEmail(email)).isEmpty();
    }

    @Test
    void meReturns401UniformWhenUserIsNoLongerApproved() throws Exception {
        String email = "auth-it-disabled@gmail.com";
        Long rootGroupId = groupRepository.findRoot().orElseThrow().id();
        User approved = saveUser(email, UserStatus.APPROVED, rootGroupId);
        LoginResult login = simulateLogin(claims(email, true, "Ada", "Lovelace"));
        assertThat(login.response().getStatus()).isEqualTo(302);
        User refreshed = userRepository.findById(approved.id()).orElseThrow();
        assertThat(refreshed.lastAccessAt()).isNotNull();

        userRepository.save(new User(
                refreshed.id(), refreshed.email(), refreshed.firstName(), refreshed.lastName(),
                UserStatus.DISABLED, refreshed.groupId(), refreshed.createdAt(),
                refreshed.approvedAt(), refreshed.lastAccessAt(), refreshed.version()));

        mockMvc.perform(get("/api/v1/auth/me").session(login.session()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/auth/me"))
                .andExpect(content().string(not(containsString("DISABLED"))));
    }

    @Test
    void logoutWithCsrfReturns204InvalidatesSessionAndClearsCookie() throws Exception {
        String email = "auth-it-logout@gmail.com";
        Long rootGroupId = groupRepository.findRoot().orElseThrow().id();
        saveUser(email, UserStatus.APPROVED, rootGroupId);
        LoginResult login = simulateLogin(claims(email, true, "Ada", "Lovelace"));
        MockHttpSession session = login.session();
        assertThat(session).isNotNull();

        mockMvc.perform(post("/api/v1/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("JSESSIONID", 0));

        assertThat(session.isInvalid()).isTrue();
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void logoutWithoutCsrfReturns403UniformAndKeepsSession() throws Exception {
        String email = "auth-it-csrf@gmail.com";
        Long rootGroupId = groupRepository.findRoot().orElseThrow().id();
        saveUser(email, UserStatus.APPROVED, rootGroupId);
        LoginResult login = simulateLogin(claims(email, true, "Ada", "Lovelace"));
        MockHttpSession session = login.session();

        mockMvc.perform(post("/api/v1/auth/logout").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Acceso denegado"))
                .andExpect(jsonPath("$.details").isEmpty());

        assertThat(session.isInvalid()).isFalse();
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void logoutWithRealCsrfCookieAndPlainHeaderWithoutSessionReturns401Uniform() throws Exception {
        Cookie csrfCookie = fetchCsrfCookie();

        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(csrfCookie)
                        .header("X-XSRF-TOKEN", csrfCookie.getValue()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/auth/logout"))
                .andExpect(content().string(not(containsString(csrfCookie.getValue()))));
    }

    @Test
    void logoutWithRealCsrfCookieAndPlainHeaderInvalidatesApprovedSession() throws Exception {
        String email = "auth-it-logout-real@gmail.com";
        Long rootGroupId = groupRepository.findRoot().orElseThrow().id();
        saveUser(email, UserStatus.APPROVED, rootGroupId);
        LoginResult login = simulateLogin(claims(email, true, "Ada", "Lovelace"));
        MockHttpSession session = login.session();
        assertThat(session).isNotNull();
        Cookie csrfCookie = fetchCsrfCookie(session);

        mockMvc.perform(post("/api/v1/auth/logout")
                        .session(session)
                        .cookie(csrfCookie)
                        .header("X-XSRF-TOKEN", csrfCookie.getValue()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("JSESSIONID", 0));

        assertThat(session.isInvalid()).isTrue();
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"));
    }

    @Test
    void logoutWithRealCsrfCookieButWrongHeaderValueReturns403AndKeepsSession() throws Exception {
        String email = "auth-it-csrf-wrong@gmail.com";
        Long rootGroupId = groupRepository.findRoot().orElseThrow().id();
        saveUser(email, UserStatus.APPROVED, rootGroupId);
        LoginResult login = simulateLogin(claims(email, true, "Ada", "Lovelace"));
        MockHttpSession session = login.session();
        Cookie csrfCookie = fetchCsrfCookie(session);

        mockMvc.perform(post("/api/v1/auth/logout")
                        .session(session)
                        .cookie(csrfCookie)
                        .header("X-XSRF-TOKEN", csrfCookie.getValue() + "-invalido"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Acceso denegado"))
                .andExpect(jsonPath("$.details").isEmpty());

        assertThat(session.isInvalid()).isFalse();
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void logoutWithRealCsrfCookieButNoHeaderReturns403AndKeepsSession() throws Exception {
        String email = "auth-it-csrf-noheader@gmail.com";
        Long rootGroupId = groupRepository.findRoot().orElseThrow().id();
        saveUser(email, UserStatus.APPROVED, rootGroupId);
        LoginResult login = simulateLogin(claims(email, true, "Ada", "Lovelace"));
        MockHttpSession session = login.session();
        Cookie csrfCookie = fetchCsrfCookie(session);

        mockMvc.perform(post("/api/v1/auth/logout").session(session).cookie(csrfCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Acceso denegado"))
                .andExpect(jsonPath("$.details").isEmpty());

        assertThat(session.isInvalid()).isFalse();
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void oauthAuthorizationEndpointRedirectsToGoogleWithoutOutboundCall() throws Exception {
        mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrlPattern("https://accounts.google.com/**"))
                .andExpect(header().string("Location", containsString("client_id=test-google-client-id")))
                .andExpect(header().string("Location",
                        containsString("redirect_uri=http://localhost/login/oauth2/code/google")));
    }

    @Test
    void oauthCallbackFailureReturns401Uniform() throws Exception {
        mockMvc.perform(get("/login/oauth2/code/google"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void openApiInLocalProfileDocumentsAuthEndpointsSchemeAndErrors() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.sessionCookie.type").value("apiKey"))
                .andExpect(jsonPath("$.components.securitySchemes.sessionCookie.in").value("cookie"))
                .andExpect(jsonPath("$.components.securitySchemes.sessionCookie.name").value("JSESSIONID"))
                .andExpect(jsonPath("$.paths['/oauth2/authorization/google'].get.responses['302']").exists())
                .andExpect(jsonPath("$.paths['/oauth2/authorization/google'].get.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/login/oauth2/code/google'].get.responses['302']").exists())
                .andExpect(jsonPath("$.paths['/login/oauth2/code/google'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/login/oauth2/code/google'].get.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/me'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/me'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/me'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/me'].get.responses['403']")
                        .doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/auth/me'].get.security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post.security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.status.type").value("integer"))
                .andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.code").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.message").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.details").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.fieldErrors").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.timestamp").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.path").exists())
                .andExpect(jsonPath("$.components.schemas.FieldErrorDetail.properties.field").exists())
                .andExpect(jsonPath("$.components.schemas.FieldErrorDetail.properties.code").exists())
                .andExpect(jsonPath("$.components.schemas.FieldErrorDetail.properties.message").exists())
                .andExpect(jsonPath("$.components.schemas.MeResponse.properties.version").exists())
                .andExpect(jsonPath("$.components.schemas.GroupResponse.properties.version").exists());
    }

    private Cookie fetchCsrfCookie() throws Exception {
        return fetchCsrfCookie(null);
    }

    private Cookie fetchCsrfCookie(MockHttpSession session) throws Exception {
        var request = get("/api/v1/ping");
        if (session != null) {
            request.session(session);
        }
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getValue()).isNotBlank();
        return cookie;
    }

    private User saveUser(String email, UserStatus status, Long groupId) {
        return userRepository.save(new User(
                null,
                email,
                "Ada",
                "Lovelace",
                status,
                groupId,
                CREATED_AT,
                status == UserStatus.APPROVED ? APPROVED_AT : null,
                null));
    }

    private static Map<String, Object> claims(
            String email, boolean verified, String firstName, String lastName) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "sub-" + email);
        claims.put("email", email);
        claims.put("email_verified", verified);
        if (firstName != null) {
            claims.put("given_name", firstName);
        }
        if (lastName != null) {
            claims.put("family_name", lastName);
        }
        return claims;
    }

    private LoginResult simulateLogin(Map<String, Object> claims) throws Exception {
        OidcIdToken idToken = new OidcIdToken(
                "id-token",
                Instant.parse("2026-12-21T09:00:00Z"),
                Instant.parse("2026-12-21T10:00:00Z"),
                claims);
        DefaultOidcUser oidcUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("ROLE_USER")), idToken);
        OAuth2AuthenticationToken authentication = new OAuth2AuthenticationToken(
                oidcUser, oidcUser.getAuthorities(), "google");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login/oauth2/code/google");
        MockHttpSession session = (MockHttpSession) request.getSession(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        successHandler.onAuthenticationSuccess(request, response, authentication);
        SecurityContextHolder.clearContext();
        return new LoginResult(response, session);
    }

    private record LoginResult(MockHttpServletResponse response, MockHttpSession session) {
    }
}
