package com.apphouse.invoices.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "app.initial-admin-email=invoice-api-init-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mail-filters.execution.poll-cron=-"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
class InvoiceApiIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");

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
    private InvoiceRepository invoiceRepository;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group scope;
    private Group child;
    private Group outside;
    private User admin;
    private User reader;
    private User noModuleRole;
    private User noAccess;
    private User pending;
    private User outsideAdmin;
    private MailAccount account;
    private Invoice parentOlder;
    private Invoice parentSameDateFirst;
    private Invoice childSameDateSecond;
    private Invoice parentNewer;
    private Invoice outsideInvoice;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        Group root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("invoice-api-it-scope", root.id());
        child = saveGroup("invoice-api-it-child", scope.id());
        outside = saveGroup("invoice-api-it-outside", root.id());

        admin = saveUserWithRole(
                "invoice-api-it-admin@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.ADMIN);
        reader = saveUserWithRole(
                "invoice-api-it-reader@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.READER);
        noModuleRole = saveUser(
                "invoice-api-it-norole@example.com", UserStatus.APPROVED, scope.id());
        noAccess = saveUserWithRole(
                "invoice-api-it-noaccess@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.NO_ACCESS);
        pending = saveUserWithRole(
                "invoice-api-it-pending@example.com", UserStatus.PENDING, scope.id(),
                ModuleRole.ADMIN);
        outsideAdmin = saveUserWithRole(
                "invoice-api-it-outside@example.com", UserStatus.APPROVED, outside.id(),
                ModuleRole.ADMIN);

        account = saveAccount("invoice-api-it-account", scope.id());
        MailMessageRecord message = saveMessage(account);
        MailAttachmentRecord attachment =
                mailMessageRepository.findAttachmentsByMessageId(message.id()).get(0);
        MailFilter filter = mailFilterRepository.save(MailFilter.create(
                account.id(),
                "invoice-api-it-filter",
                null,
                new MailFilterCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "Factura"),
                        null, null, null, null),
                "IBERDROLA_ELECTRICITY_BILL",
                5,
                NOW));

        parentOlder = invoiceRepository.save(
                invoice(scope.id(), "INV-API-100%", LocalDate.of(2026, 10, 1), "10.00",
                        message.id(), attachment.id(), filter.id()),
                List.of());
        parentSameDateFirst = invoiceRepository.save(
                invoice(scope.id(), "INV-API-100X", LocalDate.of(2026, 11, 1), "20.00",
                        message.id(), attachment.id(), filter.id()),
                List.of());
        childSameDateSecond = invoiceRepository.save(
                invoice(child.id(), "inv-api-200", LocalDate.of(2026, 11, 1), "30.00",
                        message.id(), attachment.id(), filter.id()),
                List.of());
        parentNewer = invoiceRepository.save(
                invoice(scope.id(), "INV-API-300", LocalDate.of(2026, 12, 1), "40.00",
                        message.id(), attachment.id(), filter.id()),
                List.of(
                        line(InvoiceLineType.VAT, "IVA", "6.94", 2),
                        line(InvoiceLineType.SUBTOTAL, "IMPORTE TOTAL", "33.06", 0),
                        line(InvoiceLineType.INVOICE_TOTAL, "TOTAL IMPORTE FACTURA", "40.00", 1)));
        outsideInvoice = invoiceRepository.save(
                invoice(outside.id(), "INV-API-900", LocalDate.of(2026, 12, 5), "50.00",
                        message.id(), attachment.id(), filter.id()),
                List.of());
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void rejectsRequestsWithoutSessionOrForPendingUsers() throws Exception {
        mockMvc.perform(get("/api/v1/invoices"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/invoices/" + parentNewer.id()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/invoices").with(user(pending.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/invoices/" + parentNewer.id())
                        .with(user(pending.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void enforcesModuleRoleScopeAndNotFoundForListAndDetail() throws Exception {
        mockMvc.perform(get("/api/v1/invoices").with(user(noModuleRole.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/invoices").with(user(noAccess.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/invoices/" + parentNewer.id())
                        .with(user(noModuleRole.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/invoices/" + parentNewer.id()).with(user(noAccess.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/invoices").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content.length()").value(4));
        mockMvc.perform(get("/api/v1/invoices").with(user(admin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
        mockMvc.perform(get("/api/v1/invoices").with(user(outsideAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(outsideInvoice.id()));

        mockMvc.perform(get("/api/v1/invoices/" + parentNewer.id()).with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(parentNewer.id()));
        mockMvc.perform(get("/api/v1/invoices/" + parentNewer.id()).with(user(admin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(parentNewer.id()));
        mockMvc.perform(get("/api/v1/invoices/" + childSameDateSecond.id())
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(childSameDateSecond.id()));
        mockMvc.perform(get("/api/v1/invoices/" + outsideInvoice.id())
                        .with(user(reader.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/invoices/" + parentNewer.id())
                        .with(user(outsideAdmin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/invoices/999999999").with(user(reader.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void listsOrderedByIssueDateThenIdWithFiltersEscapedWildcardsAndInclusiveDates()
            throws Exception {
        mockMvc.perform(get("/api/v1/invoices").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content[0].id").value(parentNewer.id()))
                .andExpect(jsonPath("$.content[1].id").value(childSameDateSecond.id()))
                .andExpect(jsonPath("$.content[2].id").value(parentSameDateFirst.id()))
                .andExpect(jsonPath("$.content[3].id").value(parentOlder.id()))
                .andExpect(jsonPath("$.content[0].supplierCode").value("IBERDROLA"))
                .andExpect(jsonPath("$.content[0].invoiceType").value("ELECTRICITY"))
                .andExpect(jsonPath("$.content[0].invoiceNumber").value("INV-API-300"))
                .andExpect(jsonPath("$.content[0].issueDate").value("2026-12-01"))
                .andExpect(jsonPath("$.content[0].billingPeriodStart").value("2026-10-22"))
                .andExpect(jsonPath("$.content[0].billingPeriodEnd").value("2026-11-22"))
                .andExpect(jsonPath("$.content[0].totalAmount").value(40.00))
                .andExpect(jsonPath("$.content[0].currency").value("EUR"))
                .andExpect(jsonPath("$.content[0].holderName").doesNotExist())
                .andExpect(jsonPath("$.content[0].sourceMessageId").doesNotExist())
                .andExpect(jsonPath("$.content[0].lines").doesNotExist());

        mockMvc.perform(get("/api/v1/invoices")
                        .param("supplier", "iberdrola")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("supplier", "OTHER")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content").isEmpty());

        mockMvc.perform(get("/api/v1/invoices")
                        .param("invoiceNumber", "200")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(childSameDateSecond.id()));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("invoiceNumber", "inv-api-200")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(childSameDateSecond.id()));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("invoiceNumber", "%")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(parentOlder.id()));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("invoiceNumber", "_")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/invoices")
                        .param("from", "2026-11-01")
                        .param("to", "2026-12-01")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].id").value(parentNewer.id()))
                .andExpect(jsonPath("$.content[1].id").value(childSameDateSecond.id()))
                .andExpect(jsonPath("$.content[2].id").value(parentSameDateFirst.id()));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("from", "2026-12-01")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(parentNewer.id()));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("to", "2026-10-01")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(parentOlder.id()));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("invoiceNumber", "100")
                        .param("from", "2026-10-01")
                        .param("to", "2026-11-01")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(parentSameDateFirst.id()))
                .andExpect(jsonPath("$.content[1].id").value(parentOlder.id()));
    }

    @Test
    void validatesDateRangeAndPaginationWithValidationError() throws Exception {
        mockMvc.perform(get("/api/v1/invoices")
                        .param("from", "2026-12-31")
                        .param("to", "2026-01-01")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("from", "2026-13-40")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("from"));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("to", "no-es-fecha")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("to"));

        mockMvc.perform(get("/api/v1/invoices")
                        .param("page", "-1")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("size", "0")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("size", "101")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("page", "0")
                        .param("size", "100")
                        .with(user(reader.email())))
                .andExpect(status().isOk());
    }

    @Test
    void paginatesWithValidatedPageAndSize() throws Exception {
        mockMvc.perform(get("/api/v1/invoices")
                        .param("page", "0")
                        .param("size", "2")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(parentNewer.id()))
                .andExpect(jsonPath("$.content[1].id").value(childSameDateSecond.id()));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("page", "1")
                        .param("size", "2")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(parentSameDateFirst.id()))
                .andExpect(jsonPath("$.content[1].id").value(parentOlder.id()));
        mockMvc.perform(get("/api/v1/invoices")
                        .param("page", "5")
                        .param("size", "2")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void returnsDetailWithAllFieldsAndLinesOrderedWithoutSourceIds() throws Exception {
        mockMvc.perform(get("/api/v1/invoices/" + parentNewer.id())
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(parentNewer.id()))
                .andExpect(jsonPath("$.ownerGroupId").value(scope.id()))
                .andExpect(jsonPath("$.supplierCode").value("IBERDROLA"))
                .andExpect(jsonPath("$.invoiceType").value("ELECTRICITY"))
                .andExpect(jsonPath("$.invoiceNumber").value("INV-API-300"))
                .andExpect(jsonPath("$.holderName").value("TITULAR ANONIMO"))
                .andExpect(jsonPath("$.supplyAddress").value("CALLE EJEMPLO 135, 28000 MADRID"))
                .andExpect(jsonPath("$.contractedPlan").value("Plan A Tu Medida Contratado"))
                .andExpect(jsonPath("$.contractNumber").value("423025599"))
                .andExpect(jsonPath("$.peakPowerKw").value(8))
                .andExpect(jsonPath("$.valleyPowerKw").value(8))
                .andExpect(jsonPath("$.billingPeriodStart").value("2026-10-22"))
                .andExpect(jsonPath("$.billingPeriodEnd").value("2026-11-22"))
                .andExpect(jsonPath("$.billedDays").value(31))
                .andExpect(jsonPath("$.issueDate").value("2026-12-01"))
                .andExpect(jsonPath("$.expectedPaymentDate").value("2026-12-03"))
                .andExpect(jsonPath("$.energyAmount").value(44.51))
                .andExpect(jsonPath("$.energyDiscountAmount").value(-0.44))
                .andExpect(jsonPath("$.regulatedChargesAmount").value(0.77))
                .andExpect(jsonPath("$.servicesOtherAmount").value(8.94))
                .andExpect(jsonPath("$.vatAmount").value(11.29))
                .andExpect(jsonPath("$.totalAmount").value(40.00))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.sourceMessageId").doesNotExist())
                .andExpect(jsonPath("$.sourceAttachmentId").doesNotExist())
                .andExpect(jsonPath("$.sourceFilterId").doesNotExist())
                .andExpect(jsonPath("$.lines.length()").value(3))
                .andExpect(jsonPath("$.lines[0].sortOrder").value(0))
                .andExpect(jsonPath("$.lines[0].lineType").value("SUBTOTAL"))
                .andExpect(jsonPath("$.lines[0].concept").value("IMPORTE TOTAL"))
                .andExpect(jsonPath("$.lines[0].amount").value(33.06))
                .andExpect(jsonPath("$.lines[0].quantity").value(31))
                .andExpect(jsonPath("$.lines[0].unit").value("%"))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(0.163604))
                .andExpect(jsonPath("$.lines[0].discountPercent").value(15))
                .andExpect(jsonPath("$.lines[0].periodEndDate").value("2026-11-22"))
                .andExpect(jsonPath("$.lines[1].sortOrder").value(1))
                .andExpect(jsonPath("$.lines[1].lineType").value("INVOICE_TOTAL"))
                .andExpect(jsonPath("$.lines[2].sortOrder").value(2))
                .andExpect(jsonPath("$.lines[2].lineType").value("VAT"))
                .andExpect(jsonPath("$.lines[2].concept").value("IVA"));
    }

    @Test
    void openApiContractDocumentsReadOnlyInvoiceEndpointsAndSchemas() throws Exception {
        mockMvc.perform(get("/v3/api-docs").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get.responses['200']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get.responses['400']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get.responses['401']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get.tags[0]")
                        .value("invoices"))
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get"
                        + ".parameters[?(@.name == 'page')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get"
                        + ".parameters[?(@.name == 'size')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get"
                        + ".parameters[?(@.name == 'supplier')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get"
                        + ".parameters[?(@.name == 'invoiceNumber')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get"
                        + ".parameters[?(@.name == 'from')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].get"
                        + ".parameters[?(@.name == 'to')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].post").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/invoices'].delete").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/invoices/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/invoices/{id}'].get.responses['200']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/invoices/{id}'].get.responses['400']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/invoices/{id}'].get.responses['401']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/invoices/{id}'].get.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/invoices/{id}'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/invoices/{id}'].delete").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.InvoicePageResponse").exists())
                .andExpect(jsonPath("$.components.schemas.InvoiceSummaryResponse").exists())
                .andExpect(jsonPath("$.components.schemas.InvoiceDetailResponse").exists())
                .andExpect(jsonPath("$.components.schemas.InvoiceLineResponse").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse").exists())
                .andExpect(jsonPath("$.components.schemas.InvoiceDetailResponse"
                        + ".properties.sourceMessageId").doesNotExist());
        assertThat(moduleRepository.findByCode("invoices")).isPresent()
                .get()
                .satisfies(module -> assertThat(module.active()).isTrue());
    }

    private InvoiceLine line(
            InvoiceLineType type, String concept, String amount, int sortOrder) {
        return new InvoiceLine(
                null,
                null,
                type,
                concept,
                null,
                new BigDecimal("31"),
                "%",
                new BigDecimal("0.163604"),
                new BigDecimal("15"),
                null,
                null,
                null,
                new BigDecimal(amount),
                null,
                LocalDate.of(2026, 11, 22),
                sortOrder);
    }

    private Invoice invoice(
            Long ownerGroupId,
            String number,
            LocalDate issueDate,
            String total,
            Long messageId,
            Long attachmentId,
            Long filterId) {
        return new Invoice(
                null,
                ownerGroupId,
                InvoiceSupplier.IBERDROLA,
                InvoiceType.ELECTRICITY,
                number,
                null,
                null,
                null,
                "TITULAR ANONIMO",
                "CALLE EJEMPLO 135, 28000 MADRID",
                "Plan A Tu Medida Contratado",
                "423025599",
                new BigDecimal("8"),
                new BigDecimal("8"),
                LocalDate.of(2026, 10, 22),
                LocalDate.of(2026, 11, 22),
                31,
                issueDate,
                LocalDate.of(2026, 12, 3),
                new BigDecimal("44.51"),
                new BigDecimal("-0.44"),
                new BigDecimal("0.77"),
                new BigDecimal("8.94"),
                new BigDecimal("11.29"),
                new BigDecimal(total),
                null,
                "EUR",
                messageId,
                attachmentId,
                filterId,
                NOW);
    }

    private MailAccount saveAccount(String name, Long groupId) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, groupId, MailAccountStatus.PENDING_AUTH,
                null, null, null, null, NOW, 0));
    }

    private MailMessageRecord saveMessage(MailAccount account) {
        return mailMessageRepository.saveMessageWithAttachments(
                new MailMessageRecord(
                        null, account.id(), "g-invoice-api-1", "thread-invoice-api-1",
                        "sender@example.com", List.of("dest@example.com"), "Factura",
                        NOW, NOW, true, "snippet"),
                List.of(new MailAttachmentRecord(
                        null, null, "1.2", null, "factura.pdf", "application/pdf", 10L,
                        null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null)));
    }

    private User saveUserWithRole(
            String email, UserStatus status, Long groupId, ModuleRole role) {
        User user = saveUser(email, status, groupId);
        Module invoices = moduleRepository.findByCode("invoices").orElseThrow();
        userModuleRoleRepository.save(new UserModuleRole(user.id(), invoices.id(), role));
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
        jdbcTemplate.update("DELETE FROM invoice WHERE owner_group_id IN "
                + "(SELECT id FROM app_group WHERE name LIKE 'invoice-api-it-%')");
        jdbcTemplate.update("DELETE FROM mail_filter WHERE name LIKE 'invoice-api-it-%'");
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'invoice-api-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'invoice-api-it-%'");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'invoice-api-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'invoice-api-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'invoice-api-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
