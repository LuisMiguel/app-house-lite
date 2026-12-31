package com.apphouse.mailfilters.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.reset;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterHistoryPort;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import com.apphouse.mailfilters.domain.service.MailMatcher;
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
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "app.initial-admin-email=mail-filters-init-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mail-filters.min-periodicity-minutes=5",
        "app.mail-filters.regex.max-length=200",
        "app.mail-filters.regex.timeout=1ms",
        "app.mail-filters.execution.poll-cron=-"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(MailFiltersApiIntegrationTest.ExampleProcessorsConfiguration.class)
class MailFiltersApiIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final String SIMPLE_CRITERIA =
            "{\"subject\":{\"mode\":\"CONTAINS\",\"value\":\"Factura\"}}";
    private static final String COMBINED_CRITERIA =
            "{\"sender\":{\"mode\":\"CONTAINS\",\"value\":\"@iberdrola.es\"},"
                    + "\"subject\":{\"mode\":\"REGEX\",\"value\":\"^Factura\"},"
                    + "\"hasAttachment\":true,"
                    + "\"attachment\":{"
                    + "\"filename\":{\"mode\":\"CONTAINS\",\"value\":\"factura\"},"
                    + "\"mimeType\":{\"mode\":\"EQUALS\",\"value\":\"application/pdf\"}"
                    + "},"
                    + "\"receivedFrom\":\"2026-01-15T00:00:00Z\"}";

    @MockitoBean
    private MailFilterHistoryPort mailFilterHistoryPort;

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
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private MailMessageRepository mailMessageRepository;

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
    private MailAccount scopeAccount;
    private MailAccount childAccount;
    private MailAccount outsideAccount;
    private MailAccount disabledAccount;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        reset(mailFilterHistoryPort);
        cleanTestData();
        root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("mf-it-scope", root.id());
        child = saveGroup("mf-it-child", scope.id());
        outside = saveGroup("mf-it-outside", root.id());

        admin = saveUserWithRole(
                "mf-it-admin@example.com", UserStatus.APPROVED, scope.id(), ModuleRole.ADMIN);
        reader = saveUserWithRole(
                "mf-it-reader@example.com", UserStatus.APPROVED, scope.id(), ModuleRole.READER);
        noAccess = saveUserWithRole(
                "mf-it-noaccess@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.NO_ACCESS);
        noRole = saveUser("mf-it-norole@example.com", UserStatus.APPROVED, scope.id());
        pending = saveUserWithRole(
                "mf-it-pending@example.com", UserStatus.PENDING, scope.id(), ModuleRole.ADMIN);
        outsideAdmin = saveUserWithRole(
                "mf-it-outside-admin@example.com", UserStatus.APPROVED, outside.id(),
                ModuleRole.ADMIN);

        scopeAccount = saveAccount(
                "mf-it-account-scope", scope.id(), MailAccountStatus.CONNECTED);
        childAccount = saveAccount(
                "mf-it-account-child", child.id(), MailAccountStatus.CONNECTED);
        outsideAccount = saveAccount(
                "mf-it-account-outside", outside.id(), MailAccountStatus.CONNECTED);
        disabledAccount = saveAccount(
                "mf-it-account-disabled", scope.id(), MailAccountStatus.DISABLED);
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void previewCombinedCriteriaForInactiveFilterWithExactPagination() throws Exception {
        long filterId = createFilter(createBody(
                "mf-it-Preview", null, scopeAccount.id(), COMBINED_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));

        MailMessageRecord olderMatch = saveMessage(
                scopeAccount, "g-match-1", "Iberdrola <facturas@iberdrola.es>",
                "Factura 2026-01", Instant.parse("2026-02-01T10:00:00Z"), true,
                List.of(attachment("Factura_Luz.pdf", "application/pdf")));
        MailMessageRecord newerMatch = saveMessage(
                scopeAccount, "g-match-2", "Iberdrola <facturas@iberdrola.es>",
                "Factura 2026-02", Instant.parse("2026-02-05T10:00:00Z"), true,
                List.of(attachment("FACTURA_Agua.PDF", "APPLICATION/PDF")));
        saveMessage(scopeAccount, "g-no-attachment", "Iberdrola <facturas@iberdrola.es>",
                "Factura 2026-03", Instant.parse("2026-02-06T10:00:00Z"), false, List.of());
        saveMessage(scopeAccount, "g-wrong-attachment", "Iberdrola <facturas@iberdrola.es>",
                "Factura 2026-04", Instant.parse("2026-02-07T10:00:00Z"), true,
                List.of(attachment("contrato.pdf", "application/pdf")));
        saveMessage(scopeAccount, "g-old", "Iberdrola <facturas@iberdrola.es>",
                "Factura 2025-12", Instant.parse("2026-01-01T10:00:00Z"), true,
                List.of(attachment("factura.pdf", "application/pdf")));
        saveMessage(scopeAccount, "g-wrong-sender", "otro@example.com",
                "Factura 2026-05", Instant.parse("2026-02-08T10:00:00Z"), true,
                List.of(attachment("factura.pdf", "application/pdf")));
        saveMessage(outsideAccount, "g-outside", "Iberdrola <facturas@iberdrola.es>",
                "Factura 2026-06", Instant.parse("2026-02-09T10:00:00Z"), true,
                List.of(attachment("factura.pdf", "application/pdf")));

        mockMvc.perform(get("/api/v1/mail-filters/" + filterId)
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.groupId").value(scope.id()))
                .andExpect(jsonPath("$.criteria.receivedFrom")
                        .value("2026-01-15T00:00:00Z"));

        mockMvc.perform(get("/api/v1/mail-filters/" + filterId + "/matches")
                        .param("page", "0")
                        .param("size", "1")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(newerMatch.id()))
                .andExpect(jsonPath("$.content[0].accountId").value(scopeAccount.id()))
                .andExpect(jsonPath("$.content[0].threadId").value("thread-g-match-2"))
                .andExpect(jsonPath("$.content[0].sender")
                        .value("Iberdrola <facturas@iberdrola.es>"))
                .andExpect(jsonPath("$.content[0].recipients[0]").value("dest@example.com"))
                .andExpect(jsonPath("$.content[0].subject").value("Factura 2026-02"))
                .andExpect(jsonPath("$.content[0].receivedAt").exists())
                .andExpect(jsonPath("$.content[0].readAt").exists())
                .andExpect(jsonPath("$.content[0].hasAttachments").value(true))
                .andExpect(jsonPath("$.content[0].snippet").value("snippet-g-match-2"))
                .andExpect(jsonPath("$.content[0].gmailMessageId").doesNotExist());

        mockMvc.perform(get("/api/v1/mail-filters/" + filterId + "/matches")
                        .param("page", "1")
                        .param("size", "1")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].id").value(olderMatch.id()));

        mockMvc.perform(get("/api/v1/mail-filters/" + filterId + "/matches")
                        .param("page", "2")
                        .param("size", "1")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content").isEmpty());

        mockMvc.perform(get("/api/v1/mail-filters/" + filterId + "/matches")
                        .param("size", "101")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void invalidLongAndCostlyRegexAreValidatedAtSaveAndTreatedAsNonMatchingWithLog()
            throws Exception {
        expectPostError(createBody(
                        "mf-it-bad-regex", null, scopeAccount.id(),
                        "{\"subject\":{\"mode\":\"REGEX\",\"value\":\"[\"}}",
                        "EXAMPLE_LIGHT_INVOICE", 5),
                "INVALID_REGEX");
        expectPostError(createBody(
                        "mf-it-long-regex", null, scopeAccount.id(),
                        "{\"subject\":{\"mode\":\"REGEX\",\"value\":\""
                                + "a".repeat(201) + "\"}}",
                        "EXAMPLE_LIGHT_INVOICE", 5),
                "INVALID_REGEX");

        long costlyFilterId = createFilter(createBody(
                "mf-it-costly-regex", null, scopeAccount.id(),
                "{\"subject\":{\"mode\":\"REGEX\",\"value\":\"(a+)+$\"}}",
                "EXAMPLE_LIGHT_INVOICE", 5));
        MailMessageRecord costlyMessage = saveMessage(
                scopeAccount, "g-costly", "secret-sender@example.com",
                "a".repeat(900) + "!", Instant.parse("2026-02-10T10:00:00Z"), false, List.of());
        assertThat(mailMessageRepository.findMatchCandidates(
                        scopeAccount.id(), null, null, 0, 100))
                .extracting(MailMessageRecord::id)
                .contains(costlyMessage.id());

        Logger logger = (Logger) LoggerFactory.getLogger(MailMatcher.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            mockMvc.perform(get("/api/v1/mail-filters/" + costlyFilterId + "/matches")
                            .with(user(reader.email())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(0))
                    .andExpect(jsonPath("$.content").isEmpty());

            assertThat(appender.list).isNotEmpty();
            assertThat(appender.list).anySatisfy(event -> {
                assertThat(event.getFormattedMessage())
                        .contains(String.valueOf(costlyFilterId))
                        .contains("subject")
                        .doesNotContain("aaaa")
                        .doesNotContain("secret-sender");
            });
        } finally {
            logger.detachAppender(appender);
        }

        long validId = createFilter(createBody(
                "mf-it-update-regex", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        expectUpdateError(validId, createBody(
                        "mf-it-update-regex", null, scopeAccount.id(),
                        "{\"subject\":{\"mode\":\"REGEX\",\"value\":\"[\"}}",
                        "EXAMPLE_LIGHT_INVOICE", 5, 0),
                "INVALID_REGEX");
    }

    @Test
    void duplicateNamesArePerAccountCaseInsensitiveAndIdenticalCriteriaAllowed()
            throws Exception {
        long first = createFilter(createBody(
                "mf-it-Factura Luz", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        expectPostError(createBody(
                        "mf-it-factura luz", null, scopeAccount.id(), SIMPLE_CRITERIA,
                        "EXAMPLE_LIGHT_INVOICE", 5),
                "MAIL_FILTER_NAME_DUPLICATED");

        long otherAccount = createFilter(createBody(
                "mf-it-Factura Luz", null, childAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        long sameCriteriaDifferentName = createFilter(createBody(
                "mf-it-Factura Agua", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_WATER_INVOICE", 5));
        long sameNameOutside = createFilter(
                outsideAdmin.email(),
                createBody("mf-it-Factura Luz", null, outsideAccount.id(), SIMPLE_CRITERIA,
                        "EXAMPLE_LIGHT_INVOICE", 5));

        assertThat(List.of(first, otherAccount, sameCriteriaDifferentName, sameNameOutside))
                .doesNotHaveDuplicates();
        long total = jdbcTemplate.queryForObject("SELECT count(*) FROM mail_filter", Long.class);
        assertThat(total).isEqualTo(4);
    }

    @Test
    void updateValidatesRegexProcessorPeriodicityAndPreservesActiveStateAndVersion()
            throws Exception {
        long id = createFilter(createBody(
                "mf-it-Update", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        mockMvc.perform(post("/api/v1/mail-filters/" + id + "/activate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/mail-filters/" + id)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(
                                "mf-it-Update 2", "descripcion", scopeAccount.id(),
                                "{\"subject\":{\"mode\":\"REGEX\",\"value\":\"^Factura\"}}",
                                "EXAMPLE_WATER_INVOICE", 10, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("mf-it-Update 2"))
                .andExpect(jsonPath("$.description").value("descripcion"))
                .andExpect(jsonPath("$.processorCode").value("EXAMPLE_WATER_INVOICE"))
                .andExpect(jsonPath("$.periodicityMinutes").value(10))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.criteria.subject.mode").value("REGEX"))
                .andExpect(jsonPath("$.criteria.subject.value").value("^Factura"));

        expectUpdateError(id, createBody(
                        "mf-it-Update 2", "descripcion", scopeAccount.id(), SIMPLE_CRITERIA,
                        "EXAMPLE_WATER_INVOICE", 10, 0),
                "OPTIMISTIC_LOCK_CONFLICT");
        expectUpdateError(id, createBody(
                        "mf-it-Update 2", null, scopeAccount.id(), SIMPLE_CRITERIA,
                        "UNKNOWN_PROCESSOR", 10, 2),
                "PROCESSOR_NOT_FOUND");
        expectUpdateError(id, createBody(
                        "mf-it-Update 2", null, scopeAccount.id(), SIMPLE_CRITERIA,
                        "EXAMPLE_WATER_INVOICE", 4, 2),
                "INVALID_PERIODICITY");
        expectUpdateError(id, createBody(
                        "mf-it-Update 2", null, scopeAccount.id(), "{}",
                        "EXAMPLE_WATER_INVOICE", 10, 2),
                "VALIDATION_ERROR");
        mockMvc.perform(put("/api/v1/mail-filters/" + id)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(
                                "mf-it-Update 2", null, outsideAccount.id(), SIMPLE_CRITERIA,
                                "EXAMPLE_WATER_INVOICE", 10, 2)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/mail-filters/" + id)
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(scopeAccount.id()))
                .andExpect(jsonPath("$.name").value("mf-it-Update 2"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void createWithProcessorPasswordEncryptsAndNeverExposesSecretInResponsesAuditOrLogs()
            throws Exception {
        String sentinel = "centinela-clave-maestra-123";
        String requestBody = filterBodyWithPassword(
                "mf-it-Password", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5, null, sentinel, null);

        Logger rootLogger = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        rootLogger.addAppender(appender);
        MvcResult result;
        try {
            result = mockMvc.perform(post("/api/v1/mail-filters")
                            .with(user(admin.email()))
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.hasProcessorPassword").value(true))
                    .andExpect(jsonPath("$.processorPassword").doesNotExist())
                    .andExpect(jsonPath("$.processorPasswordEncrypted").doesNotExist())
                    .andReturn();
        } finally {
            rootLogger.detachAppender(appender);
        }
        String responseBody = result.getResponse().getContentAsString();
        assertThat(responseBody).doesNotContain(sentinel);
        long id = ((Number) JsonPath.read(responseBody, "$.id")).longValue();

        String stored = requirePasswordCipher(id);
        assertThat(stored).isNotBlank().isNotEqualTo(sentinel).doesNotContain(sentinel);

        MvcResult getResult = mockMvc.perform(get("/api/v1/mail-filters/" + id)
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasProcessorPassword").value(true))
                .andExpect(jsonPath("$.processorPassword").doesNotExist())
                .andExpect(jsonPath("$.processorPasswordEncrypted").doesNotExist())
                .andReturn();
        assertThat(getResult.getResponse().getContentAsString())
                .doesNotContain(sentinel, stored);

        MvcResult listResult = mockMvc.perform(get("/api/v1/mail-filters")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].hasProcessorPassword").value(true))
                .andReturn();
        assertThat(listResult.getResponse().getContentAsString())
                .doesNotContain(sentinel, stored);

        Map<String, Object> audit = jdbcTemplate.queryForMap(
                "SELECT action, previous_value::text AS previous, new_value::text AS next, "
                        + "new_value->>'hasProcessorPassword' AS next_has "
                        + "FROM audit_log WHERE entity_type = 'MAIL_FILTER' AND entity_id = ? "
                        + "ORDER BY id DESC LIMIT 1",
                id);
        assertThat(audit.get("action")).isEqualTo("MAIL_FILTER_CREATED");
        assertThat(audit.get("next_has")).isEqualTo("true");
        assertThat((String) audit.get("next")).doesNotContain(sentinel, stored);
        if (audit.get("previous") != null) {
            assertThat((String) audit.get("previous")).doesNotContain(sentinel, stored);
        }
        assertThat(appender.list).allSatisfy(event ->
                assertThat(event.getFormattedMessage()).doesNotContain(sentinel, stored));
    }

    @Test
    void createWithoutOrWithEmptyPasswordLeavesNoPasswordAndEnforcesLengthLimit()
            throws Exception {
        long omittedId = createFilter(createBody(
                "mf-it-NoPassword", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        assertThat(requirePasswordCipher(omittedId)).isNull();
        mockMvc.perform(get("/api/v1/mail-filters/" + omittedId)
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasProcessorPassword").value(false));

        MvcResult emptyResult = mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(filterBodyWithPassword(
                                "mf-it-EmptyPassword", null, scopeAccount.id(),
                                SIMPLE_CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5, null, "", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasProcessorPassword").value(false))
                .andReturn();
        long emptyId = ((Number) JsonPath.read(
                emptyResult.getResponse().getContentAsString(), "$.id")).longValue();
        assertThat(requirePasswordCipher(emptyId)).isNull();

        mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(filterBodyWithPassword(
                                "mf-it-MaxPassword", null, scopeAccount.id(),
                                SIMPLE_CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5, null,
                                "m".repeat(500), null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasProcessorPassword").value(true));

        mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(filterBodyWithPassword(
                                "mf-it-LongPassword", null, scopeAccount.id(),
                                SIMPLE_CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5, null,
                                "x".repeat(501), null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("processorPassword"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("SIZE"));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM mail_filter WHERE name = ?",
                Long.class, "mf-it-LongPassword")).isZero();
    }

    @Test
    void updateKeepsReplacesAndClearsProcessorPasswordAndRejectsConflictingChange()
            throws Exception {
        String firstSentinel = "centinela-inicial-111";
        String newSentinel = "centinela-nuevo-222";
        String conflictSentinel = "centinela-conflicto-333";
        long id = createFilter(filterBodyWithPassword(
                "mf-it-UpdatePassword", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5, null, firstSentinel, null));
        String firstCipher = requirePasswordCipher(id);
        assertThat(firstCipher).isNotBlank().doesNotContain(firstSentinel);

        Logger rootLogger = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        rootLogger.addAppender(appender);
        try {
            mockMvc.perform(put("/api/v1/mail-filters/" + id)
                            .with(user(admin.email()))
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createBody(
                                    "mf-it-UpdatePassword", "desc-keep", scopeAccount.id(),
                                    SIMPLE_CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5, 0)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasProcessorPassword").value(true))
                    .andExpect(jsonPath("$.version").value(1));
            assertThat(requirePasswordCipher(id)).isEqualTo(firstCipher);

            mockMvc.perform(put("/api/v1/mail-filters/" + id)
                            .with(user(admin.email()))
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(filterBodyWithPassword(
                                    "mf-it-UpdatePassword", "desc-empty", scopeAccount.id(),
                                    SIMPLE_CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5, 1, "", null)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasProcessorPassword").value(true))
                    .andExpect(jsonPath("$.version").value(2));
            assertThat(requirePasswordCipher(id)).isEqualTo(firstCipher);

            MvcResult replaceResult = mockMvc.perform(put("/api/v1/mail-filters/" + id)
                            .with(user(admin.email()))
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(filterBodyWithPassword(
                                    "mf-it-UpdatePassword", "desc-replace", scopeAccount.id(),
                                    SIMPLE_CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5, 2,
                                    newSentinel, null)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasProcessorPassword").value(true))
                    .andExpect(jsonPath("$.version").value(3))
                    .andReturn();
            assertThat(replaceResult.getResponse().getContentAsString())
                    .doesNotContain(firstSentinel, newSentinel);
            String secondCipher = requirePasswordCipher(id);
            assertThat(secondCipher)
                    .isNotBlank()
                    .isNotEqualTo(firstCipher)
                    .doesNotContain(newSentinel);

            Map<String, Object> replaceAudit = jdbcTemplate.queryForMap(
                    "SELECT action, previous_value::text AS previous, "
                            + "new_value::text AS next, "
                            + "previous_value->>'hasProcessorPassword' AS prev_has, "
                            + "new_value->>'hasProcessorPassword' AS next_has "
                            + "FROM audit_log WHERE entity_type = 'MAIL_FILTER' "
                            + "AND entity_id = ? ORDER BY id DESC LIMIT 1",
                    id);
            assertThat(replaceAudit.get("action")).isEqualTo("MAIL_FILTER_UPDATED");
            assertThat(replaceAudit.get("prev_has")).isEqualTo("true");
            assertThat(replaceAudit.get("next_has")).isEqualTo("true");
            assertThat((String) replaceAudit.get("previous"))
                    .doesNotContain(firstSentinel, firstCipher, newSentinel);
            assertThat((String) replaceAudit.get("next"))
                    .doesNotContain(firstCipher, secondCipher, newSentinel);

            mockMvc.perform(put("/api/v1/mail-filters/" + id)
                            .with(user(admin.email()))
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(filterBodyWithPassword(
                                    "mf-it-UpdatePassword", "desc-conflict", scopeAccount.id(),
                                    SIMPLE_CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5, 3,
                                    conflictSentinel, true)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.fieldErrors.length()").value(2))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("processorPassword"))
                    .andExpect(jsonPath("$.fieldErrors[0].code").value("INVALID_VALUE"))
                    .andExpect(jsonPath("$.fieldErrors[1].field")
                            .value("clearProcessorPassword"))
                    .andExpect(jsonPath("$.fieldErrors[1].code").value("INVALID_VALUE"));
            assertThat(requirePasswordCipher(id)).isEqualTo(secondCipher);
            assertThat(filterVersion(id)).isEqualTo(3);

            MvcResult clearResult = mockMvc.perform(put("/api/v1/mail-filters/" + id)
                            .with(user(admin.email()))
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(filterBodyWithPassword(
                                    "mf-it-UpdatePassword", "desc-clear", scopeAccount.id(),
                                    SIMPLE_CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5, 3,
                                    null, true)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasProcessorPassword").value(false))
                    .andExpect(jsonPath("$.version").value(4))
                    .andReturn();
            assertThat(clearResult.getResponse().getContentAsString())
                    .doesNotContain(firstSentinel, newSentinel, firstCipher, secondCipher);
            assertThat(requirePasswordCipher(id)).isNull();

            Map<String, Object> clearAudit = jdbcTemplate.queryForMap(
                    "SELECT action, previous_value::text AS previous, "
                            + "new_value::text AS next, "
                            + "previous_value->>'hasProcessorPassword' AS prev_has, "
                            + "new_value->>'hasProcessorPassword' AS next_has "
                            + "FROM audit_log WHERE entity_type = 'MAIL_FILTER' "
                            + "AND entity_id = ? ORDER BY id DESC LIMIT 1",
                    id);
            assertThat(clearAudit.get("action")).isEqualTo("MAIL_FILTER_UPDATED");
            assertThat(clearAudit.get("prev_has")).isEqualTo("true");
            assertThat(clearAudit.get("next_has")).isEqualTo("false");
            assertThat((String) clearAudit.get("previous"))
                    .doesNotContain(newSentinel, firstCipher, secondCipher);
            assertThat((String) clearAudit.get("next"))
                    .doesNotContain(newSentinel, firstCipher, secondCipher);

            assertThat(appender.list).allSatisfy(event ->
                    assertThat(event.getFormattedMessage())
                            .doesNotContain(firstSentinel, newSentinel, conflictSentinel,
                                    firstCipher, secondCipher));
        } finally {
            rootLogger.detachAppender(appender);
        }
    }

    @Test
    void createValidatesCriteriaProcessorPeriodicityAndPagination() throws Exception {
        mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":" + scopeAccount.id()
                                + ",\"criteria\":" + SIMPLE_CRITERIA
                                + ",\"processorCode\":\"EXAMPLE_LIGHT_INVOICE\","
                                + "\"periodicityMinutes\":5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"));

        expectPostError(createBody(
                        "mf-it-empty-criteria", null, scopeAccount.id(), "{}",
                        "EXAMPLE_LIGHT_INVOICE", 5),
                "VALIDATION_ERROR");
        expectPostError(createBody(
                        "mf-it-contradiction", null, scopeAccount.id(),
                        "{\"hasAttachment\":false,\"attachment\":{"
                                + "\"filename\":{\"mode\":\"CONTAINS\",\"value\":\"x\"}}}",
                        "EXAMPLE_LIGHT_INVOICE", 5),
                "VALIDATION_ERROR");
        expectPostError(createBody(
                        "mf-it-sender-regex", null, scopeAccount.id(),
                        "{\"sender\":{\"mode\":\"REGEX\",\"value\":\"^x\"}}",
                        "EXAMPLE_LIGHT_INVOICE", 5),
                "VALIDATION_ERROR");
        expectPostError(createBody(
                        "mf-it-periodicity-zero", null, scopeAccount.id(), SIMPLE_CRITERIA,
                        "EXAMPLE_LIGHT_INVOICE", 0),
                "VALIDATION_ERROR");
        expectPostError(createBody(
                        "mf-it-periodicity-low", null, scopeAccount.id(), SIMPLE_CRITERIA,
                        "EXAMPLE_LIGHT_INVOICE", 4),
                "INVALID_PERIODICITY");
        expectPostError(createBody(
                        "mf-it-processor", null, scopeAccount.id(), SIMPLE_CRITERIA,
                        "UNKNOWN_PROCESSOR", 5),
                "PROCESSOR_NOT_FOUND");

        mockMvc.perform(get("/api/v1/mail-filters")
                        .param("size", "0")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mail-filters")
                        .param("size", "101")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mail-filters")
                        .param("page", "-1")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/mail-filters/" + Long.MAX_VALUE)
                        .with(user(reader.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void activateRejectsDisabledAccountAndDeactivateIsIdempotent() throws Exception {
        long disabledFilter = createFilter(createBody(
                "mf-it-Disabled", null, disabledAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        mockMvc.perform(post("/api/v1/mail-filters/" + disabledFilter + "/activate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAIL_FILTER_ACCOUNT_DISABLED"));
        mockMvc.perform(post("/api/v1/mail-filters/" + disabledFilter + "/deactivate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.version").value(0));

        long filterId = createFilter(createBody(
                "mf-it-State", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        mockMvc.perform(post("/api/v1/mail-filters/" + filterId + "/activate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.version").value(1));
        mockMvc.perform(post("/api/v1/mail-filters/" + filterId + "/activate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.version").value(1));
        mockMvc.perform(post("/api/v1/mail-filters/" + filterId + "/deactivate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.version").value(2));
        mockMvc.perform(post("/api/v1/mail-filters/" + filterId + "/deactivate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void deleteWithoutHistoryDeletesPhysicallyAndFreesName() throws Exception {
        long id = createFilter(createBody(
                "mf-it-Sin historico", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        given(mailFilterHistoryPort.hasProcessingHistory(id)).willReturn(false);

        mockMvc.perform(delete("/api/v1/mail-filters/" + id)
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM mail_filter WHERE id = ?", Long.class, id)).isZero();
        mockMvc.perform(get("/api/v1/mail-filters/" + id).with(user(reader.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/mail-filters").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        Map<String, Object> audit = jdbcTemplate.queryForMap(
                "SELECT action, previous_value::text AS previous, new_value::text AS next "
                        + "FROM audit_log WHERE entity_type = 'MAIL_FILTER' AND entity_id = ? "
                        + "ORDER BY id DESC LIMIT 1",
                id);
        assertThat(audit.get("action")).isEqualTo("MAIL_FILTER_DELETED");
        assertThat((String) audit.get("previous")).contains("mf-it-Sin historico");
        assertThat(audit.get("next")).isNull();

        createFilter(createBody(
                "mf-it-Sin historico", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
    }

    @Test
    void deleteWithHistoryMarksDeletedKeepsRowAndFreesName() throws Exception {
        long id = createFilter(createBody(
                "mf-it-Con historico", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        mockMvc.perform(post("/api/v1/mail-filters/" + id + "/activate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());
        given(mailFilterHistoryPort.hasProcessingHistory(id)).willReturn(true);

        mockMvc.perform(delete("/api/v1/mail-filters/" + id)
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT deleted, active, version FROM mail_filter WHERE id = ?", id);
        assertThat(row.get("deleted")).isEqualTo(true);
        assertThat(row.get("active")).isEqualTo(false);
        assertThat(row.get("version")).isEqualTo(2);
        mockMvc.perform(get("/api/v1/mail-filters/" + id).with(user(reader.email())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/mail-filters").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        Map<String, Object> audit = jdbcTemplate.queryForMap(
                "SELECT action, group_id, previous_value->>'active' AS prev_active, "
                        + "new_value->>'deleted' AS next_deleted, "
                        + "new_value->>'active' AS next_active "
                        + "FROM audit_log WHERE entity_type = 'MAIL_FILTER' AND entity_id = ? "
                        + "ORDER BY id DESC LIMIT 1",
                id);
        assertThat(audit.get("action")).isEqualTo("MAIL_FILTER_DELETED");
        assertThat(audit.get("group_id")).isEqualTo(scope.id());
        assertThat(audit.get("prev_active")).isEqualTo("true");
        assertThat(audit.get("next_deleted")).isEqualTo("true");
        assertThat(audit.get("next_active")).isEqualTo("false");

        mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(
                                "mf-it-Con historico", null, scopeAccount.id(), SIMPLE_CRITERIA,
                                "EXAMPLE_WATER_INVOICE", 5)))
                .andExpect(status().isCreated());
    }

    @Test
    void fullLifecycleAuditsAllFiveActionsWithoutMessageContent() throws Exception {
        long id = createFilter(createBody(
                "mf-it-Audit", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        mockMvc.perform(put("/api/v1/mail-filters/" + id)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(
                                "mf-it-Audit 2", "motivo", scopeAccount.id(), SIMPLE_CRITERIA,
                                "EXAMPLE_WATER_INVOICE", 10, 0)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/mail-filters/" + id + "/activate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/mail-filters/" + id + "/deactivate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/mail-filters/" + id)
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        List<Map<String, Object>> audits = jdbcTemplate.queryForList(
                "SELECT action, group_id, previous_value::text AS previous, "
                        + "new_value::text AS next FROM audit_log "
                        + "WHERE entity_type = 'MAIL_FILTER' AND entity_id = ? ORDER BY id",
                id);
        assertThat(audits).extracting(rowMap -> rowMap.get("action")).containsExactly(
                "MAIL_FILTER_CREATED",
                "MAIL_FILTER_UPDATED",
                "MAIL_FILTER_ACTIVATED",
                "MAIL_FILTER_DEACTIVATED",
                "MAIL_FILTER_DELETED");
        assertThat(audits).extracting(rowMap -> rowMap.get("group_id"))
                .containsOnly(scope.id());
        assertThat(audits.get(0).get("previous")).isNull();
        String created = (String) audits.get(0).get("next");
        assertThat(created)
                .contains("\"name\": \"mf-it-Audit\"")
                .doesNotContain("body")
                .doesNotContain("content");
        String updatedPrevious = (String) audits.get(1).get("previous");
        String updatedNext = (String) audits.get(1).get("next");
        assertThat(updatedPrevious).contains("\"name\": \"mf-it-Audit\"");
        assertThat(updatedNext)
                .contains("\"name\": \"mf-it-Audit 2\"")
                .contains("\"processorCode\": \"EXAMPLE_WATER_INVOICE\"")
                .contains("\"periodicityMinutes\": 10");
        assertThat((String) audits.get(2).get("previous")).contains("\"active\": false");
        assertThat((String) audits.get(2).get("next")).contains("\"active\": true");
        assertThat((String) audits.get(3).get("previous")).contains("\"active\": true");
        assertThat((String) audits.get(3).get("next")).contains("\"active\": false");
        assertThat((String) audits.get(4).get("previous")).contains("\"name\": \"mf-it-Audit 2\"");
        assertThat(audits.get(4).get("next")).isNull();
    }

    @Test
    void listPaginatesAndFiltersByAccountAndActiveState() throws Exception {
        long first = createFilter(createBody(
                "mf-it-List A", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        long second = createFilter(createBody(
                "mf-it-List B", null, childAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        long third = createFilter(createBody(
                "mf-it-List C", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        createFilter(outsideAdmin.email(), createBody(
                "mf-it-List Outside", null, outsideAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        mockMvc.perform(post("/api/v1/mail-filters/" + third + "/activate")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/mail-filters").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].id").value(first))
                .andExpect(jsonPath("$.content[1].id").value(second))
                .andExpect(jsonPath("$.content[2].id").value(third));

        mockMvc.perform(get("/api/v1/mail-filters")
                        .param("page", "1")
                        .param("size", "2")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(third));

        mockMvc.perform(get("/api/v1/mail-filters")
                        .param("accountId", String.valueOf(scopeAccount.id()))
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(first))
                .andExpect(jsonPath("$.content[1].id").value(third));
        mockMvc.perform(get("/api/v1/mail-filters")
                        .param("accountId", String.valueOf(childAccount.id()))
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(second));
        mockMvc.perform(get("/api/v1/mail-filters")
                        .param("active", "true")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(third));
        mockMvc.perform(get("/api/v1/mail-filters")
                        .param("active", "false")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(first))
                .andExpect(jsonPath("$.content[1].id").value(second));
    }

    @Test
    void rolesModuleAccessAndScopeAreEnforced() throws Exception {
        long filterId = createFilter(createBody(
                "mf-it-Access", null, scopeAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));
        long outsideId = createFilter(outsideAdmin.email(), createBody(
                "mf-it-Access outside", null, outsideAccount.id(), SIMPLE_CRITERIA,
                "EXAMPLE_LIGHT_INVOICE", 5));

        mockMvc.perform(get("/api/v1/mail-filters"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/mail-filters")
                        .with(user(pending.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/mail-filters")
                        .with(user(noRole.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/mail-filters")
                        .with(user(noAccess.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/mail-filters/processors")
                        .with(user(noRole.email())))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/mail-filters/" + filterId)
                        .with(user(outsideAdmin.email())))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/mail-filters/" + filterId)
                        .with(user(outsideAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(
                                "mf-it-Access", null, outsideAccount.id(), SIMPLE_CRITERIA,
                                "EXAMPLE_LIGHT_INVOICE", 5, 0)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/mail-filters/" + filterId + "/activate")
                        .with(user(outsideAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/mail-filters/" + filterId)
                        .with(user(outsideAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/mail-filters/" + filterId + "/matches")
                        .with(user(outsideAdmin.email())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/mail-filters/processors")
                        .with(user(outsideAdmin.email())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/mail-filters")
                        .with(user(outsideAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(outsideId));

        mockMvc.perform(get("/api/v1/mail-filters").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(filterId));
        mockMvc.perform(get("/api/v1/mail-filters/" + filterId)
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupId").value(scope.id()));
        mockMvc.perform(get("/api/v1/mail-filters/" + filterId + "/matches")
                        .with(user(reader.email())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/mail-filters/processors")
                        .with(user(reader.email())))
                .andExpect(status().isOk());

        expectForbiddenCreate(reader.email());
        mockMvc.perform(put("/api/v1/mail-filters/" + filterId)
                        .with(user(reader.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(
                                "mf-it-Access", null, scopeAccount.id(), SIMPLE_CRITERIA,
                                "EXAMPLE_LIGHT_INVOICE", 5, 0)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(post("/api/v1/mail-filters/" + filterId + "/activate")
                        .with(user(reader.email()))
                        .with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(post("/api/v1/mail-filters/" + filterId + "/deactivate")
                        .with(user(reader.email()))
                        .with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(delete("/api/v1/mail-filters/" + filterId)
                        .with(user(reader.email()))
                        .with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get("/api/v1/mail-filters/" + outsideId)
                        .with(user(admin.email())))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(
                                "mf-it-outside-attempt", null, outsideAccount.id(),
                                SIMPLE_CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(
                                "mf-it-missing-account", null, Long.MAX_VALUE,
                                SIMPLE_CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void processorsCatalogIsSortedAndReadable() throws Exception {
        mockMvc.perform(get("/api/v1/mail-filters/processors")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].code").value("AQUALIA_WATER_BILL"))
                .andExpect(jsonPath("$[1].code").value("EXAMPLE_LIGHT_INVOICE"))
                .andExpect(jsonPath("$[2].code").value("EXAMPLE_WATER_INVOICE"))
                .andExpect(jsonPath("$[3].code").value("IBERDROLA_ELECTRICITY_BILL"));
    }

    @Test
    void accountOptionsAreProjectedForScopeAndSettingsReturnConfiguredLimits() throws Exception {
        mockMvc.perform(get("/api/v1/mail-filters/accounts")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(scopeAccount.id()))
                .andExpect(jsonPath("$[0].name").value("mf-it-account-scope"))
                .andExpect(jsonPath("$[0].groupId").value(scope.id()))
                .andExpect(jsonPath("$[0].groupName").value("mf-it-scope"))
                .andExpect(jsonPath("$[0].email").doesNotExist())
                .andExpect(jsonPath("$[0].refreshTokenEncrypted").doesNotExist())
                .andExpect(jsonPath("$[0].status").doesNotExist())
                .andExpect(jsonPath("$[1].id").value(childAccount.id()))
                .andExpect(jsonPath("$[1].name").value("mf-it-account-child"))
                .andExpect(jsonPath("$[1].groupId").value(child.id()))
                .andExpect(jsonPath("$[1].groupName").value("mf-it-child"))
                .andExpect(jsonPath("$[2].id").value(disabledAccount.id()))
                .andExpect(jsonPath("$[2].name").value("mf-it-account-disabled"))
                .andExpect(jsonPath("$[2].groupId").value(scope.id()))
                .andExpect(jsonPath("$[2].groupName").value("mf-it-scope"));
        mockMvc.perform(get("/api/v1/mail-filters/accounts")
                        .with(user(admin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(get("/api/v1/mail-filters/accounts")
                        .with(user(outsideAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(outsideAccount.id()))
                .andExpect(jsonPath("$[0].name").value("mf-it-account-outside"))
                .andExpect(jsonPath("$[0].groupId").value(outside.id()))
                .andExpect(jsonPath("$[0].groupName").value("mf-it-outside"));

        mockMvc.perform(get("/api/v1/mail-filters/settings")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minPeriodicityMinutes").value(5))
                .andExpect(jsonPath("$.regexMaxLength").value(200))
                .andExpect(jsonPath("$.regexTimeout").doesNotExist());
        mockMvc.perform(get("/api/v1/mail-filters/settings")
                        .with(user(admin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minPeriodicityMinutes").value(5))
                .andExpect(jsonPath("$.regexMaxLength").value(200));
    }

    @Test
    void referenceEndpointsEnforceSessionModuleAndRoles() throws Exception {
        for (String path : List.of(
                "/api/v1/mail-filters/accounts", "/api/v1/mail-filters/settings")) {
            mockMvc.perform(get(path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
            mockMvc.perform(get(path).with(user(pending.email())))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
            mockMvc.perform(get(path).with(user(noRole.email())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
            mockMvc.perform(get(path).with(user(noAccess.email())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }
    }

    @Test
    void openApiContractDocumentsMailFiltersEndpointsAndSchemas() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters'].post").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters'].post.responses['201']").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters'].post.responses['400']").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters'].post.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters'].get").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/mail-filters/{id}'].delete").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters/{id}'].delete.responses['204']").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters/{id}/activate'].post").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters/{id}/deactivate'].post").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters/{id}/matches'].get").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters/processors'].get").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters/accounts'].get").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters/accounts'].get.responses['200']")
                        .exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters/settings'].get").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/mail-filters/settings'].get.responses['200']")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterResponse").exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterPageResponse").exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterMatchPageResponse")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.CreateMailFilterRequest").exists())
                .andExpect(jsonPath("$.components.schemas.UpdateMailFilterRequest").exists())
                .andExpect(jsonPath("$.components.schemas.ProcessorResponse").exists())
                .andExpect(jsonPath(
                        "$.components.schemas.MailFilterAccountOptionResponse").exists())
                .andExpect(jsonPath(
                        "$.components.schemas.MailFilterAccountOptionResponse"
                                + ".properties.groupName").exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterLimitsResponse").exists())
                .andExpect(jsonPath("$.components.schemas.MailFilterCriteriaDto").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse").exists())
                .andExpect(jsonPath(
                        "$.components.schemas.MailFilterResponse.properties.active").exists())
                .andExpect(jsonPath(
                        "$.components.schemas.MailFilterResponse.properties.hasProcessorPassword")
                        .exists())
                .andExpect(jsonPath(
                        "$.components.schemas.CreateMailFilterRequest.properties.processorPassword")
                        .exists())
                .andExpect(jsonPath(
                        "$.components.schemas.UpdateMailFilterRequest.properties.processorPassword")
                        .exists())
                .andExpect(jsonPath(
                        "$.components.schemas.UpdateMailFilterRequest"
                                + ".properties.clearProcessorPassword")
                        .exists());
    }

    private void expectPostError(String body, String expectedCode) throws Exception {
        mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.code").value(expectedCode));
    }

    private void expectUpdateError(long id, String body, String expectedCode) throws Exception {
        mockMvc.perform(put("/api/v1/mail-filters/" + id)
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.code").value(expectedCode));
    }

    private void expectForbiddenCreate(String actorEmail) throws Exception {
        mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(actorEmail))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(
                                "mf-it-reader-create", null, scopeAccount.id(), SIMPLE_CRITERIA,
                                "EXAMPLE_LIGHT_INVOICE", 5)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    private long createFilter(String body) throws Exception {
        return createFilter(admin.email(), body);
    }

    private long createFilter(String actorEmail, String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/mail-filters")
                        .with(user(actorEmail))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(
                result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private static String createBody(
            String name,
            String description,
            long accountId,
            String criteria,
            String processorCode,
            int periodicityMinutes) {
        return filterBody(name, description, accountId, criteria, processorCode,
                periodicityMinutes, null);
    }

    private static String createBody(
            String name,
            String description,
            long accountId,
            String criteria,
            String processorCode,
            int periodicityMinutes,
            int version) {
        return filterBody(name, description, accountId, criteria, processorCode,
                periodicityMinutes, version);
    }

    private static String filterBody(
            String name,
            String description,
            long accountId,
            String criteria,
            String processorCode,
            int periodicityMinutes,
            Integer version) {
        return "{"
                + "\"name\":\"" + name + "\","
                + (description == null ? "" : "\"description\":\"" + description + "\",")
                + "\"accountId\":" + accountId + ","
                + "\"criteria\":" + criteria + ","
                + "\"processorCode\":\"" + processorCode + "\","
                + "\"periodicityMinutes\":" + periodicityMinutes
                + (version == null ? "" : ",\"version\":" + version)
                + "}";
    }

    private static String filterBodyWithPassword(
            String name,
            String description,
            long accountId,
            String criteria,
            String processorCode,
            int periodicityMinutes,
            Integer version,
            String processorPassword,
            Boolean clearProcessorPassword) {
        String base = filterBody(
                name, description, accountId, criteria, processorCode,
                periodicityMinutes, version);
        StringBuilder body = new StringBuilder(base.substring(0, base.length() - 1));
        if (processorPassword != null) {
            body.append(",\"processorPassword\":\"").append(processorPassword).append("\"");
        }
        if (clearProcessorPassword != null) {
            body.append(",\"clearProcessorPassword\":").append(clearProcessorPassword);
        }
        body.append("}");
        return body.toString();
    }

    private String requirePasswordCipher(long id) {
        return jdbcTemplate.queryForObject(
                "SELECT processor_password_encrypted FROM mail_filter WHERE id = ?",
                String.class, id);
    }

    private int filterVersion(long id) {
        Integer version = jdbcTemplate.queryForObject(
                "SELECT version FROM mail_filter WHERE id = ?", Integer.class, id);
        return version == null ? -1 : version;
    }

    private MailMessageRecord saveMessage(
            MailAccount account,
            String gmailId,
            String sender,
            String subject,
            Instant receivedAt,
            boolean hasAttachments,
            List<MailAttachmentRecord> attachments) {
        return mailMessageRepository.saveMessageWithAttachments(
                new MailMessageRecord(
                        null, account.id(), gmailId, "thread-" + gmailId, sender,
                        List.of("dest@example.com"), subject, receivedAt, receivedAt,
                        hasAttachments, "snippet-" + gmailId),
                attachments);
    }

    private static MailAttachmentRecord attachment(String filename, String mimeType) {
        return new MailAttachmentRecord(
                null, null, "1.2", null, filename, mimeType, 10L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);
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

    private MailAccount saveAccount(String name, Long groupId, MailAccountStatus status) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, groupId, status, null, null, null, null,
                NOW, 0));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM audit_log WHERE entity_type = 'MAIL_FILTER'");
        jdbcTemplate.update("DELETE FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-it-%')");
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mf-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mf-it-%'");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'mf-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'mf-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'mf-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }

    @TestConfiguration
    static class ExampleProcessorsConfiguration {

        @Bean
        MailProcessor exampleLightInvoiceProcessor() {
            return processor("EXAMPLE_LIGHT_INVOICE");
        }

        @Bean
        MailProcessor exampleWaterInvoiceProcessor() {
            return processor("EXAMPLE_WATER_INVOICE");
        }

        private static MailProcessor processor(String code) {
            return new MailProcessor() {
                @Override
                public String getCode() {
                    return code;
                }

                @Override
                public ProcessingResult process(MailProcessingContext context) {
                    return ProcessingResult.success();
                }
            };
        }
    }
}
