package com.apphouse.mailfilters.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunAsyncExecutor;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.mailfilters.support.IdempotentExampleProcessor;
import com.apphouse.mailfilters.support.IdempotentExampleProcessorConfiguration;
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
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "app.initial-admin-email=mf-exec-reject-it-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mail-filters.min-periodicity-minutes=5",
        "app.mail-filters.execution.poll-cron=-"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(IdempotentExampleProcessorConfiguration.class)
class MailFilterExecutionRejectionIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    @MockitoBean
    private MailFilterRunAsyncExecutor mailFilterRunAsyncExecutor;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private ModuleRepository moduleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserModuleRoleRepository userModuleRoleRepository;

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private MailFilterRepository mailFilterRepository;

    @Autowired
    private MailFilterRunRepository mailFilterRunRepository;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group scope;
    private User admin;
    private MailFilter filter;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        willThrow(new TaskRejectedException("mail filter executor queue full"))
                .given(mailFilterRunAsyncExecutor)
                .execute(any(Runnable.class));

        Group root = groupRepository.findRoot().orElseThrow();
        scope = groupRepository.save(new Group(
                null, "mf-exec-reject-it-scope", "desc", root.id(), NOW));
        admin = saveAdmin("mf-exec-reject-it-admin@example.com");
        MailAccount account = mailAccountRepository.save(new MailAccount(
                null,
                "mf-exec-reject-it-account",
                "mf-exec-reject-it-account@example.com",
                null,
                scope.id(),
                MailAccountStatus.CONNECTED,
                null,
                NOW,
                null,
                null,
                NOW,
                0));
        filter = mailFilterRepository.save(MailFilter.create(
                        account.id(),
                        "mf-exec-reject-it-filter",
                        null,
                        new MailFilterCriteria(
                                null,
                                new TextCriterion(MatchMode.CONTAINS, "Factura"),
                                null,
                                null,
                                null),
                        IdempotentExampleProcessor.CODE,
                        5,
                        NOW)
                .activate());
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void rejectedExecutorReturnsInternalErrorPersistsFailedRunAndReleasesLock()
            throws Exception {
        mockMvc.perform(post("/api/v1/mail-filters/" + filter.id() + "/run")
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));

        List<MailFilterRun> firstRuns =
                mailFilterRunRepository.findRuns(filter.id(), 0, 20).content();
        assertThat(firstRuns).hasSize(1);
        MailFilterRun rejected = firstRuns.get(0);
        assertThat(rejected.trigger()).isEqualTo(MailFilterRunTrigger.MANUAL);
        assertThat(rejected.actorId()).isEqualTo(admin.id());
        assertThat(rejected.finishedAt()).isNotNull();
        assertThat(rejected.result()).isEqualTo(MailFilterRunResult.FAILED);
        assertThat(rejected.processedCount()).isZero();
        assertThat(rejected.errorCount()).isZero();

        mockMvc.perform(post("/api/v1/mail-filters/" + filter.id() + "/reprocess")
                        .param("all", "true")
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));

        List<MailFilterRun> runs =
                mailFilterRunRepository.findRuns(filter.id(), 0, 20).content();
        assertThat(runs).hasSize(2);
        assertThat(runs).allSatisfy(run -> {
            assertThat(run.result()).isEqualTo(MailFilterRunResult.FAILED);
            assertThat(run.finishedAt()).isNotNull();
        });
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE entity_type = 'MAIL_FILTER' "
                        + "AND entity_id = ?",
                Integer.class,
                filter.id())).isZero();
    }

    private User saveAdmin(String email) {
        User user = userRepository.save(new User(
                null, email, "Test", "User", UserStatus.APPROVED, scope.id(), NOW, NOW, null));
        Module mailFilters = moduleRepository.findByCode("mail-filters").orElseThrow();
        userModuleRoleRepository.save(
                new UserModuleRole(user.id(), mailFilters.id(), ModuleRole.ADMIN));
        return user;
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM mail_filter_execution WHERE filter_id IN "
                + "(SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-exec-reject-it-%'))");
        jdbcTemplate.update("DELETE FROM mail_filter_run WHERE filter_id IN "
                + "(SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-exec-reject-it-%'))");
        jdbcTemplate.update("DELETE FROM audit_log WHERE entity_type = 'MAIL_FILTER' "
                + "AND entity_id IN (SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-exec-reject-it-%'))");
        jdbcTemplate.update("DELETE FROM shedlock WHERE name LIKE 'mail-filter-run-%'");
        jdbcTemplate.update("DELETE FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-exec-reject-it-%')");
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-exec-reject-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mf-exec-reject-it-%'");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'mf-exec-reject-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'mf-exec-reject-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group "
                    + "WHERE name LIKE 'mf-exec-reject-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
