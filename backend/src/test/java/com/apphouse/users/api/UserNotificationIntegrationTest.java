package com.apphouse.users.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.apphouse.auth.domain.model.AuthAccessDeniedException;
import com.apphouse.auth.domain.model.ClientRequestInfo;
import com.apphouse.auth.domain.model.GoogleIdentity;
import com.apphouse.auth.domain.port.in.GoogleAuthenticationUseCase;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.support.FakeSmtpServer;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "app.initial-admin-email=notify-init-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
@AutoConfigureMockMvc
class UserNotificationIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final FakeSmtpServer SMTP = startSmtp();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserModuleRoleRepository userModuleRoleRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private ModuleRepository moduleRepository;

    @Autowired
    private GoogleAuthenticationUseCase googleAuthenticationUseCase;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group root;
    private User admin;

    @DynamicPropertySource
    static void mailProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", () -> "127.0.0.1");
        registry.add("spring.mail.port", SMTP::port);
        registry.add("spring.mail.username", () -> "");
        registry.add("spring.mail.password", () -> "");
        registry.add("spring.mail.properties.mail.smtp.auth", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.enable", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.connectiontimeout", () -> "2000");
        registry.add("spring.mail.properties.mail.smtp.timeout", () -> "2000");
        registry.add("spring.mail.properties.mail.smtp.writetimeout", () -> "2000");
    }

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        clean();
        SMTP.clear();
        root = groupRepository.findRoot().orElseThrow();
        admin = saveUser("notify-it-admin@example.com", UserStatus.APPROVED, root.id());
        assignUsersAdmin(admin);
    }

    @AfterEach
    void tearDown() {
        clean();
    }

    @AfterAll
    static void closeSmtp() {
        SMTP.close();
    }

    @Test
    void approvingUserSendsWelcomeEmail() throws Exception {
        User pending = saveUser("notify-it-pending@example.com", UserStatus.PENDING, null);

        mockMvc.perform(post("/api/v1/users/" + pending.id() + "/approve")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + root.id() + "}"))
                .andExpect(status().isOk());

        List<FakeSmtpServer.Message> messages = SMTP.awaitMessages(1, 5000);
        assertThat(messages).hasSize(1);
        FakeSmtpServer.Message message = messages.get(0);
        assertThat(message.from()).isEqualTo("no-reply@apphouse.local");
        assertThat(message.recipients()).containsExactly("notify-it-pending@example.com");
        assertThat(message.subject()).contains("aprobado");
        assertThat(message.body()).contains("Test").contains("forma parte");
        assertThat(userRepository.findById(pending.id()).orElseThrow().status())
                .isEqualTo(UserStatus.APPROVED);
    }

    @Test
    void reopeningUserSendsPendingNoticeToRootAdmins() throws Exception {
        User rejected = saveUser("notify-it-rejected@example.com", UserStatus.REJECTED, null);

        mockMvc.perform(post("/api/v1/users/" + rejected.id() + "/reopen")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());

        List<FakeSmtpServer.Message> messages = SMTP.awaitMessages(1, 5000);
        assertThat(messages).hasSize(1);
        FakeSmtpServer.Message message = messages.get(0);
        assertThat(message.from()).isEqualTo("no-reply@apphouse.local");
        assertThat(message.recipients()).contains(admin.email());
        assertThat(message.subject()).contains("pendiente");
        assertThat(message.body())
                .contains("notify-it-rejected@example.com")
                .contains("Test User");
    }

    @Test
    void newPendingLoginSendsPendingNoticeToRootAdmins() throws Exception {
        GoogleIdentity identity = new GoogleIdentity(
                "notify-it-new@gmail.com", "Ada", "Lovelace", true, "sub-new");

        assertThatThrownBy(() -> googleAuthenticationUseCase.login(
                        identity, new ClientRequestInfo("203.0.113.9", "TestAgent/1.0")))
                .isInstanceOf(AuthAccessDeniedException.class);

        List<FakeSmtpServer.Message> messages = SMTP.awaitMessages(1, 5000);
        assertThat(messages).hasSize(1);
        FakeSmtpServer.Message message = messages.get(0);
        assertThat(message.recipients()).contains(admin.email());
        assertThat(message.subject()).contains("pendiente");
        assertThat(message.body())
                .contains("notify-it-new@gmail.com")
                .contains("Ada Lovelace");
        assertThat(userRepository.findByEmail("notify-it-new@gmail.com"))
                .get()
                .extracting(User::status)
                .isEqualTo(UserStatus.PENDING);
    }

    private void assignUsersAdmin(User user) {
        Module usersModule = moduleRepository.findByCode("users").orElseThrow();
        userModuleRoleRepository.save(
                new UserModuleRole(user.id(), usersModule.id(), ModuleRole.ADMIN));
    }

    private User saveUser(String email, UserStatus status, Long groupId) {
        return userRepository.save(new User(
                null,
                email,
                "Test",
                "User",
                status,
                groupId,
                NOW,
                status == UserStatus.APPROVED ? NOW : null,
                null));
    }

    private void clean() {
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'notify-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'notify-it-%'");
    }

    private static FakeSmtpServer startSmtp() {
        try {
            return new FakeSmtpServer();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
