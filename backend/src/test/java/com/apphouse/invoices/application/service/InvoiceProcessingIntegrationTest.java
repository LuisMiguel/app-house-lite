package com.apphouse.invoices.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.reset;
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
import com.apphouse.invoices.domain.model.AqualiaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.IberdrolaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceQuery;
import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterExecution;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessorCatalog;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.modules.infrastructure.bootstrap.ModuleCatalogVerifier;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.common.PDStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "app.initial-admin-email=invoice-proc-init-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mail-filters.min-periodicity-minutes=5",
        "app.mail-filters.execution.poll-cron=-",
        "app.mail-filters.execution.max-attempts=3",
        "app.mail-filters.execution.retry-base-delay=5m",
        "app.mail-filters.execution.retry-max-delay=30m"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
class InvoiceProcessingIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private static final String REFRESH_TOKEN = "invoice-proc-it-refresh";
    private static final String ACCESS_TOKEN = "invoice-proc-it-access";
    private static final String GMAIL_READONLY =
            "https://www.googleapis.com/auth/gmail.readonly";
    private static final String SECRET_PASSWORD = "centinela-secreto-factura-040";
    private static final String FIXTURE_INVOICE_NUMBER = "21261125010038540";
    private static final String AQUALIA_WATER_INVOICE_NUMBER = "00000000U0000001";
    private static final String AQUALIA_WASTE_INVOICE_NUMBER = "00000000U0000002";
    private static final String AQUALIA_DOCUMENT_NUMBER = "00000000P0000001";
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
    private MailFilterRepository mailFilterRepository;

    @Autowired
    private MailFilterRunRepository mailFilterRunRepository;

    @Autowired
    private MailFilterExecutionRepository mailFilterExecutionRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private MailProcessorCatalog mailProcessorCatalog;

    @Autowired
    private ModuleCatalogVerifier moduleCatalogVerifier;

    @Autowired
    private TokenCipher tokenCipher;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group scope;
    private User admin;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        clearBaseDir();
        reset(googleOAuthPort, mailboxGateway);
        given(googleOAuthPort.refreshAccessToken(REFRESH_TOKEN))
                .willReturn(new OAuthTokens(ACCESS_TOKEN, null, GMAIL_READONLY));

        Group root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("invoice-proc-it-scope", root.id());
        admin = saveUserWithModules(
                "invoice-proc-it-admin@example.com", UserStatus.APPROVED, scope.id(),
                List.of(ModuleRole.ADMIN));
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
        clearBaseDir();
    }

    @Test
    void moduleInvoicesIsActiveCatalogContainsProcessorAndVerifierRuns() {
        assertThat(moduleRepository.findByCode("invoices"))
                .isPresent()
                .get()
                .satisfies(module -> {
                    assertThat(module.code()).isEqualTo("invoices");
                    assertThat(module.active()).isTrue();
                });
        assertThat(mailProcessorCatalog.findByCode(
                IberdrolaElectricityBillProcessor.CODE)).isPresent();
        assertThat(mailProcessorCatalog.findByCode(AqualiaWaterBillProcessor.CODE))
                .isPresent();
        assertThat(mailProcessorCatalog.codes())
                .contains(IberdrolaElectricityBillProcessor.CODE,
                        AqualiaWaterBillProcessor.CODE);
        assertThat(moduleCatalogVerifier).isNotNull();
        moduleCatalogVerifier.run(null);
        Module invoices = moduleRepository.findByCode("invoices").orElseThrow();
        assertThat(userModuleRoleRepository.findByUserId(admin.id()))
                .extracting(role -> role.moduleId())
                .contains(invoices.id());
    }

    @Test
    void validPdfInvoiceIsPersistedAndReprocessDoesNotDuplicate() throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-valid-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-valid-filter", null);
        MailMessageRecord message = saveMessage(account, "g-valid-1",
                "Factura Iberdrola", List.of(attachment("1.2", "factura.pdf",
                        MailAttachmentStatus.NOT_DOWNLOADED)));
        byte[] pdf = fixturePdf();
        mockDownload("g-valid-1", "1.2", "factura.pdf", pdf);

        MailFilterRun run = runAndAwait(filter);

        assertThat(run.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(run.processedCount()).isEqualTo(1);
        assertThat(run.errorCount()).isZero();
        MailFilterExecution execution = mailFilterExecutionRepository
                .find(filter.id(), message.id()).orElseThrow();
        assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(execution.attempts()).isEqualTo(1);
        assertThat(execution.lastError()).isNull();

        InvoicePage page = invoiceRepository.findPage(Set.of(scope.id()),
                new InvoiceQuery(0, 20, null, null, null, null, null));
        assertThat(page.totalElements()).isEqualTo(1);
        var saved = page.content().get(0);
        assertThat(saved.ownerGroupId()).isEqualTo(scope.id());
        assertThat(saved.invoiceNumber()).isEqualTo(FIXTURE_INVOICE_NUMBER);
        assertThat(saved.totalAmount()).isEqualByComparingTo(new BigDecimal("65.07"));
        assertThat(saved.sourceMessageId()).isEqualTo(message.id());
        assertThat(saved.sourceAttachmentId()).isNotNull();
        assertThat(saved.sourceFilterId()).isEqualTo(filter.id());
        var detail = invoiceRepository.findById(saved.id()).orElseThrow();
        assertThat(detail.lines()).hasSize(15);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ?",
                Integer.class, scope.id())).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice_line WHERE invoice_id = ?",
                Integer.class, saved.id())).isEqualTo(15);

        long reprocessRunId = readId(mockMvc.perform(post(reprocessUrl(filter.id()))
                        .param("all", "true")
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        MailFilterRun reprocessRun = awaitRunCompleted(filter.id(), reprocessRunId);
        assertThat(reprocessRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(reprocessRun.processedCount()).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ?",
                Integer.class, scope.id())).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice_line WHERE invoice_id = ?",
                Integer.class, saved.id())).isEqualTo(15);
    }

    @Test
    void generatedVariantWithJoinedLabelsAndVatVariantIsProcessedEndToEnd() throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-variant-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-variant-filter", null);
        MailMessageRecord message = saveMessage(account, "g-variant-1",
                "Factura Iberdrola variante", List.of(attachment("1.2",
                        "factura-variante.pdf", MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-variant-1", "1.2", "factura-variante.pdf",
                generatedVariantInvoicePdf("INV-HIST-042-VAR"));

        MailFilterRun run = runAndAwait(filter);

        assertThat(run.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(run.processedCount()).isEqualTo(1);
        assertThat(run.errorCount()).isZero();
        InvoicePage page = invoiceRepository.findPage(Set.of(scope.id()),
                new InvoiceQuery(0, 20, null, null, null, null, null));
        var saved = page.content().stream()
                .filter(invoice -> invoice.invoiceNumber().equals("INV-HIST-042-VAR"))
                .findFirst().orElseThrow();
        var detail = invoiceRepository.findById(saved.id()).orElseThrow();
        assertThat(detail.lines()).anySatisfy(line -> {
            assertThat(line.lineType().name()).isEqualTo("VAT");
            assertThat(line.concept()).isEqualTo("IVA (*)");
            assertThat(line.amount()).isEqualByComparingTo("11.29");
        });
    }

    @Test
    void severalPdfsInOneMessagePersistSeveralInvoices() throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-multi-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-multi-filter", null);
        MailMessageRecord message = saveMessage(account, "g-multi-1",
                "Facturas Iberdrola", List.of(
                        attachment("1.2", "factura-1.pdf",
                                MailAttachmentStatus.NOT_DOWNLOADED),
                        attachment("1.3", "factura-2.pdf",
                                MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-multi-1", "1.2", "factura-1.pdf", fixturePdf());
        mockDownload("g-multi-1", "1.3", "factura-2.pdf",
                generatedInvoicePdf("INV-PROC-MULTI-2"));
        assertThat(message.id()).isNotNull();

        MailFilterRun run = runAndAwait(filter);

        assertThat(run.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(run.errorCount()).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ?",
                Integer.class, scope.id())).isEqualTo(2);
        InvoicePage page = invoiceRepository.findPage(Set.of(scope.id()),
                new InvoiceQuery(0, 20, null, null, null, null, null));
        assertThat(page.content()).extracting(invoice -> invoice.invoiceNumber())
                .containsExactlyInAnyOrder(FIXTURE_INVOICE_NUMBER, "INV-PROC-MULTI-2");
        var generated = page.content().stream()
                .filter(invoice -> invoice.invoiceNumber().equals("INV-PROC-MULTI-2"))
                .findFirst().orElseThrow();
        var detail = invoiceRepository.findById(generated.id()).orElseThrow();
        assertThat(detail.lines()).hasSizeGreaterThanOrEqualTo(3);
        assertThat(detail.lines()).extracting(line -> line.lineType().name())
                .contains("SUBTOTAL", "VAT", "INVOICE_TOTAL");
    }

    @Test
    void aqualiaValidPdfPersistsWaterAndWasteInvoicesWithDetailAndReprocessDoesNotDuplicate()
            throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-aqualia-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-aqualia-filter", null,
                AqualiaWaterBillProcessor.CODE);
        MailMessageRecord message = saveMessage(account, "g-aqualia-1",
                "Factura Aqualia", List.of(attachment("1.2", "aqualia.pdf",
                        MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-aqualia-1", "1.2", "aqualia.pdf", aqualiaFixturePdf());
        assertThat(message.id()).isNotNull();

        MailFilterRun run = runAndAwait(filter);

        assertThat(run.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(run.processedCount()).isEqualTo(1);
        assertThat(run.errorCount()).isZero();
        MailFilterExecution execution = mailFilterExecutionRepository
                .find(filter.id(), message.id()).orElseThrow();
        assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(execution.lastError()).isNull();

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ? AND "
                        + "supplier_code = 'AQUALIA' AND document_number = ?",
                Integer.class, scope.id(), AQUALIA_DOCUMENT_NUMBER)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ? AND "
                        + "invoice_type = 'WATER' AND invoice_number = ? AND "
                        + "payment_total_amount = 68.40 AND source_message_id = ?",
                Integer.class, scope.id(), AQUALIA_WATER_INVOICE_NUMBER, message.id()))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ? AND "
                        + "invoice_type = 'WASTE' AND invoice_number = ? AND "
                        + "payment_total_amount = 68.40 AND source_message_id = ?",
                Integer.class, scope.id(), AQUALIA_WASTE_INVOICE_NUMBER, message.id()))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT source_attachment_id) FROM invoice "
                        + "WHERE owner_group_id = ? AND document_number = ?",
                Integer.class, scope.id(), AQUALIA_DOCUMENT_NUMBER)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM water_invoice_detail d JOIN invoice i "
                        + "ON i.id = d.invoice_id WHERE i.owner_group_id = ?",
                Integer.class, scope.id())).isEqualTo(1);

        Long waterId = jdbcTemplate.queryForObject(
                "SELECT id FROM invoice WHERE owner_group_id = ? AND invoice_type = 'WATER' "
                        + "AND invoice_number = ?",
                Long.class, scope.id(), AQUALIA_WATER_INVOICE_NUMBER);
        Long wasteId = jdbcTemplate.queryForObject(
                "SELECT id FROM invoice WHERE owner_group_id = ? AND invoice_type = 'WASTE' "
                        + "AND invoice_number = ?",
                Long.class, scope.id(), AQUALIA_WASTE_INVOICE_NUMBER);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice_line WHERE invoice_id = ?",
                Integer.class, waterId)).isEqualTo(7);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice_line WHERE invoice_id = ?",
                Integer.class, wasteId)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT line_type FROM invoice_line WHERE invoice_id = ? AND "
                        + "line_type = 'TOTAL_TO_PAY'",
                String.class, waterId)).isEqualTo("TOTAL_TO_PAY");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice_line WHERE line_type = 'TOTAL_TO_PAY' "
                        + "AND invoice_id IN (?, ?)",
                Integer.class, waterId, wasteId)).isEqualTo(1);
        var waterDetail = invoiceRepository.findById(waterId).orElseThrow();
        assertThat(waterDetail.waterDetail()).isNotNull();
        assertThat(waterDetail.waterDetail().meterNumber()).isEqualTo("H22VA000001");
        assertThat(waterDetail.lines()).hasSize(7);
        assertThat(invoiceRepository.findById(wasteId).orElseThrow().waterDetail()).isNull();

        long reprocessRunId = readId(mockMvc.perform(post(reprocessUrl(filter.id()))
                        .param("all", "true")
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        MailFilterRun reprocessRun = awaitRunCompleted(filter.id(), reprocessRunId);
        assertThat(reprocessRun.result()).isEqualTo(MailFilterRunResult.SUCCESS);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ?",
                Integer.class, scope.id())).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice_line il JOIN invoice i "
                        + "ON i.id = il.invoice_id WHERE i.owner_group_id = ?",
                Integer.class, scope.id())).isEqualTo(9);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM water_invoice_detail d JOIN invoice i "
                        + "ON i.id = d.invoice_id WHERE i.owner_group_id = ?",
                Integer.class, scope.id())).isEqualTo(1);
    }

    @Test
    void aqualiaEncryptedPdfUsesFilterPasswordEncryptedAtRestAndDecryptedForProcessor()
            throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-aq-pass-account",
                MailAccountStatus.CONNECTED);
        String encryptedPassword = tokenCipher.encrypt(SECRET_PASSWORD);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-aq-pass-filter", encryptedPassword,
                AqualiaWaterBillProcessor.CODE);
        MailMessageRecord message = saveMessage(account, "g-aq-pass-1",
                "Factura Aqualia cifrada", List.of(attachment("1.2", "cifrada.pdf",
                        MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-aq-pass-1", "1.2", "cifrada.pdf",
                encryptedPdf(aqualiaFixturePdf(), SECRET_PASSWORD));
        assertThat(message.id()).isNotNull();

        String stored = jdbcTemplate.queryForObject(
                "SELECT processor_password_encrypted FROM mail_filter WHERE id = ?",
                String.class, filter.id());
        assertThat(stored).isNotBlank().isNotEqualTo(SECRET_PASSWORD)
                .doesNotContain(SECRET_PASSWORD);

        Logger logger = (Logger) LoggerFactory.getLogger("com.apphouse");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            MailFilterRun run = runAndAwait(filter);

            assertThat(run.result()).isEqualTo(MailFilterRunResult.SUCCESS);
            assertThat(run.errorCount()).isZero();
            MailFilterExecution execution = mailFilterExecutionRepository
                    .find(filter.id(), message.id()).orElseThrow();
            assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
            assertThat(execution.lastError()).isNull();
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ? AND "
                            + "document_number = ?",
                    Integer.class, scope.id(), AQUALIA_DOCUMENT_NUMBER)).isEqualTo(2);

            assertThat(appender.list).isNotEmpty();
            for (ILoggingEvent event : appender.list) {
                assertThat(event.getFormattedMessage())
                        .doesNotContain(SECRET_PASSWORD)
                        .doesNotContain(stored);
                IThrowableProxy throwable = event.getThrowableProxy();
                if (throwable != null) {
                    assertThat(String.valueOf(throwable.getMessage()))
                            .doesNotContain(SECRET_PASSWORD)
                            .doesNotContain(stored);
                }
            }

            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id())
                            .with(user(admin.email())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasProcessorPassword").value(true))
                    .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                            .doesNotContain(SECRET_PASSWORD)
                            .doesNotContain(stored));

            List<Map<String, Object>> audits = jdbcTemplate.queryForList(
                    "SELECT previous_value, new_value::text AS next_value FROM audit_log "
                            + "WHERE entity_type = 'MAIL_FILTER' AND entity_id = ? "
                            + "ORDER BY id", filter.id());
            for (Map<String, Object> audit : audits) {
                assertThat(audit.toString())
                        .doesNotContain(SECRET_PASSWORD)
                        .doesNotContain(stored);
            }
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void aqualiaIsolatedFailureKeepsValidDocumentAndReportsFirstReason() throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-aq-isolated-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-aq-isolated-filter", null,
                AqualiaWaterBillProcessor.CODE);
        MailMessageRecord message = saveMessage(account, "g-aq-isolated-1",
                "Factura Aqualia con adjunto roto", List.of(
                        attachment("1.2", "aqualia.pdf",
                                MailAttachmentStatus.NOT_DOWNLOADED),
                        attachment("1.3", "rota.pdf",
                                MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-aq-isolated-1", "1.2", "aqualia.pdf", aqualiaFixturePdf());
        mockDownload("g-aq-isolated-1", "1.3", "rota.pdf",
                "esto no es un pdf".getBytes(StandardCharsets.UTF_8));
        assertThat(message.id()).isNotNull();

        MailFilterRun run = runAndAwait(filter);

        assertThat(run.result()).isEqualTo(MailFilterRunResult.FAILED);
        assertThat(run.errorCount()).isEqualTo(1);
        MailFilterExecution execution = mailFilterExecutionRepository
                .find(filter.id(), message.id()).orElseThrow();
        assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(execution.lastError())
                .isEqualTo(AqualiaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ? AND "
                        + "document_number = ?",
                Integer.class, scope.id(), AQUALIA_DOCUMENT_NUMBER)).isEqualTo(2);
    }

    @Test
    void aqualiaTotalsMismatchPersistsNothing() throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-aq-mismatch-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-aq-mismatch-filter", null,
                AqualiaWaterBillProcessor.CODE);
        MailMessageRecord message = saveMessage(account, "g-aq-mismatch-1",
                "Factura Aqualia incoherente", List.of(attachment("1.2", "aqualia.pdf",
                        MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-aq-mismatch-1", "1.2", "aqualia.pdf",
                replacePdfText(aqualiaFixturePdf(), "68,40", "60,40"));
        assertThat(message.id()).isNotNull();

        MailFilterRun run = runAndAwait(filter);

        assertThat(run.result()).isEqualTo(MailFilterRunResult.FAILED);
        MailFilterExecution execution = mailFilterExecutionRepository
                .find(filter.id(), message.id()).orElseThrow();
        assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(execution.lastError())
                .isEqualTo(AqualiaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ?",
                Integer.class, scope.id())).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM water_invoice_detail d JOIN invoice i "
                        + "ON i.id = d.invoice_id WHERE i.owner_group_id = ?",
                Integer.class, scope.id())).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice_line il JOIN invoice i ON i.id = il.invoice_id "
                        + "WHERE i.owner_group_id = ?",
                Integer.class, scope.id())).isZero();
    }

    @Test
    void aqualiaLogsResponsesAndAuditNeverExposeSecretsPersonalDataAmountsOrContent()
            throws Exception {
        String subjectMarker = "TOPSECRET-AQUALIA-SUBJECT-041";
        String senderMarker = "topsecret-aqualia-041@example.com";
        String filenameMarker = "TOPSECRET-AQUALIA-041.pdf";
        String storedPassword = tokenCipher.encrypt(SECRET_PASSWORD);
        MailAccount account = saveAccount("invoice-proc-it-aq-logs-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-aq-logs-filter", storedPassword,
                AqualiaWaterBillProcessor.CODE);
        MailMessageRecord message = saveMessage(account, "g-aq-logs-1",
                subjectMarker + " Factura", senderMarker,
                List.of(attachment("1.2", filenameMarker,
                        MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-aq-logs-1", "1.2", filenameMarker, aqualiaFixturePdf());
        assertThat(message.id()).isNotNull();

        Logger logger = (Logger) LoggerFactory.getLogger("com.apphouse");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            MailFilterRun run = runAndAwait(filter);
            assertThat(run.result()).isEqualTo(MailFilterRunResult.SUCCESS);

            long reprocessRunId = readId(mockMvc.perform(post(reprocessUrl(filter.id()))
                            .param("all", "true")
                            .with(user(admin.email())).with(csrf()))
                    .andExpect(status().isAccepted())
                    .andReturn());
            MailFilterRun reprocessed = awaitRunCompleted(filter.id(), reprocessRunId);
            assertThat(reprocessed.result()).isEqualTo(MailFilterRunResult.SUCCESS);

            assertThat(appender.list).isNotEmpty();
            for (ILoggingEvent event : appender.list) {
                assertNoAqualiaSecrets(event.getFormattedMessage(), subjectMarker,
                        senderMarker, filenameMarker, storedPassword);
                IThrowableProxy throwable = event.getThrowableProxy();
                if (throwable != null) {
                    assertNoAqualiaSecrets(String.valueOf(throwable.getMessage()), subjectMarker,
                            senderMarker, filenameMarker, storedPassword);
                }
            }

            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id())
                            .with(user(admin.email())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasProcessorPassword").value(true))
                    .andExpect(result -> assertNoAqualiaSecretsInResponse(
                            result.getResponse().getContentAsString(), filenameMarker,
                            storedPassword));
            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                            .with(user(admin.email())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].lastError").value(nullValue()))
                    .andExpect(result -> assertNoAqualiaSecretsInResponse(
                            result.getResponse().getContentAsString(), filenameMarker,
                            storedPassword));
            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/runs")
                            .with(user(admin.email())))
                    .andExpect(status().isOk())
                    .andExpect(result -> assertNoAqualiaSecretsInResponse(
                            result.getResponse().getContentAsString(), filenameMarker,
                            storedPassword));
            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/summary")
                            .with(user(admin.email())))
                    .andExpect(status().isOk())
                    .andExpect(result -> assertNoAqualiaSecretsInResponse(
                            result.getResponse().getContentAsString(), filenameMarker,
                            storedPassword));

            List<Map<String, Object>> audits = jdbcTemplate.queryForList(
                    "SELECT action, previous_value, new_value::text AS next_value "
                            + "FROM audit_log WHERE entity_type = 'MAIL_FILTER' "
                            + "AND entity_id = ? ORDER BY id", filter.id());
            assertThat(audits).isNotEmpty();
            for (Map<String, Object> audit : audits) {
                assertNoAqualiaSecrets(audit.toString(), subjectMarker, senderMarker,
                        filenameMarker, storedPassword);
            }
            List<Map<String, Object>> allAudits = jdbcTemplate.queryForList(
                    "SELECT entity_type, previous_value, new_value::text AS next_value "
                            + "FROM audit_log WHERE entity_id IN (?, ?) ORDER BY id",
                    filter.id(), message.id());
            for (Map<String, Object> audit : allAudits) {
                assertNoAqualiaSecrets(audit.toString(), subjectMarker, senderMarker,
                        filenameMarker, storedPassword);
            }
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void isolatedFailureKeepsValidInvoiceAndReportsFirstReason() throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-isolated-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-isolated-filter", null);
        MailMessageRecord message = saveMessage(account, "g-isolated-1",
                "Factura con adjunto roto", List.of(
                        attachment("1.2", "valida.pdf",
                                MailAttachmentStatus.NOT_DOWNLOADED),
                        attachment("1.3", "rota.pdf",
                                MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-isolated-1", "1.2", "valida.pdf", fixturePdf());
        mockDownload("g-isolated-1", "1.3", "rota.pdf",
                "esto no es un pdf".getBytes(StandardCharsets.UTF_8));
        assertThat(message.id()).isNotNull();

        MailFilterRun run = runAndAwait(filter);

        assertThat(run.result()).isEqualTo(MailFilterRunResult.FAILED);
        assertThat(run.errorCount()).isEqualTo(1);
        MailFilterExecution execution = mailFilterExecutionRepository
                .find(filter.id(), message.id()).orElseThrow();
        assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(execution.lastError())
                .isEqualTo(IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ?",
                Integer.class, scope.id())).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT invoice_number FROM invoice WHERE owner_group_id = ?",
                String.class, scope.id())).isEqualTo(FIXTURE_INVOICE_NUMBER);
    }

    @Test
    void encryptedPdfUsesFilterPasswordEncryptedAtRestAndDecryptedForProcessor()
            throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-pass-account",
                MailAccountStatus.CONNECTED);
        String encryptedPassword = tokenCipher.encrypt(SECRET_PASSWORD);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-pass-filter", encryptedPassword);
        MailMessageRecord message = saveMessage(account, "g-pass-1",
                "Factura cifrada", List.of(attachment("1.2", "cifrada.pdf",
                        MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-pass-1", "1.2", "cifrada.pdf",
                encryptedPdf(fixturePdf(), SECRET_PASSWORD));
        assertThat(message.id()).isNotNull();

        String stored = jdbcTemplate.queryForObject(
                "SELECT processor_password_encrypted FROM mail_filter WHERE id = ?",
                String.class, filter.id());
        assertThat(stored).isNotBlank().isNotEqualTo(SECRET_PASSWORD)
                .doesNotContain(SECRET_PASSWORD);
        assertThat(tokenCipher.decrypt(stored)).isEqualTo(SECRET_PASSWORD);
        assertThat(filter.toString()).doesNotContain(SECRET_PASSWORD).doesNotContain(stored);

        Logger logger = (Logger) LoggerFactory.getLogger("com.apphouse");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            MailFilterRun run = runAndAwait(filter);

            assertThat(run.result()).isEqualTo(MailFilterRunResult.SUCCESS);
            assertThat(run.errorCount()).isZero();
            MailFilterExecution execution = mailFilterExecutionRepository
                    .find(filter.id(), message.id()).orElseThrow();
            assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
            assertThat(execution.lastError()).isNull();
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ?",
                    Integer.class, scope.id())).isEqualTo(1);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT invoice_number FROM invoice WHERE owner_group_id = ?",
                    String.class, scope.id())).isEqualTo(FIXTURE_INVOICE_NUMBER);

            assertThat(appender.list).isNotEmpty();
            for (ILoggingEvent event : appender.list) {
                assertThat(event.getFormattedMessage())
                        .doesNotContain(SECRET_PASSWORD)
                        .doesNotContain(stored);
                IThrowableProxy throwable = event.getThrowableProxy();
                if (throwable != null) {
                    assertThat(String.valueOf(throwable.getMessage()))
                            .doesNotContain(SECRET_PASSWORD)
                            .doesNotContain(stored);
                }
            }

            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id())
                            .with(user(admin.email())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasProcessorPassword").value(true))
                    .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                            .doesNotContain(SECRET_PASSWORD)
                            .doesNotContain(stored));

            List<Map<String, Object>> audits = jdbcTemplate.queryForList(
                    "SELECT previous_value, new_value::text AS next_value FROM audit_log "
                            + "WHERE entity_type = 'MAIL_FILTER' AND entity_id = ? "
                            + "ORDER BY id", filter.id());
            for (Map<String, Object> audit : audits) {
                assertThat(audit.toString())
                        .doesNotContain(SECRET_PASSWORD)
                        .doesNotContain(stored);
            }
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void encryptedPdfWithoutFilterPasswordFailsWithPasswordRequired() throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-nopass-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-nopass-filter", null);
        MailMessageRecord message = saveMessage(account, "g-nopass-1",
                "Factura cifrada sin clave", List.of(attachment("1.2", "cifrada.pdf",
                        MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-nopass-1", "1.2", "cifrada.pdf",
                encryptedPdf(fixturePdf(), SECRET_PASSWORD));
        assertThat(message.id()).isNotNull();

        MailFilterRun run = runAndAwait(filter);

        assertThat(run.result()).isEqualTo(MailFilterRunResult.FAILED);
        MailFilterExecution execution = mailFilterExecutionRepository
                .find(filter.id(), message.id()).orElseThrow();
        assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(execution.lastError())
                .isEqualTo(IberdrolaInvoiceFailureReasons.PDF_PASSWORD_REQUIRED);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ?",
                Integer.class, scope.id())).isZero();
    }

    @Test
    void encryptedPdfWithWrongFilterPasswordFailsWithPasswordInvalid() throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-wrong-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-wrong-filter",
                tokenCipher.encrypt("contrasena-equivocada"));
        MailMessageRecord message = saveMessage(account, "g-wrong-1",
                "Factura cifrada clave incorrecta", List.of(attachment("1.2",
                        "cifrada.pdf", MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-wrong-1", "1.2", "cifrada.pdf",
                encryptedPdf(fixturePdf(), SECRET_PASSWORD));
        assertThat(message.id()).isNotNull();

        MailFilterRun run = runAndAwait(filter);

        assertThat(run.result()).isEqualTo(MailFilterRunResult.FAILED);
        MailFilterExecution execution = mailFilterExecutionRepository
                .find(filter.id(), message.id()).orElseThrow();
        assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(execution.lastError())
                .isEqualTo(IberdrolaInvoiceFailureReasons.PDF_PASSWORD_INVALID);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ?",
                Integer.class, scope.id())).isZero();
    }

    @Test
    void encryptedPdfWithUndecryptableFilterPasswordFailsWithPasswordUnavailable()
            throws Exception {
        MailAccount account = saveAccount("invoice-proc-it-unavail-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-unavail-filter",
                "no-es-un-cifrado-valido");
        MailMessageRecord message = saveMessage(account, "g-unavail-1",
                "Factura cifrada clave no disponible", List.of(attachment("1.2",
                        "cifrada.pdf", MailAttachmentStatus.NOT_DOWNLOADED)));
        mockDownload("g-unavail-1", "1.2", "cifrada.pdf",
                encryptedPdf(fixturePdf(), SECRET_PASSWORD));
        assertThat(message.id()).isNotNull();

        Logger logger = (Logger) LoggerFactory.getLogger("com.apphouse");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            MailFilterRun run = runAndAwait(filter);

            assertThat(run.result()).isEqualTo(MailFilterRunResult.FAILED);
            MailFilterExecution execution = mailFilterExecutionRepository
                    .find(filter.id(), message.id()).orElseThrow();
            assertThat(execution.status()).isEqualTo(MailFilterExecutionStatus.ERROR);
            assertThat(execution.lastError())
                    .isEqualTo(IberdrolaInvoiceFailureReasons.PROCESSOR_PASSWORD_UNAVAILABLE);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM invoice WHERE owner_group_id = ?",
                    Integer.class, scope.id())).isZero();
            assertThat(appender.list).anySatisfy(event ->
                    assertThat(event.getFormattedMessage())
                            .contains("filterId=" + filter.id()));
            for (ILoggingEvent event : appender.list) {
                assertThat(event.getFormattedMessage()).doesNotContain("no-es-un-cifrado-valido");
                IThrowableProxy throwable = event.getThrowableProxy();
                if (throwable != null) {
                    assertThat(String.valueOf(throwable.getMessage()))
                            .doesNotContain("no-es-un-cifrado-valido");
                }
            }
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void logsResponsesAndAuditNeverExposePasswordPersonalDataAmountsOrAttachmentContent()
            throws Exception {
        String subjectMarker = "TOPSECRET-FACTURA-SUBJECT-040";
        String senderMarker = "topscret-factura-040@example.com";
        String filenameMarker = "TOPSECRET-FACTURA-040.pdf";
        String contentMarker = "TOPSECRET-PDF-CONTENT-040";
        MailAccount account = saveAccount("invoice-proc-it-logs-account",
                MailAccountStatus.CONNECTED);
        MailFilter filter = saveActiveFilterWithPassword(
                account, "invoice-proc-it-logs-filter",
                tokenCipher.encrypt(SECRET_PASSWORD));
        MailMessageRecord message = saveMessage(account, "g-logs-1",
                subjectMarker + " Factura", senderMarker, List.of(attachment("1.2", filenameMarker,
                        MailAttachmentStatus.NOT_DOWNLOADED)));
        byte[] pdf = fixturePdf();
        mockDownload("g-logs-1", "1.2", filenameMarker, pdf);
        assertThat(message.id()).isNotNull();
        assertThat(contentMarker).isNotBlank();

        Logger logger = (Logger) LoggerFactory.getLogger("com.apphouse");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            MailFilterRun run = runAndAwait(filter);
            assertThat(run.result()).isEqualTo(MailFilterRunResult.SUCCESS);

            long reprocessRunId = readId(mockMvc.perform(post(reprocessUrl(filter.id()))
                            .param("all", "true")
                            .with(user(admin.email())).with(csrf()))
                    .andExpect(status().isAccepted())
                    .andReturn());
            MailFilterRun reprocessed = awaitRunCompleted(filter.id(), reprocessRunId);
            assertThat(reprocessed.result()).isEqualTo(MailFilterRunResult.SUCCESS);

            assertThat(appender.list).isNotEmpty();
            for (ILoggingEvent event : appender.list) {
                assertNoSecrets(event.getFormattedMessage(), subjectMarker, senderMarker,
                        filenameMarker);
                IThrowableProxy throwable = event.getThrowableProxy();
                if (throwable != null) {
                    assertNoSecrets(String.valueOf(throwable.getMessage()), subjectMarker,
                            senderMarker, filenameMarker);
                }
            }

            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id())
                            .with(user(admin.email())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasProcessorPassword").value(true))
                    .andExpect(result -> assertNoProcessorSecretsInResponse(
                            result.getResponse().getContentAsString(), filenameMarker));
            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/executions")
                            .with(user(admin.email())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].lastError").value(nullValue()))
                    .andExpect(result -> assertNoProcessorSecretsInResponse(
                            result.getResponse().getContentAsString(), filenameMarker));
            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/runs")
                            .with(user(admin.email())))
                    .andExpect(status().isOk())
                    .andExpect(result -> assertNoProcessorSecretsInResponse(
                            result.getResponse().getContentAsString(), filenameMarker));
            mockMvc.perform(get("/api/v1/mail-filters/" + filter.id() + "/summary")
                            .with(user(admin.email())))
                    .andExpect(status().isOk())
                    .andExpect(result -> assertNoProcessorSecretsInResponse(
                            result.getResponse().getContentAsString(), filenameMarker));

            List<Map<String, Object>> audits = jdbcTemplate.queryForList(
                    "SELECT action, previous_value, new_value::text AS next_value "
                            + "FROM audit_log WHERE entity_type = 'MAIL_FILTER' "
                            + "AND entity_id = ? ORDER BY id", filter.id());
            assertThat(audits).isNotEmpty();
            for (Map<String, Object> audit : audits) {
                assertNoSecrets(audit.toString(), subjectMarker, senderMarker, filenameMarker);
            }
            List<Map<String, Object>> allAudits = jdbcTemplate.queryForList(
                    "SELECT entity_type, previous_value, new_value::text AS next_value "
                            + "FROM audit_log WHERE entity_id IN (?, ?) ORDER BY id",
                    filter.id(), message.id());
            for (Map<String, Object> audit : allAudits) {
                assertNoSecrets(audit.toString(), subjectMarker, senderMarker, filenameMarker);
            }
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    private void assertNoProcessorSecretsInResponse(String value, String filenameMarker) {
        // The execution listing contract intentionally returns subject/sender metadata; it must
        // never include the processor password, attachment content/filename or invoice data.
        assertThat(value)
                .doesNotContain(SECRET_PASSWORD)
                .doesNotContain(filenameMarker)
                .doesNotContain("TITULAR ANONIMO")
                .doesNotContain("CALLE EJEMPLO")
                .doesNotContain("65,07")
                .doesNotContain("65.07")
                .doesNotContain(FIXTURE_INVOICE_NUMBER);
    }

    private void assertNoSecrets(
            String value, String subjectMarker, String senderMarker, String filenameMarker) {
        assertThat(value)
                .doesNotContain(SECRET_PASSWORD)
                .doesNotContain(subjectMarker)
                .doesNotContain(senderMarker)
                .doesNotContain(filenameMarker)
                .doesNotContain("TITULAR ANONIMO")
                .doesNotContain("CALLE EJEMPLO")
                .doesNotContain("65,07")
                .doesNotContain("65.07")
                .doesNotContain(FIXTURE_INVOICE_NUMBER);
    }

    private void assertNoAqualiaSecretsInResponse(
            String value, String filenameMarker, String storedPassword) {
        assertThat(value)
                .doesNotContain(SECRET_PASSWORD)
                .doesNotContain(storedPassword)
                .doesNotContain(filenameMarker)
                .doesNotContain("TITULAR ANONIMO DE PRUEBA")
                .doesNotContain("CALLE EJEMPLO")
                .doesNotContain("H22VA000001")
                .doesNotContain("24,40")
                .doesNotContain("24.40")
                .doesNotContain("68,40")
                .doesNotContain("68.40")
                .doesNotContain(AQUALIA_WATER_INVOICE_NUMBER)
                .doesNotContain(AQUALIA_WASTE_INVOICE_NUMBER)
                .doesNotContain(AQUALIA_DOCUMENT_NUMBER);
    }

    private void assertNoAqualiaSecrets(
            String value,
            String subjectMarker,
            String senderMarker,
            String filenameMarker,
            String storedPassword) {
        assertNoAqualiaSecretsInResponse(value, filenameMarker, storedPassword);
        assertThat(value)
                .doesNotContain(subjectMarker)
                .doesNotContain(senderMarker);
    }

    private void mockDownload(String gmailId, String partId, String filename, byte[] content) {
        given(mailboxGateway.downloadAttachment(ACCESS_TOKEN, gmailId, partId))
                .willReturn(new MailAttachment(filename, "application/pdf", content));
    }

    private MailFilterRun runAndAwait(MailFilter filter) throws Exception {
        long runId = readId(mockMvc.perform(post(runUrl(filter.id()))
                        .with(user(admin.email())).with(csrf()))
                .andExpect(status().isAccepted())
                .andReturn());
        return awaitRunCompleted(filter.id(), runId);
    }

    private MailFilterRun awaitRunCompleted(Long filterId, long runId) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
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

    private MailFilter saveActiveFilterWithPassword(
            MailAccount account, String name, String encryptedPassword) {
        return saveActiveFilterWithPassword(
                account, name, encryptedPassword, IberdrolaElectricityBillProcessor.CODE);
    }

    private MailFilter saveActiveFilterWithPassword(
            MailAccount account, String name, String encryptedPassword, String processorCode) {
        String subjectContains = "Factura";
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
                        processorCode,
                        5,
                        NOW,
                        encryptedPassword)
                .activate());
    }

    private MailAccount saveAccount(String name, MailAccountStatus status) {
        return mailAccountRepository.save(new MailAccount(
                null,
                name,
                name + "@example.com",
                null,
                scope.id(),
                status,
                status == MailAccountStatus.CONNECTED ? tokenCipher.encrypt(REFRESH_TOKEN) : null,
                status == MailAccountStatus.CONNECTED ? NOW : null,
                null,
                null,
                NOW,
                0));
    }

    private MailMessageRecord saveMessage(
            MailAccount account,
            String gmailId,
            String subject,
            List<MailAttachmentRecord> attachments) {
        return saveMessage(account, gmailId, subject, "sender@example.com", attachments);
    }

    private MailMessageRecord saveMessage(
            MailAccount account,
            String gmailId,
            String subject,
            String sender,
            List<MailAttachmentRecord> attachments) {
        return mailMessageRepository.saveMessageWithAttachments(
                new MailMessageRecord(
                        null,
                        account.id(),
                        gmailId,
                        "thread-" + gmailId,
                        sender,
                        List.of("dest@example.com"),
                        subject,
                        NOW,
                        NOW,
                        !attachments.isEmpty(),
                        "snippet-" + gmailId),
                attachments);
    }

    private static MailAttachmentRecord attachment(
            String partId, String filename, MailAttachmentStatus status) {
        return new MailAttachmentRecord(
                null, null, partId, null, filename, "application/pdf", 64L,
                null, null, status, null, null);
    }

    private User saveUserWithModules(
            String email, UserStatus status, Long groupId, List<ModuleRole> roles) {
        User user = userRepository.save(new User(
                null, email, "Test", "User", status, groupId, NOW,
                status == UserStatus.APPROVED ? NOW : null, null));
        List<Module> modules = List.of(
                moduleRepository.findByCode("mail-filters").orElseThrow(),
                moduleRepository.findByCode("invoices").orElseThrow());
        for (Module module : modules) {
            for (ModuleRole role : roles) {
                userModuleRoleRepository.save(new UserModuleRole(user.id(), module.id(), role));
            }
        }
        return user;
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM invoice WHERE owner_group_id IN "
                + "(SELECT id FROM app_group WHERE name LIKE 'invoice-proc-it-%')");
        jdbcTemplate.update("DELETE FROM shedlock WHERE name IN ("
                + "SELECT 'mail-filter-run-' || id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'invoice-proc-it-%'))");
        jdbcTemplate.update("DELETE FROM mail_filter_execution WHERE filter_id IN "
                + "(SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'invoice-proc-it-%'))");
        jdbcTemplate.update("DELETE FROM mail_filter_run WHERE filter_id IN "
                + "(SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'invoice-proc-it-%'))");
        jdbcTemplate.update("DELETE FROM audit_log WHERE entity_type = 'MAIL_FILTER' "
                + "AND entity_id IN (SELECT id FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'invoice-proc-it-%'))");
        jdbcTemplate.update("DELETE FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'invoice-proc-it-%')");
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'invoice-proc-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'invoice-proc-it-%'");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'invoice-proc-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'invoice-proc-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'invoice-proc-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }

    private static byte[] fixturePdf() throws IOException {
        try (InputStream stream = InvoiceProcessingIntegrationTest.class
                .getResourceAsStream("/invoices/iberdrola-sample-anonymized.pdf")) {
            assertThat(stream).as("fixture PDF anonimizado").isNotNull();
            return stream.readAllBytes();
        }
    }

    private static byte[] aqualiaFixturePdf() throws IOException {
        try (InputStream stream = InvoiceProcessingIntegrationTest.class
                .getResourceAsStream("/invoices/aqualia-sample-anonymized.pdf")) {
            assertThat(stream).as("fixture PDF anonimizado de Aqualia").isNotNull();
            return stream.readAllBytes();
        }
    }

    private static byte[] replacePdfText(byte[] pdf, String from, String to)
            throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf);
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            boolean replaced = false;
            for (PDPage page : document.getPages()) {
                Iterator<PDStream> streams = page.getContentStreams();
                while (streams.hasNext()) {
                    PDStream stream = streams.next();
                    byte[] content;
                    try (InputStream in = stream.createInputStream()) {
                        content = in.readAllBytes();
                    }
                    String text = new String(content, StandardCharsets.ISO_8859_1);
                    String updated = replacePdfMarker(text, from, to);
                    if (!updated.equals(text)) {
                        try (OutputStream os = stream.createOutputStream()) {
                            os.write(updated.getBytes(StandardCharsets.ISO_8859_1));
                        }
                        replaced = true;
                    }
                }
            }
            assertThat(replaced).as("PDF text marker replaced").isTrue();
            document.save(out);
            return out.toByteArray();
        }
    }

    private static String replacePdfMarker(String text, String from, String to) {
        if (text.contains(from)) {
            return text.replace(from, to);
        }
        HexFormat hex = HexFormat.of().withUpperCase();
        String fromHex = hex.formatHex(from.getBytes(StandardCharsets.ISO_8859_1));
        String toHex = hex.formatHex(to.getBytes(StandardCharsets.ISO_8859_1));
        if (text.contains(fromHex)) {
            return text.replace(fromHex, toHex);
        }
        if (text.contains(fromHex.toLowerCase(java.util.Locale.ROOT))) {
            return text.replace(
                    fromHex.toLowerCase(java.util.Locale.ROOT),
                    toHex.toLowerCase(java.util.Locale.ROOT));
        }
        return text;
    }

    private static byte[] encryptedPdf(byte[] pdf, String userPassword) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf);
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            StandardProtectionPolicy policy = new StandardProtectionPolicy(
                    "owner-secret", userPassword, new AccessPermission());
            policy.setEncryptionKeyLength(128);
            document.protect(policy);
            document.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] generatedInvoicePdf(String invoiceNumber) throws IOException {
        return generatedInvoicePdf(invoiceNumber, false);
    }

    private static byte[] generatedVariantInvoicePdf(String invoiceNumber) throws IOException {
        return generatedInvoicePdf(invoiceNumber, true);
    }

    private static byte[] generatedInvoicePdf(String invoiceNumber, boolean variant)
            throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDPage page1 = new PDPage(PDRectangle.A4);
            document.addPage(page1);
            try (PDPageContentStream stream = new PDPageContentStream(document, page1)) {
                float height = page1.getMediaBox().getHeight();
                writeTop(stream, font, 60, 103, height, "FACTURA DE");
                writeTop(stream, font, 72, 103, height, "ELECTRICIDAD");
                writeTop(stream, font, 84, 103, height, "IBERDROLA CLIENTES, S.A.U.");
                writeTop(stream, font, 120, 40, height, "Titular");
                writeTop(stream, font, 132, 40, height, "TITULAR ANONIMO DE PRUEBA");
                writeTop(stream, font, 150, 40, height, "Potencia punta: 8 kW");
                writeTop(stream, font, 162, 40, height, "Potencia valle: 8 kW");
                writeTop(stream, font, 180, 40, height, "Direccion de suministro:");
                writeTop(stream, font, 192, 40, height,
                        "CALLE EJEMPLO 135, 28000 MADRID, ESPANA");
                writeTop(stream, font, 210, 40, height, "Plan A Tu Medida Contratado:");
                writeTop(stream, font, 228, 40, height, "No DE CONTRATO: 423025599");
                // (label kept accent-free to match parser normalisation)
                writeTop(stream, font, 246, 40, height, "RESUMEN DE FACTURA");
                if (variant) {
                    writeTop(stream, font, 264, 40, height,
                            "PERIODO DE FACTURACION: 22/10/2026 - 22/11/2026"
                                    + " No FACTURA: " + invoiceNumber);
                } else {
                    writeTop(stream, font, 264, 40, height,
                            "PERIODO DE FACTURACION: 22/10/2026 - 22/11/2026");
                    writeTop(stream, font, 282, 40, height,
                            "No FACTURA: " + invoiceNumber);
                }
                writeTop(stream, font, 300, 40, height, "DIAS FACTURADOS: 31");
                writeTop(stream, font, 318, 40, height,
                        "FECHA DE EMISION: 25 de noviembre de 2026");
                writeRowTop(stream, font, 336, height, "ENERGIA", "44,51 €");
                writeRowTop(stream, font, 348, height, "DESCUENTOS ENERGIA", "-0,44 €");
                writeRowTop(stream, font, 360, height, "CARGOS NORMATIVOS", "0,77 €");
                writeRowTop(stream, font, 372, height, "SERVICIOS Y OTROS CONCEPTOS",
                        "8,94 €");
                writeRowTop(stream, font, 384, height, "IVA", "11,29 €");
                writeRowTop(stream, font, 396, height, "TOTAL", "65,07 €");
                writeTop(stream, font, 414, 40, height,
                        "FECHA PREVISTA DE COBRO: 03/12/2026");
            }
            PDPage page2 = new PDPage(PDRectangle.A4);
            document.addPage(page2);
            try (PDPageContentStream stream = new PDPageContentStream(document, page2)) {
                float height = page2.getMediaBox().getHeight();
                writeTop(stream, font, 60, 50, height, "DETALLE DE FACTURA");
                writeRowTop(stream, font, 88, height, "IMPORTE TOTAL", "53,78 €");
                writeRowTop(stream, font, 104, height, variant ? "IVA (*)" : "IVA",
                        "11,29 €");
                writeRowTop(stream, font, 120, height, "TOTAL IMPORTE FACTURA", "65,07 €");
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    private static void writeRowTop(
            PDPageContentStream stream, PDType1Font font, float topY, float height,
            String label, String amount) throws IOException {
        writeTop(stream, font, topY, 50, height, label);
        writeTop(stream, font, topY, 400, height, amount);
    }

    private static void writeTop(
            PDPageContentStream stream, PDType1Font font, float topY, float x, float height,
            String text) throws IOException {
        stream.beginText();
        stream.setFont(font, 10);
        stream.newLineAtOffset(x, height - topY);
        stream.showText(text);
        stream.endText();
    }

    private static Path createBaseDir() {
        try {
            return Files.createTempDirectory("hist040-proc-it-").toAbsolutePath();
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
}
