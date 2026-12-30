package com.apphouse.mailfilters.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.model.MailboxGatewayException;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterExecution;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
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
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "app.initial-admin-email=mf-exec-it-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mail-filters.min-periodicity-minutes=5",
        "app.mail-filters.execution.poll-cron=-",
        "app.mail-filters.execution.max-attempts=3",
        "app.mail-filters.execution.retry-base-delay=5m",
        "app.mail-filters.execution.retry-max-delay=30m"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(IdempotentExampleProcessorConfiguration.class)
class MailFilterExecutionApiIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final String REFRESH_TOKEN = "mf-exec-it-refresh";
    private static final String ACCESS_TOKEN = "mf-exec-it-access";
    private static final String GMAIL_READONLY =
            "https://www.googleapis.com/auth/gmail.readonly";
    private static final Path BASE_DIR = createBaseDir();

    @DynamicPropertySource
    static void attachmentProperties(DynamicPropertyRegistry registry) {
        registry.add("app.mailbox.attachments.base-dir", BASE_DIR::toString);
    }

    @MockitoBean
    private GoogleOAuthPort googleOAuthPort;

    @MockitoBean
    private MailboxGateway mailboxGateway;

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
    private MailMessageRepository mailMessageRepository;

    @Autowired
    private MailAttachmentRepository mailAttachmentRepository;

    @Autowired
    private MailFilterRepository mailFilterRepository;

    @Autowired
    private MailFilterRunRepository mailFilterRunRepository;

    @Autowired
    private MailFilterExecutionRepository mailFilterExecutionRepository;

    @Autowired
    private IdempotentExampleProcessor exampleProcessor;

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
        exampleProcessor.reset();
        reset(googleOAuthPort, mailboxGateway);
        given(googleOAuthPort.refreshAccessToken(REFRESH_TOKEN))
                .willReturn(new OAuthTokens(ACCESS_TOKEN, null, GMAIL_READONLY));

        Group root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("mf-exec-it-scope", root.id());
        outside = saveGroup("mf-exec-it-outside", root.id());
        admin = saveUserWithRole(
                "mf-exec-it-admin@example.com", UserStatus.APPROVED, scope.id(), ModuleRole.ADMIN);
        reader = saveUserWithRole(
                "mf-exec-it-reader@example.com", UserStatus.APPROVED, scope.id(), ModuleRole.READER);
        noAccess = saveUserWithRole(
                "mf-exec-it-noaccess@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.NO_ACCESS);
        noRole = saveUser("mf-exec-it-norole@example.com", UserStatus.APPROVED, scope.id());
        pending = saveUserWithRole(
                "mf-exec-it-pending@example.com", UserStatus.PENDING, scope.id(), ModuleRole.ADMIN);
        outsideAdmin = saveUserWithRole(
                "mf-exec-it-outside@example.com", UserStatus.APPROVED, outside.id(),
                ModuleRole.ADMIN);
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
        clearBaseDir();
    }

    @Test
    void manualRunProcessesMatchMarksSummaryAndDoesNotRepeatProcessedPair() throws Exception {
        MailAccount account = saveAccount("mf-exec-it-run-account", scope.id(),
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilter(account, "mf-exec-it-run-filter", "Factura");
        MailMessageRecord message = saveMessage(
                account, "g-run-1", "sender@example.com", "Factura run",
                Instant.parse("2026-12-26T09:00:00Z"), List.of());

        MvcResult response = mockMvc.perform(post(runUrl(filter.id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.filterId").value(filter.id()))
                .andExpect(jsonPath("$.trigger").value("MANUAL"))
                .andExpect(jsonPath("$.actorId").value(admin.id()))
                .andExpect(jsonPath("$.processedCount").value(0))
                .andExpect(jsonPath("$.errorCount").value(0))
                .andExpect(jsonPath("$.finishedAt").value(nullValue()))
                .andExpect(jsonPath("$.result").value(nullValue()))
                .andReturn();
        long runId = readId(response);

        MailFilterRun finished = awaitRunCompleted(filter.id(), runId);
        assertThat(finished.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(finished.processedCount()).isEqualTo(1);
        assertThat(finished.errorCount()).isZero();
        assertThat(finished.actorId()).isEqualTo(admin.id());
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(filter.id(), message.id())).isEqualTo(1);

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content[0].filterId").value(filter.id()))
                .andExpect(jsonPath("$.content[0].messageId").value(message.id()))
                .andExpect(jsonPath("$.content[0].status").value("PROCESSED"))
                .andExpect(jsonPath("$.content[0].attempts").value(1))
                .andExpect(jsonPath("$.content[0].lastError").value(nullValue()))
                .andExpect(jsonPath("$.content[0].nextAttemptAt").value(nullValue()))
                .andExpect(jsonPath("$.content[0].processedAt").exists())
                .andExpect(jsonPath("$.content[0].subject").value("Factura run"))
                .andExpect(jsonPath("$.content[0].sender").value("sender@example.com"))
                .andExpect(jsonPath("$.content[0].receivedAt")
                        .value("2026-12-26T09:00:00Z"))
                .andExpect(jsonPath("$.content[0].attachments").doesNotExist())
                .andExpect(jsonPath("$.content[0].body").doesNotExist());

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/runs")
                        .param("page", "0")
                        .param("size", "1")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(runId))
                .andExpect(jsonPath("$.content[0].trigger").value("MANUAL"))
                .andExpect(jsonPath("$.content[0].actorId").value(admin.id()))
                .andExpect(jsonPath("$.content[0].finishedAt").exists())
                .andExpect(jsonPath("$.content[0].result").value("SUCCESS"))
                .andExpect(jsonPath("$.content[0].processedCount").value(1))
                .andExpect(jsonPath("$.content[0].errorCount").value(0));

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/summary")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastRunAt").value(finished.startedAt().toString()))
                .andExpect(jsonPath("$.running").value(false))
                .andExpect(jsonPath("$.pending").value(0))
                .andExpect(jsonPath("$.processed").value(1))
                .andExpect(jsonPath("$.error").value(0))
                .andExpect(jsonPath("$.failed").value(0));

        long secondRunId = readId(mockMvc.perform(post(runUrl(filter.id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        MailFilterRun secondRun = awaitRunCompleted(filter.id(), secondRunId);
        assertThat(secondRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(secondRun.processedCount()).isZero();
        assertThat(secondRun.errorCount()).isZero();
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(filter.id(), message.id())).isEqualTo(1);
        assertThat(mailFilterExecutionRepository.find(filter.id(), message.id()))
                .get().extracting(MailFilterExecution::attempts).isEqualTo(1);
        verifyNoInteractions(mailboxGateway);
    }

    @Test
    void retryableFailureBecomesErrorWithBackoffAndSuccessfulRetryMarksProcessed()
            throws Exception {
        MailAccount account = saveAccount("mf-exec-it-retry-account", scope.id(),
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilter(account, "mf-exec-it-retry-filter", "Factura");
        MailMessageRecord message = saveMessage(
                account, "g-retry-1", "sender@example.com", "Factura reintento",
                Instant.parse("2026-12-26T09:00:00Z"), List.of());
        exampleProcessor.failTimes(filter.id(), message.id(), 1, "RETRY_LATER");

        long firstRunId = readId(mockMvc.perform(post(runUrl(filter.id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        MailFilterRun firstRun = awaitRunCompleted(filter.id(), firstRunId);
        assertThat(firstRun.result()).isEqualTo(MailFilterRunResult.FAILED);
        assertThat(firstRun.processedCount()).isEqualTo(1);
        assertThat(firstRun.errorCount()).isEqualTo(1);

        MailFilterExecution failed = mailFilterExecutionRepository.find(filter.id(), message.id())
                .orElseThrow();
        assertThat(failed.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(failed.attempts()).isEqualTo(1);
        assertThat(failed.lastError()).isEqualTo("RETRY_LATER");
        assertThat(failed.lastAttemptAt()).isNotNull();
        assertThat(failed.nextAttemptAt()).isNotNull();
        assertThat(failed.processedAt()).isNull();
        assertThat(Duration.between(failed.lastAttemptAt(), failed.nextAttemptAt()))
                .isBetween(Duration.ofMinutes(4).plusSeconds(50),
                        Duration.ofMinutes(5).plusSeconds(10));
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(1);

        long notDueRunId = readId(mockMvc.perform(post(runUrl(filter.id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        MailFilterRun notDueRun = awaitRunCompleted(filter.id(), notDueRunId);
        assertThat(notDueRun.processedCount()).isZero();
        assertThat(notDueRun.errorCount()).isZero();
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(1);
        assertThat(mailFilterExecutionRepository.find(filter.id(), message.id()))
                .map(MailFilterExecution::attempts).contains(1);

        forceDue(filter.id(), message.id());
        long retryRunId = readId(mockMvc.perform(post(runUrl(filter.id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        MailFilterRun retryRun = awaitRunCompleted(filter.id(), retryRunId);
        assertThat(retryRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(retryRun.processedCount()).isEqualTo(1);
        assertThat(retryRun.errorCount()).isZero();

        MailFilterExecution processed = mailFilterExecutionRepository
                .find(filter.id(), message.id()).orElseThrow();
        assertThat(processed.status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(processed.attempts()).isEqualTo(2);
        assertThat(processed.lastError()).isNull();
        assertThat(processed.nextAttemptAt()).isNull();
        assertThat(processed.processedAt()).isNotNull();
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(2);
        assertThat(exampleProcessor.sideEffects(filter.id(), message.id())).isEqualTo(1);

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/summary")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed").value(1))
                .andExpect(jsonPath("$.error").value(0))
                .andExpect(jsonPath("$.failed").value(0));
    }

    @Test
    void exhaustedRetriesBecomeFailedWithoutAutomaticRetry() throws Exception {
        MailAccount account = saveAccount("mf-exec-it-failed-account", scope.id(),
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilter(account, "mf-exec-it-failed-filter", "Factura");
        MailMessageRecord message = saveMessage(
                account, "g-failed-1", "sender@example.com", "Factura fallida",
                Instant.parse("2026-12-26T09:00:00Z"), List.of());
        exampleProcessor.failTimes(filter.id(), message.id(), 3, "ALWAYS_FAILS");

        runAndAwait(filter);
        MailFilterExecution first = mailFilterExecutionRepository.find(filter.id(), message.id())
                .orElseThrow();
        assertThat(first.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(first.attempts()).isEqualTo(1);
        assertThat(Duration.between(first.lastAttemptAt(), first.nextAttemptAt()))
                .isBetween(Duration.ofMinutes(4).plusSeconds(50),
                        Duration.ofMinutes(5).plusSeconds(10));

        forceDue(filter.id(), message.id());
        runAndAwait(filter);
        MailFilterExecution second = mailFilterExecutionRepository.find(filter.id(), message.id())
                .orElseThrow();
        assertThat(second.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(second.attempts()).isEqualTo(2);
        assertThat(second.lastError()).isEqualTo("ALWAYS_FAILS");
        assertThat(Duration.between(second.lastAttemptAt(), second.nextAttemptAt()))
                .isBetween(Duration.ofMinutes(9).plusSeconds(50),
                        Duration.ofMinutes(10).plusSeconds(10));

        forceDue(filter.id(), message.id());
        MailFilterRun failedRun = runAndAwait(filter);
        assertThat(failedRun.result()).isEqualTo(MailFilterRunResult.FAILED);
        MailFilterExecution failed = mailFilterExecutionRepository.find(filter.id(), message.id())
                .orElseThrow();
        assertThat(failed.status()).isEqualTo(MailFilterExecutionStatus.FAILED);
        assertThat(failed.attempts()).isEqualTo(3);
        assertThat(failed.lastError()).isEqualTo("ALWAYS_FAILS");
        assertThat(failed.nextAttemptAt()).isNull();
        assertThat(failed.processedAt()).isNull();
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(3);

        MailFilterRun afterFailedRun = runAndAwait(filter);
        assertThat(afterFailedRun.processedCount()).isZero();
        assertThat(afterFailedRun.errorCount()).isZero();
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(3);
        assertThat(mailFilterExecutionRepository.find(filter.id(), message.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.FAILED);

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/summary")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.failed").value(1))
                .andExpect(jsonPath("$.error").value(0))
                .andExpect(jsonPath("$.processed").value(0));
    }

    @Test
    void multipleFiltersAndMessagesAreIsolatedAndIdempotent() throws Exception {
        MailAccount account = saveAccount("mf-exec-it-multi-account", scope.id(),
                MailAccountStatus.CONNECTED);
        MailFilter filterA = saveActiveFilter(account, "mf-exec-it-multi-a", "Factura");
        MailFilter filterB = saveActiveFilter(account, "mf-exec-it-multi-b", "Factura");
        MailMessageRecord messageOne = saveMessage(
                account, "g-multi-1", "sender@example.com", "Factura uno",
                Instant.parse("2026-12-26T09:00:00Z"), List.of());
        MailMessageRecord messageTwo = saveMessage(
                account, "g-multi-2", "sender@example.com", "Factura dos",
                Instant.parse("2026-12-26T09:05:00Z"), List.of());
        exampleProcessor.failTimes(filterA.id(), messageOne.id(), 1, "ONE_FAIL");

        MailFilterRun runA = runAndAwait(filterA);
        assertThat(runA.result()).isEqualTo(MailFilterRunResult.PARTIAL);
        assertThat(runA.processedCount()).isEqualTo(2);
        assertThat(runA.errorCount()).isEqualTo(1);
        assertThat(mailFilterExecutionRepository.find(filterA.id(), messageOne.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(mailFilterExecutionRepository.find(filterA.id(), messageTwo.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(exampleProcessor.calls(filterA.id(), messageOne.id())).isEqualTo(1);
        assertThat(exampleProcessor.calls(filterA.id(), messageTwo.id())).isEqualTo(1);

        MailFilterRun runB = runAndAwait(filterB);
        assertThat(runB.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(runB.processedCount()).isEqualTo(2);
        assertThat(runB.errorCount()).isZero();
        assertThat(mailFilterExecutionRepository.find(filterB.id(), messageOne.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(mailFilterExecutionRepository.find(filterB.id(), messageTwo.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(exampleProcessor.sideEffects(filterA.id(), messageTwo.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(filterB.id(), messageOne.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(filterB.id(), messageTwo.id())).isEqualTo(1);
        assertThat(mailFilterExecutionRepository.find(filterA.id(), messageOne.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.ERROR);
    }

    @Test
    void reprocessGlobalAndByMessageRespectsScopeIsIdempotentAndAudits() throws Exception {
        MailAccount account = saveAccount("mf-exec-it-reprocess-account", scope.id(),
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilter(account, "mf-exec-it-reprocess", "Factura");
        MailMessageRecord processed = saveMessage(
                account, "g-reprocess-1", "sender@example.com", "Factura uno",
                Instant.parse("2026-12-26T09:00:00Z"), List.of());
        MailMessageRecord retryable = saveMessage(
                account, "g-reprocess-2", "sender@example.com", "Factura dos",
                Instant.parse("2026-12-26T09:01:00Z"), List.of());
        MailMessageRecord failed = saveMessage(
                account, "g-reprocess-3", "sender@example.com", "Factura tres",
                Instant.parse("2026-12-26T09:02:00Z"), List.of());
        exampleProcessor.failTimes(filter.id(), retryable.id(), 1, "SECOND_FAIL");
        mailFilterExecutionRepository.save(MailFilterExecution.pending(
                        filter.id(), failed.id(), NOW.minusSeconds(3600))
                .failed(NOW.minusSeconds(3000), 3, "PREVIOUS_FAILURE", null));

        MailFilterRun initialRun = runAndAwait(filter);
        assertThat(initialRun.processedCount()).isEqualTo(2);
        assertThat(initialRun.errorCount()).isEqualTo(1);
        assertThat(mailFilterExecutionRepository.find(filter.id(), processed.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(mailFilterExecutionRepository.find(filter.id(), retryable.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(mailFilterExecutionRepository.find(filter.id(), failed.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.FAILED);
        assertThat(exampleProcessor.calls(filter.id(), processed.id())).isEqualTo(1);
        assertThat(exampleProcessor.calls(filter.id(), retryable.id())).isEqualTo(1);
        assertThat(exampleProcessor.calls(filter.id(), failed.id())).isZero();

        long reprocessRunId = readId(mockMvc.perform(post(reprocessUrl(filter.id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.trigger").value("MANUAL"))
                .andReturn());
        MailFilterRun reprocessRun = awaitRunCompleted(filter.id(), reprocessRunId);
        assertThat(reprocessRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(reprocessRun.processedCount()).isEqualTo(2);
        assertThat(reprocessRun.errorCount()).isZero();
        assertThat(exampleProcessor.calls(filter.id(), processed.id())).isEqualTo(1);
        assertThat(exampleProcessor.calls(filter.id(), retryable.id())).isEqualTo(2);
        assertThat(exampleProcessor.calls(filter.id(), failed.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(filter.id(), processed.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(filter.id(), retryable.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(filter.id(), failed.id())).isEqualTo(1);
        assertThat(mailFilterExecutionRepository.find(filter.id(), retryable.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.PROCESSED);

        long allRunId = readId(mockMvc.perform(post(reprocessUrl(filter.id()))
                        .param("all", "true")
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        MailFilterRun allRun = awaitRunCompleted(filter.id(), allRunId);
        assertThat(allRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(allRun.processedCount()).isEqualTo(3);
        assertThat(allRun.errorCount()).isZero();
        assertThat(exampleProcessor.calls(filter.id(), processed.id())).isEqualTo(2);
        assertThat(exampleProcessor.calls(filter.id(), retryable.id())).isEqualTo(3);
        assertThat(exampleProcessor.calls(filter.id(), failed.id())).isEqualTo(2);
        assertThat(exampleProcessor.sideEffects(filter.id(), processed.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(filter.id(), retryable.id())).isEqualTo(1);
        assertThat(exampleProcessor.sideEffects(filter.id(), failed.id())).isEqualTo(1);

        long singleRunId = readId(mockMvc.perform(post(
                        "/api/v1/mail-filters/" + filter.id()
                                + "/executions/" + processed.id() + "/reprocess")
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        MailFilterRun singleRun = awaitRunCompleted(filter.id(), singleRunId);
        assertThat(singleRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(singleRun.processedCount()).isEqualTo(1);
        assertThat(singleRun.errorCount()).isZero();
        assertThat(exampleProcessor.calls(filter.id(), processed.id())).isEqualTo(3);
        assertThat(exampleProcessor.calls(filter.id(), retryable.id())).isEqualTo(3);
        assertThat(exampleProcessor.calls(filter.id(), failed.id())).isEqualTo(2);
        assertThat(exampleProcessor.sideEffects(filter.id(), processed.id())).isEqualTo(1);

        mockMvc.perform(post("/api/v1/mail-filters/" + filter.id()
                        + "/executions/999999/reprocess")
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        MailFilter emptyFilter = saveActiveFilter(
                account, "mf-exec-it-reprocess-empty", "SIN_COINCIDENCIAS");
        long emptyRunId = readId(mockMvc.perform(post(reprocessUrl(emptyFilter.id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        MailFilterRun emptyRun = awaitRunCompleted(emptyFilter.id(), emptyRunId);
        assertThat(emptyRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(emptyRun.processedCount()).isZero();
        assertThat(emptyRun.errorCount()).isZero();

        List<Map<String, Object>> audits = jdbcTemplate.queryForList(
                "SELECT actor_id, entity_type, entity_id, group_id, previous_value, "
                        + "new_value::text AS next_value FROM audit_log "
                        + "WHERE action = 'MAIL_FILTER_REPROCESSED' AND entity_id = ? "
                        + "ORDER BY id",
                filter.id());
        assertThat(audits).hasSize(3);
        assertThat(number(audits.get(0).get("actor_id"))).isEqualTo(admin.id());
        assertThat(audits.get(0).get("entity_type")).isEqualTo("MAIL_FILTER");
        assertThat(number(audits.get(0).get("entity_id"))).isEqualTo(filter.id());
        assertThat(number(audits.get(0).get("group_id"))).isEqualTo(scope.id());
        assertThat(audits.get(0).get("previous_value")).isNull();
        assertThat((String) audits.get(0).get("next_value"))
                .contains("\"scope\": \"FAILED\"")
                .contains("\"affected\": 2")
                .contains("\"runId\": " + reprocessRunId);
        assertThat((String) audits.get(1).get("next_value"))
                .contains("\"scope\": \"ALL\"")
                .contains("\"affected\": 3")
                .contains("\"runId\": " + allRunId);
        assertThat((String) audits.get(2).get("next_value"))
                .contains("\"scope\": \"SINGLE\"")
                .contains("\"messageId\": " + processed.id())
                .contains("\"affected\": 1")
                .contains("\"runId\": " + singleRunId);
    }

    @Test
    void attachmentsAreDownloadedBeforeProcessingAndFailuresBecomeRetryable()
            throws Exception {
        MailAccount account = saveAccount("mf-exec-it-attachment-account", scope.id(),
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilter(account, "mf-exec-it-attachment-filter", "Factura");
        MailMessageRecord pendingMessage = saveMessage(
                account, "g-att-pending", "sender@example.com", "Factura pendiente",
                Instant.parse("2026-12-26T09:00:00Z"),
                List.of(attachment("1.2", "pending.pdf", "application/pdf",
                        MailAttachmentStatus.NOT_DOWNLOADED)));
        MailMessageRecord purgedMessage = saveMessage(
                account, "g-att-purged", "sender@example.com", "Factura purgada",
                Instant.parse("2026-12-26T09:01:00Z"),
                List.of(attachment("1.3", "purged.pdf", "application/pdf",
                        MailAttachmentStatus.PURGED)));
        MailMessageRecord failingMessage = saveMessage(
                account, "g-att-fail", "sender@example.com", "Factura fallo descarga",
                Instant.parse("2026-12-26T09:02:00Z"),
                List.of(attachment("1.4", "fail.pdf", "application/pdf",
                        MailAttachmentStatus.NOT_DOWNLOADED)));

        byte[] pendingBytes = bytes("PENDING-ATTACHMENT-BYTES-023");
        byte[] purgedBytes = bytes("PURGED-ATTACHMENT-BYTES-023");
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-att-pending", "1.2"))
                .willReturn(new MailAttachment("pending.pdf", "application/pdf", pendingBytes));
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-att-purged", "1.3"))
                .willReturn(new MailAttachment("purged.pdf", "application/pdf", purgedBytes));
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-att-fail", "1.4"))
                .willThrow(new MailboxGatewayException("TOPSECRET-GATEWAY-023"));

        MailFilterRun run = runAndAwait(filter);
        assertThat(run.result()).isEqualTo(MailFilterRunResult.PARTIAL);
        assertThat(run.processedCount()).isEqualTo(3);
        assertThat(run.errorCount()).isEqualTo(1);

        verify(mailboxGateway, times(1))
                .downloadAttachment(ACCESS_TOKEN, "g-att-pending", "1.2");
        verify(mailboxGateway, times(1))
                .downloadAttachment(ACCESS_TOKEN, "g-att-purged", "1.3");
        verify(mailboxGateway, times(1))
                .downloadAttachment(ACCESS_TOKEN, "g-att-fail", "1.4");
        verify(mailboxGateway, times(3))
                .downloadAttachment(eq(ACCESS_TOKEN), anyString(), anyString());

        assertThat(mailFilterExecutionRepository.find(filter.id(), pendingMessage.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(mailFilterExecutionRepository.find(filter.id(), purgedMessage.id()))
                .get().extracting(MailFilterExecution::status)
                .isEqualTo(MailFilterExecutionStatus.PROCESSED);
        MailFilterExecution failedExecution = mailFilterExecutionRepository
                .find(filter.id(), failingMessage.id()).orElseThrow();
        assertThat(failedExecution.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(failedExecution.attempts()).isEqualTo(1);
        assertThat(failedExecution.lastError()).isEqualTo("ATTACHMENT_DOWNLOAD_FAILED");
        assertThat(failedExecution.nextAttemptAt()).isNotNull();

        MailAttachmentRecord downloadedPending = attachmentsOf(pendingMessage).get(0);
        assertThat(downloadedPending.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(attachmentsOf(purgedMessage).get(0).status())
                .isEqualTo(MailAttachmentStatus.DOWNLOADED);
        MailAttachmentRecord failedAttachment = attachmentsOf(failingMessage).get(0);
        assertThat(failedAttachment.status()).isEqualTo(MailAttachmentStatus.ERROR);
        assertThat(failedAttachment.errorReason()).isEqualTo("GMAIL_DOWNLOAD_FAILED");

        List<MailProcessingContext> pendingContexts =
                exampleProcessor.contextsFor(filter.id(), pendingMessage.id());
        assertThat(pendingContexts).hasSize(1);
        assertThat(pendingContexts.get(0).attachments()).singleElement().satisfies(attachment -> {
            assertThat(attachment.filename()).isEqualTo("pending.pdf");
            assertThat(attachment.mimeType()).isEqualTo("application/pdf");
            assertThat(attachment.content()).isEqualTo(pendingBytes);
        });
        List<MailProcessingContext> purgedContexts =
                exampleProcessor.contextsFor(filter.id(), purgedMessage.id());
        assertThat(purgedContexts).hasSize(1);
        assertThat(purgedContexts.get(0).attachments()).singleElement().satisfies(attachment -> {
            assertThat(attachment.filename()).isEqualTo("purged.pdf");
            assertThat(attachment.content()).isEqualTo(purgedBytes);
        });
        assertThat(exampleProcessor.calls(filter.id(), failingMessage.id())).isZero();
    }

    @Test
    void runInProgressRejectsSecondRequestWithConflictUntilProcessorFinishes()
            throws Exception {
        MailAccount account = saveAccount("mf-exec-it-busy-account", scope.id(),
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilter(account, "mf-exec-it-busy-filter", "Factura");
        MailMessageRecord message = saveMessage(
                account, "g-busy-1", "sender@example.com", "Factura en curso",
                Instant.parse("2026-12-26T09:00:00Z"), List.of());
        IdempotentExampleProcessor.Block block =
                exampleProcessor.blockNext(filter.id(), message.id());

        MvcResult started = mockMvc.perform(post(runUrl(filter.id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn();
        long runId = readId(started);
        try {
            assertThat(block.awaitEntered(5, TimeUnit.SECONDS)).isTrue();

            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/summary")
                            .with(user(reader.email())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.running").value(true))
                    .andExpect(jsonPath("$.pending").value(1))
                    .andExpect(jsonPath("$.processed").value(0));
            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/runs")
                            .with(user(reader.email())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].id").value(runId))
                    .andExpect(jsonPath("$.content[0].finishedAt").value(nullValue()))
                    .andExpect(jsonPath("$.content[0].result").value(nullValue()));

            mockMvc.perform(post(runUrl(filter.id()))
                            .with(user(admin.email())).with(csrf()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("FILTER_RUN_IN_PROGRESS"));
            mockMvc.perform(post(reprocessUrl(filter.id()))
                            .with(user(admin.email())).with(csrf()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("FILTER_RUN_IN_PROGRESS"));
        } finally {
            block.release();
        }

        MailFilterRun finished = awaitRunCompleted(filter.id(), runId);
        assertThat(finished.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(finished.processedCount()).isEqualTo(1);
        assertThat(finished.errorCount()).isZero();
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(1);

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/summary")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.running").value(false))
                .andExpect(jsonPath("$.pending").value(0))
                .andExpect(jsonPath("$.processed").value(1));

        MailFilterRun nextRun = runAndAwait(filter);
        assertThat(nextRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(nextRun.processedCount()).isZero();
        assertThat(exampleProcessor.calls(filter.id(), message.id())).isEqualTo(1);
    }

    @Test
    void auditsManualAndReprocessActionsAndNeverLogsMailOrAttachmentContent()
            throws Exception {
        String subjectMarker = "TOPSECRET-SUBJECT-023";
        String senderMarker = "topsecret-sender-023@example.com";
        String snippetMarker = "TOPSECRET-SNIPPET-023";
        String filenameMarker = "TOPSECRET-ADJUNTO-023.pdf";
        String contentMarker = "TOPSECRET-ATTACHMENT-CONTENT-023";
        String exceptionMarker = "TOPSECRET-PROCESSOR-MESSAGE-023";

        MailAccount account = saveAccount("mf-exec-it-logs-account", scope.id(),
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilter(account, "mf-exec-it-logs-filter", subjectMarker);
        MailMessageRecord message = saveMessage(
                account, "g-logs-1", senderMarker, subjectMarker + " Factura",
                Instant.parse("2026-12-26T09:00:00Z"),
                List.of(attachment("1.2", filenameMarker, "application/pdf",
                        MailAttachmentStatus.NOT_DOWNLOADED)),
                snippetMarker);
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, "g-logs-1", "1.2"))
                .willReturn(new MailAttachment(filenameMarker, "application/pdf",
                        bytes(contentMarker)));
        exampleProcessor.enqueueException(
                filter.id(), message.id(),
                new IllegalStateException(exceptionMarker));

        Logger logger = (Logger) LoggerFactory.getLogger("com.apphouse");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            MailFilterRun failedRun = runAndAwait(filter);
            assertThat(failedRun.result()).isEqualTo(MailFilterRunResult.FAILED);
            MailFilterExecution failed = mailFilterExecutionRepository
                    .find(filter.id(), message.id()).orElseThrow();
            assertThat(failed.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
            assertThat(failed.lastError()).isEqualTo("PROCESSOR_EXCEPTION");

            long reprocessRunId = readId(mockMvc.perform(post(reprocessUrl(filter.id()))
                            .with(user(admin.email())).with(csrf()))
                    .andExpect(status().isAccepted())
                    .andReturn());
            MailFilterRun reprocessed = awaitRunCompleted(filter.id(), reprocessRunId);
            assertThat(reprocessed.result()).isEqualTo(MailFilterRunResult.SUCCESS);
            assertThat(mailFilterExecutionRepository.find(filter.id(), message.id()))
                    .get().extracting(MailFilterExecution::status)
                    .isEqualTo(MailFilterExecutionStatus.PROCESSED);

            assertThat(appender.list).isNotEmpty();
            for (ILoggingEvent event : appender.list) {
                String formatted = event.getFormattedMessage();
                assertNoMarker(formatted, subjectMarker, senderMarker, snippetMarker,
                        filenameMarker, contentMarker, exceptionMarker);
                IThrowableProxy throwable = event.getThrowableProxy();
                if (throwable != null) {
                    assertNoMarker(throwable.getMessage(), subjectMarker, senderMarker,
                            snippetMarker, filenameMarker, contentMarker, exceptionMarker);
                }
            }
            assertThat(appender.list).anySatisfy(event ->
                    assertThat(event.getFormattedMessage()).contains("runId="));

            List<Map<String, Object>> audits = jdbcTemplate.queryForList(
                    "SELECT actor_id, action, entity_type, entity_id, group_id, "
                            + "previous_value, new_value::text AS next_value FROM audit_log "
                            + "WHERE entity_type = 'MAIL_FILTER' AND entity_id = ? "
                            + "ORDER BY id",
                    filter.id());
            assertThat(audits).hasSize(2);
            assertThat(audits.get(0).get("action")).isEqualTo("MAIL_FILTER_RUN_MANUAL");
            assertThat(number(audits.get(0).get("actor_id"))).isEqualTo(admin.id());
            assertThat(audits.get(0).get("entity_type")).isEqualTo("MAIL_FILTER");
            assertThat(number(audits.get(0).get("entity_id"))).isEqualTo(filter.id());
            assertThat(number(audits.get(0).get("group_id"))).isEqualTo(scope.id());
            assertThat(audits.get(0).get("previous_value")).isNull();
            String manualValue = (String) audits.get(0).get("next_value");
            assertThat(manualValue)
                    .contains("\"trigger\": \"MANUAL\"")
                    .contains("\"runId\":")
                    .contains("\"startedAt\":");
            assertNoMarker(manualValue, subjectMarker, senderMarker, snippetMarker,
                    filenameMarker, contentMarker, exceptionMarker);
            assertThat(audits.get(1).get("action")).isEqualTo("MAIL_FILTER_REPROCESSED");
            assertThat(number(audits.get(1).get("actor_id"))).isEqualTo(admin.id());
            assertThat(number(audits.get(1).get("group_id"))).isEqualTo(scope.id());
            String reprocessValue = (String) audits.get(1).get("next_value");
            assertThat(reprocessValue)
                    .contains("\"scope\": \"FAILED\"")
                    .contains("\"runId\": " + reprocessRunId);
            assertNoMarker(reprocessValue, subjectMarker, senderMarker, snippetMarker,
                    filenameMarker, contentMarker, exceptionMarker);
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void rolesScopeAndCsrfAreEnforcedAndStatusValidationUsesValidationError()
            throws Exception {
        MailAccount account = saveAccount("mf-exec-it-roles-account", scope.id(),
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilter(account, "mf-exec-it-roles-filter", "Factura");
        MailMessageRecord message = saveMessage(
                account, "g-roles-1", "sender@example.com", "Factura roles",
                Instant.parse("2026-12-26T09:00:00Z"), List.of());
        mailFilterExecutionRepository.save(MailFilterExecution.pending(
                        filter.id(), message.id(), NOW.minusSeconds(120))
                .processed(NOW.minusSeconds(60), 1));
        mailFilterRunRepository.finishRun(mailFilterRunRepository.startRun(
                        MailFilterRun.start(filter.id(), MailFilterRunTrigger.MANUAL,
                                admin.id(), NOW.minusSeconds(120)))
                .finish(NOW.minusSeconds(60), 1, 0));

        List<String> getUrls = List.of(
                "/api/v1/mail-filters/" + filter.id() + "/executions",
                "/api/v1/mail-filters/" + filter.id() + "/runs",
                "/api/v1/mail-filters/" + filter.id() + "/summary");
        for (String url : getUrls) {
            mockMvc.perform(get(url))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
            mockMvc.perform(get(url).with(user(pending.email())))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
            for (User denied : List.of(noRole, noAccess, outsideAdmin)) {
                mockMvc.perform(get(url).with(user(denied.email())))
                        .andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
            }
            mockMvc.perform(get(url).with(user(reader.email())))
                    .andExpect(status().isOk());
            mockMvc.perform(get(url).with(user(admin.email())))
                    .andExpect(status().isOk());
        }

        List<String> postUrls = List.of(
                runUrl(filter.id()),
                reprocessUrl(filter.id()),
                "/api/v1/mail-filters/" + filter.id() + "/executions/" + message.id()
                        + "/reprocess");
        for (String url : postUrls) {
            mockMvc.perform(post(url).with(csrf()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
            mockMvc.perform(post(url).with(user(pending.email())).with(csrf()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
            for (User denied : List.of(noRole, noAccess, outsideAdmin)) {
                mockMvc.perform(post(url).with(user(denied.email())).with(csrf()))
                        .andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
            }
            mockMvc.perform(post(url).with(user(reader.email())).with(csrf()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
            mockMvc.perform(post(url).with(user(admin.email())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));
            mockMvc.perform(post(url.replace("/" + filter.id() + "/", "/999999/"))
                            .with(user(admin.email())).with(csrf()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        mockMvc.perform(post("/api/v1/mail-filters/" + filter.id()
                        + "/executions/999999/reprocess")
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                        .param("status", "UNKNOWN")
                        .with(user(admin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                        .param("status", "processed")
                        .with(user(admin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                        .param("page", "-1")
                        .with(user(admin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                        .param("size", "101")
                        .with(user(admin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/runs")
                        .param("size", "0")
                        .with(user(admin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        assertThat(mailFilterRunRepository.findRuns(filter.id(), 0, 20).totalElements())
                .isEqualTo(1);
    }

    @Test
    void listsExecutionsRunsAndSummaryWithPagingFilteringAndJoinedMetadata() throws Exception {
        MailAccount account = saveAccount("mf-exec-it-list-account", scope.id(),
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilter(account, "mf-exec-it-list-filter", "Factura");
        MailMessageRecord m1 = saveMessage(
                account, "g-list-1", "one@example.com", "Factura 1",
                Instant.parse("2026-12-26T08:00:00Z"), List.of());
        MailMessageRecord m2 = saveMessage(
                account, "g-list-2", "two@example.com", "Factura 2",
                Instant.parse("2026-12-26T08:10:00Z"), List.of());
        MailMessageRecord m3 = saveMessage(
                account, "g-list-3", "three@example.com", "Factura 3",
                Instant.parse("2026-12-26T08:20:00Z"), List.of());
        MailMessageRecord m4 = saveMessage(
                account, "g-list-4", "four@example.com", "Factura 4",
                Instant.parse("2026-12-26T08:30:00Z"), List.of());
        Instant t1 = Instant.parse("2026-12-26T09:00:00Z");
        mailFilterExecutionRepository.save(MailFilterExecution.pending(
                        filter.id(), m1.id(), t1)
                .processed(t1.plusSeconds(30), 1));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(
                        filter.id(), m2.id(), t1)
                .failed(t1.plusSeconds(40), 2, "FAILURE_TWO", t1.plusSeconds(340)));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(
                        filter.id(), m3.id(), t1)
                .failed(t1.plusSeconds(50), 3, "FAILURE_THREE", null));
        mailFilterExecutionRepository.save(MailFilterExecution.pending(
                filter.id(), m4.id(), t1.plusSeconds(60)));

        MailFilterRun finishedScheduled = mailFilterRunRepository.finishRun(
                mailFilterRunRepository.startRun(MailFilterRun.start(
                                filter.id(), MailFilterRunTrigger.SCHEDULED, null, t1))
                        .finish(t1.plusSeconds(30), 3, 1));
        MailFilterRun finishedManual = mailFilterRunRepository.finishRun(
                mailFilterRunRepository.startRun(MailFilterRun.start(
                                filter.id(), MailFilterRunTrigger.MANUAL, admin.id(),
                                t1.plusSeconds(120)))
                        .finish(t1.plusSeconds(150), 1, 0));
        MailFilterRun running = mailFilterRunRepository.startRun(
                MailFilterRun.start(filter.id(), MailFilterRunTrigger.SCHEDULED, null,
                        t1.plusSeconds(240)));

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(1));

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                        .param("page", "0").param("size", "2")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].messageId").value(m4.id()))
                .andExpect(jsonPath("$.content[0].status").value("PENDING"))
                .andExpect(jsonPath("$.content[0].attempts").value(0))
                .andExpect(jsonPath("$.content[0].subject").value("Factura 4"))
                .andExpect(jsonPath("$.content[0].sender").value("four@example.com"))
                .andExpect(jsonPath("$.content[0].receivedAt")
                        .value("2026-12-26T08:30:00Z"))
                .andExpect(jsonPath("$.content[1].messageId").value(m3.id()))
                .andExpect(jsonPath("$.content[1].status").value("FAILED"))
                .andExpect(jsonPath("$.content[1].attempts").value(3))
                .andExpect(jsonPath("$.content[1].lastError").value("FAILURE_THREE"))
                .andExpect(jsonPath("$.content[1].nextAttemptAt").value(nullValue()));

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                        .param("page", "1").param("size", "2")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].messageId").value(m2.id()))
                .andExpect(jsonPath("$.content[0].status").value("ERROR"))
                .andExpect(jsonPath("$.content[0].attempts").value(2))
                .andExpect(jsonPath("$.content[0].lastAttemptAt").exists())
                .andExpect(jsonPath("$.content[0].nextAttemptAt").exists())
                .andExpect(jsonPath("$.content[1].messageId").value(m1.id()))
                .andExpect(jsonPath("$.content[1].status").value("PROCESSED"))
                .andExpect(jsonPath("$.content[1].processedAt").exists());

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                        .param("status", "ERROR")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].messageId").value(m2.id()))
                .andExpect(jsonPath("$.content[0].subject").value("Factura 2"));

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/runs")
                        .param("page", "0").param("size", "1")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].id").value(running.id()))
                .andExpect(jsonPath("$.content[0].finishedAt").value(nullValue()))
                .andExpect(jsonPath("$.content[0].result").value(nullValue()))
                .andExpect(jsonPath("$.content[0].trigger").value("SCHEDULED"))
                .andExpect(jsonPath("$.content[0].actorId").value(nullValue()));
        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/runs")
                        .param("page", "1").param("size", "1")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(finishedManual.id()))
                .andExpect(jsonPath("$.content[0].trigger").value("MANUAL"))
                .andExpect(jsonPath("$.content[0].actorId").value(admin.id()))
                .andExpect(jsonPath("$.content[0].processedCount").value(1))
                .andExpect(jsonPath("$.content[0].errorCount").value(0))
                .andExpect(jsonPath("$.content[0].result").value("SUCCESS"));
        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/runs")
                        .param("page", "2").param("size", "1")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(finishedScheduled.id()))
                .andExpect(jsonPath("$.content[0].processedCount").value(3))
                .andExpect(jsonPath("$.content[0].errorCount").value(1))
                .andExpect(jsonPath("$.content[0].result").value("PARTIAL"));

        mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/summary")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastRunAt").value(t1.plusSeconds(240).toString()))
                .andExpect(jsonPath("$.running").value(true))
                .andExpect(jsonPath("$.pending").value(1))
                .andExpect(jsonPath("$.processed").value(1))
                .andExpect(jsonPath("$.error").value(1))
                .andExpect(jsonPath("$.failed").value(1));
    }

    @Test
    void openApiContractDocumentsExecutionEndpointsAndSchemas() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/run'].post")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/run'].post"
                        + ".responses['202']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/run'].post"
                        + ".responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/run'].post"
                        + ".responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/run'].post"
                        + ".responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/run'].post"
                        + ".responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/run'].post"
                        + ".responses['500']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/reprocess'].post")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/reprocess'].post"
                        + ".parameters[?(@.name == 'all')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/executions/"
                        + "{messageId}/reprocess'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/executions'].get")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/executions'].get"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/executions'].get"
                        + ".responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/executions'].get"
                        + ".parameters[?(@.name == 'status')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/runs'].get")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}/summary'].get")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterRunResponse").exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterRunPageResponse")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterExecutionResponse")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterExecutionPageResponse")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterSummaryResponse")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse").exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterExecutionResponse"
                        + ".properties.subject").exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterExecutionResponse"
                        + ".properties.attachments").doesNotExist());
    }

    private MailFilterRun runAndAwait(MailFilter filter) throws Exception {
        long runId = readId(mockMvc.perform(post(runUrl(filter.id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        return awaitRunCompleted(filter.id(), runId);
    }

    private MailFilterRun awaitRunCompleted(Long filterId, long runId) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        MailFilterRun run = null;
        while (System.nanoTime() < deadline) {
            run = mailFilterRunRepository.findById(runId).orElse(null);
            if (run != null && run.finishedAt() != null && !isLockActive(filterId)) {
                return run;
            }
            Thread.sleep(25);
        }
        throw new AssertionError("Mail filter run did not complete: runId=" + runId
                + " lastState=" + run + " locked=" + isLockActive(filterId));
    }

    private boolean isLockActive(Long filterId) {
        Integer active = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM shedlock WHERE name = ? AND lock_until > CURRENT_TIMESTAMP",
                Integer.class,
                "mail-filter-run-" + filterId);
        return active != null && active > 0;
    }

    private void forceDue(Long filterId, Long messageId) {
        jdbcTemplate.update(
                "UPDATE mail_filter_execution "
                        + "SET next_attempt_at = CURRENT_TIMESTAMP - interval '1 minute' "
                        + "WHERE filter_id = ? AND message_id = ?",
                filterId,
                messageId);
    }

    private static long readId(MvcResult result) throws Exception {
        Number id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private static String runUrl(long filterId) {
        return "/api/v1/mail-filters/" + filterId + "/run";
    }

    private static String reprocessUrl(long filterId) {
        return "/api/v1/mail-filters/" + filterId + "/reprocess";
    }

    private static void assertNoMarker(
            String value,
            String subjectMarker,
            String senderMarker,
            String snippetMarker,
            String filenameMarker,
            String contentMarker,
            String exceptionMarker) {
        assertThat(value)
                .doesNotContain(subjectMarker)
                .doesNotContain(senderMarker)
                .doesNotContain(snippetMarker)
                .doesNotContain(filenameMarker)
                .doesNotContain(contentMarker)
                .doesNotContain(exceptionMarker);
    }

    private List<MailAttachmentRecord> attachmentsOf(MailMessageRecord message) {
        return mailMessageRepository.findAttachmentsByMessageId(message.id());
    }

    private MailAccount saveAccount(String name, Long groupId, MailAccountStatus status) {
        return mailAccountRepository.save(new MailAccount(
                null,
                name,
                name + "@example.com",
                null,
                groupId,
                status,
                status == MailAccountStatus.CONNECTED ? tokenCipher.encrypt(REFRESH_TOKEN) : null,
                status == MailAccountStatus.CONNECTED ? NOW : null,
                null,
                null,
                NOW,
                0));
    }

    private MailFilter saveActiveFilter(MailAccount account, String name, String subjectContains) {
        return mailFilterRepository.save(MailFilter.create(
                        account.id(),
                        name,
                        null,
                        new MailFilterCriteria(
                                null,
                                new TextCriterion(MatchMode.CONTAINS, subjectContains),
                                null,
                                null,
                                null),
                        IdempotentExampleProcessor.CODE,
                        5,
                        NOW)
                .activate());
    }

    private MailMessageRecord saveMessage(
            MailAccount account,
            String gmailId,
            String sender,
            String subject,
            Instant receivedAt,
            List<MailAttachmentRecord> attachments) {
        return saveMessage(account, gmailId, sender, subject, receivedAt, attachments,
                "snippet-" + gmailId);
    }

    private MailMessageRecord saveMessage(
            MailAccount account,
            String gmailId,
            String sender,
            String subject,
            Instant receivedAt,
            List<MailAttachmentRecord> attachments,
            String snippet) {
        return mailMessageRepository.saveMessageWithAttachments(
                new MailMessageRecord(
                        null,
                        account.id(),
                        gmailId,
                        "thread-" + gmailId,
                        sender,
                        List.of("dest@example.com"),
                        subject,
                        receivedAt,
                        receivedAt,
                        !attachments.isEmpty(),
                        snippet),
                attachments);
    }

    private static MailAttachmentRecord attachment(
            String partId, String filename, String mimeType, MailAttachmentStatus status) {
        return new MailAttachmentRecord(
                null, null, partId, null, filename, mimeType, 32L, null, null, status, null, null);
    }

    private User saveUserWithRole(
            String email, UserStatus status, Long groupId, ModuleRole role) {
        User user = saveUser(email, status, groupId);
        Module mailFilters = moduleRepository.findByCode("mail-filters").orElseThrow();
        userModuleRoleRepository.save(new UserModuleRole(user.id(), mailFilters.id(), role));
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

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    private static Path createBaseDir() {
        try {
            return Files.createTempDirectory("hist023-exec-api-it-").toAbsolutePath();
        } catch (IOException ex) {
            throw new ExceptionInInitializerError(ex);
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

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM mail_filter_execution WHERE filter_id IN "
                + "(SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-exec-it-%'))");
        jdbcTemplate.update("DELETE FROM mail_filter_run WHERE filter_id IN "
                + "(SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-exec-it-%'))");
        jdbcTemplate.update("DELETE FROM audit_log WHERE entity_type = 'MAIL_FILTER' "
                + "AND entity_id IN (SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-exec-it-%'))");
        jdbcTemplate.update("DELETE FROM shedlock WHERE name LIKE 'mail-filter-run-%'");
        jdbcTemplate.update("DELETE FROM shedlock WHERE name LIKE 'mail-attachment-%'");
        jdbcTemplate.update("DELETE FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-exec-it-%')");
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-exec-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mf-exec-it-%'");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'mf-exec-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'mf-exec-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'mf-exec-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}