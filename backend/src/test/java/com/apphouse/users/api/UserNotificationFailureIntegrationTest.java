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
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "app.initial-admin-email=notify-fail-init@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class UserNotificationFailureIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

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

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        clean();
        root = groupRepository.findRoot().orElseThrow();
        admin = saveUser("notify-fail-it-admin@example.com", UserStatus.APPROVED, root.id());
        Module usersModule = moduleRepository.findByCode("users").orElseThrow();
        userModuleRoleRepository.save(
                new UserModuleRole(admin.id(), usersModule.id(), ModuleRole.ADMIN));
    }

    @AfterEach
    void tearDown() {
        clean();
    }

    @Test
    void approvalPersistsAndReturns200WhenSmtpIsDownAndLogsFailure(CapturedOutput output)
            throws Exception {
        User pending = saveUser("notify-fail-it-pending@example.com", UserStatus.PENDING, null);

        mockMvc.perform(post("/api/v1/users/" + pending.id() + "/approve")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + root.id() + "}"))
                .andExpect(status().isOk());

        assertThat(userRepository.findById(pending.id()).orElseThrow().status())
                .isEqualTo(UserStatus.APPROVED);
        assertThat(output.getOut())
                .contains("Mail notification failed")
                .contains("type=approval");
    }

    @Test
    void newPendingLoginPersistsPendingAndLogsFailureWhenSmtpIsDown(CapturedOutput output) {
        GoogleIdentity identity = new GoogleIdentity(
                "notify-fail-it-new@gmail.com", "Ada", "Lovelace", true, "sub-fail");

        assertThatThrownBy(() -> googleAuthenticationUseCase.login(
                        identity, new ClientRequestInfo("203.0.113.9", "TestAgent/1.0")))
                .isInstanceOf(AuthAccessDeniedException.class);

        assertThat(userRepository.findByEmail("notify-fail-it-new@gmail.com"))
                .get()
                .extracting(User::status)
                .isEqualTo(UserStatus.PENDING);
        assertThat(output.getOut())
                .contains("Mail notification failed")
                .contains("type=pending");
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
                + "(SELECT id FROM app_user WHERE email LIKE 'notify-fail-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'notify-fail-it-%'");
    }
}
