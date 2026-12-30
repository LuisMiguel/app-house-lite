package com.apphouse.invoices.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceQuery;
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
import com.apphouse.support.PostgresTestSupport;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=invoice-persist-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mail-filters.execution.poll-cron=-"
})
class InvoicePersistenceIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 11, 25);

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private MailMessageRepository mailMessageRepository;

    @Autowired
    private MailFilterRepository mailFilterRepository;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group root;
    private Group team;
    private MailAccount account;
    private MailMessageRecord message;
    private MailAttachmentRecord attachment;
    private MailFilter filter;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        root = groupRepository.findRoot().orElseThrow();
        team = saveGroup("invoice-it-team", root.id());
        account = mailAccountRepository.save(new MailAccount(
                null, "invoice-it-account", "invoice-it@example.com", null, team.id(),
                MailAccountStatus.PENDING_AUTH, null, null, null, null, NOW, 0));
        message = mailMessageRepository.saveMessageWithAttachments(
                new MailMessageRecord(
                        null, account.id(), "invoice-it-msg-1", "thread-1", "sender@example.com",
                        List.of("dest@example.com"), "Factura", NOW, NOW, true, "snippet"),
                List.of(new MailAttachmentRecord(
                        null, null, "1", "att-1", "invoice-it-doc.pdf", "application/pdf", 10L,
                        null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null)));
        attachment = mailMessageRepository.findAttachmentsByMessageId(message.id()).get(0);
        filter = mailFilterRepository.save(MailFilter.create(
                account.id(),
                "invoice-it-filter",
                null,
                new MailFilterCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "@example.com"),
                        null, null, null, null),
                "IBERDROLA_ELECTRICITY_BILL",
                5,
                NOW));
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void persistsInvoiceHeaderAndLinesAndBuildsOrderedDetail() {
        Invoice invoice = invoice(team.id(), "INV-IT-001", ISSUE_DATE, "65.07");
        List<InvoiceLine> lines = List.of(
                line(InvoiceLineType.VAT, "IVA", "11.29", 2),
                line(InvoiceLineType.SUBTOTAL, "IMPORTE TOTAL", "53.78", 0),
                line(InvoiceLineType.INVOICE_TOTAL, "TOTAL IMPORTE FACTURA", "65.07", 1));

        Invoice saved = invoiceRepository.save(invoice, lines);

        assertThat(saved.id()).isNotNull();
        assertThat(saved.ownerGroupId()).isEqualTo(team.id());
        assertThat(saved.supplier()).isEqualTo(InvoiceSupplier.IBERDROLA);
        assertThat(saved.type()).isEqualTo(InvoiceType.ELECTRICITY);
        assertThat(saved.invoiceNumber()).isEqualTo("INV-IT-001");
        assertThat(saved.holderName()).isEqualTo("TITULAR ANONIMO");
        assertThat(saved.contractNumber()).isEqualTo("423025599");
        assertThat(saved.peakPowerKw()).isEqualByComparingTo("8");
        assertThat(saved.billingPeriodStart()).isEqualTo(LocalDate.of(2026, 10, 22));
        assertThat(saved.billingPeriodEnd()).isEqualTo(LocalDate.of(2026, 11, 22));
        assertThat(saved.billedDays()).isEqualTo(31);
        assertThat(saved.issueDate()).isEqualTo(ISSUE_DATE);
        assertThat(saved.expectedPaymentDate()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(saved.energyAmount()).isEqualByComparingTo("44.51");
        assertThat(saved.energyDiscountAmount()).isEqualByComparingTo("-0.44");
        assertThat(saved.regulatedChargesAmount()).isEqualByComparingTo("0.77");
        assertThat(saved.servicesOtherAmount()).isEqualByComparingTo("8.94");
        assertThat(saved.vatAmount()).isEqualByComparingTo("11.29");
        assertThat(saved.totalAmount()).isEqualByComparingTo("65.07");
        assertThat(saved.currency()).isEqualTo("EUR");
        assertThat(saved.sourceMessageId()).isEqualTo(message.id());
        assertThat(saved.sourceAttachmentId()).isEqualTo(attachment.id());
        assertThat(saved.sourceFilterId()).isEqualTo(filter.id());
        assertThat(saved.createdAt()).isEqualTo(NOW);
        assertThat(invoiceRepository.existsByUniqueKey(
                team.id(), InvoiceSupplier.IBERDROLA, "INV-IT-001")).isTrue();
        assertThat(invoiceRepository.existsByUniqueKey(
                team.id(), InvoiceSupplier.IBERDROLA, "INV-IT-OTHER")).isFalse();

        InvoiceDetail detail = invoiceRepository.findById(saved.id()).orElseThrow();
        Invoice reloaded = detail.invoice();
        assertThat(reloaded.id()).isEqualTo(saved.id());
        assertThat(reloaded.invoiceNumber()).isEqualTo("INV-IT-001");
        assertThat(reloaded.ownerGroupId()).isEqualTo(team.id());
        assertThat(reloaded.totalAmount()).isEqualByComparingTo("65.07");
        assertThat(reloaded.peakPowerKw()).isEqualByComparingTo("8");
        assertThat(reloaded.createdAt()).isEqualTo(NOW);
        assertThat(reloaded.sourceFilterId()).isEqualTo(filter.id());
        assertThat(detail.lines()).hasSize(3);
        assertThat(detail.lines()).extracting(InvoiceLine::sortOrder)
                .containsExactly(0, 1, 2);
        assertThat(detail.lines()).extracting(InvoiceLine::lineType).containsExactly(
                InvoiceLineType.SUBTOTAL, InvoiceLineType.INVOICE_TOTAL, InvoiceLineType.VAT);
        InvoiceLine vat = detail.lines().get(2);
        assertThat(vat.invoiceId()).isEqualTo(saved.id());
        assertThat(vat.id()).isNotNull();
        assertThat(vat.concept()).isEqualTo("IVA");
        assertThat(vat.unit()).isEqualTo("%");
        assertThat(vat.unitPrice()).isEqualByComparingTo("0.163604");
        assertThat(vat.discountPercent()).isEqualByComparingTo("15");
        assertThat(vat.quantity()).isEqualByComparingTo("31");
        assertThat(vat.amount()).isEqualByComparingTo("11.29");
        assertThat(vat.periodEndDate()).isEqualTo(LocalDate.of(2026, 11, 22));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice WHERE id = ?", Integer.class, saved.id()))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice_line WHERE invoice_id = ?",
                Integer.class, saved.id())).isEqualTo(3);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT total_amount FROM invoice WHERE id = ?",
                BigDecimal.class, saved.id())).isEqualByComparingTo("65.07");
        assertThat(invoiceRepository.findById(Long.MAX_VALUE)).isEmpty();
        assertThat(invoiceRepository.findById(null)).isEmpty();
    }

    @Test
    void saveIsIdempotentByUniqueKeyAndIsolatedByOwnerGroup() {
        Invoice first = invoiceRepository.save(
                invoice(team.id(), "INV-IT-DUP", ISSUE_DATE, "65.07"),
                List.of(line(InvoiceLineType.INVOICE_TOTAL, "TOTAL", "65.07", 0)));

        Invoice duplicate = invoiceRepository.save(
                invoice(team.id(), "INV-IT-DUP", ISSUE_DATE.plusDays(1), "99.99"),
                List.of(
                        line(InvoiceLineType.SUBTOTAL, "SUBTOTAL", "50.00", 0),
                        line(InvoiceLineType.VAT, "IVA", "10.00", 1)));

        assertThat(duplicate.id()).isEqualTo(first.id());
        assertThat(duplicate.totalAmount()).isEqualByComparingTo("65.07");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice WHERE invoice_number = ?",
                Integer.class, "INV-IT-DUP")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice_line WHERE invoice_id = ?",
                Integer.class, first.id())).isEqualTo(1);

        Group otherGroup = saveGroup("invoice-it-other-team", root.id());
        Invoice otherGroupInvoice = invoiceRepository.save(
                invoiceWithGroup(otherGroup.id(), "INV-IT-DUP", ISSUE_DATE, "65.07"),
                List.of());
        assertThat(otherGroupInvoice.id()).isNotEqualTo(first.id());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice WHERE invoice_number = ?",
                Integer.class, "INV-IT-DUP")).isEqualTo(2);
    }

    @Test
    void saveTreatsConcurrentUniqueKeyRaceAsExistingWithoutDuplicates() throws Exception {
        Invoice invoiceA = invoice(team.id(), "INV-IT-RACE", ISSUE_DATE, "65.07");
        Invoice invoiceB = invoice(team.id(), "INV-IT-RACE", ISSUE_DATE, "65.07");
        CyclicBarrier barrier = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Callable<Invoice> taskA = () -> {
                barrier.await(10, TimeUnit.SECONDS);
                return invoiceRepository.save(invoiceA,
                        List.of(line(InvoiceLineType.INVOICE_TOTAL, "TOTAL", "65.07", 0)));
            };
            Callable<Invoice> taskB = () -> {
                barrier.await(10, TimeUnit.SECONDS);
                return invoiceRepository.save(invoiceB,
                        List.of(line(InvoiceLineType.INVOICE_TOTAL, "TOTAL", "65.07", 0)));
            };
            Future<Invoice> resultA = executor.submit(taskA);
            Future<Invoice> resultB = executor.submit(taskB);

            Invoice savedA = resultA.get(30, TimeUnit.SECONDS);
            Invoice savedB = resultB.get(30, TimeUnit.SECONDS);

            assertThat(savedA.id()).isNotNull();
            assertThat(savedB.id()).isEqualTo(savedA.id());
        } finally {
            executor.shutdownNow();
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice WHERE invoice_number = ?",
                Integer.class, "INV-IT-RACE")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice_line il JOIN invoice i ON i.id = il.invoice_id "
                        + "WHERE i.invoice_number = ?",
                Integer.class, "INV-IT-RACE")).isEqualTo(1);
    }

    @Test
    void findPageAppliesScopeFiltersEscapedWildcardsDateRangeAndDescendingOrder() {
        Group parent = saveGroup("invoice-it-parent", root.id());
        Group child = saveGroup("invoice-it-child", parent.id());
        Group outside = saveGroup("invoice-it-outside", root.id());

        Invoice parentOlder = invoiceRepository.save(
                invoiceWithGroup(parent.id(), "INV-IT-100%", LocalDate.of(2026, 10, 1), "10.00"),
                List.of());
        Invoice parentSameDateFirst = invoiceRepository.save(
                invoiceWithGroup(parent.id(), "INV-IT-100X", LocalDate.of(2026, 11, 1), "20.00"),
                List.of());
        Invoice childSameDateSecond = invoiceRepository.save(
                invoiceWithGroup(child.id(), "inv-it-200", LocalDate.of(2026, 11, 1), "30.00"),
                List.of());
        Invoice parentNewer = invoiceRepository.save(
                invoiceWithGroup(parent.id(), "INV-IT-300", LocalDate.of(2026, 12, 1), "40.00"),
                List.of());
        invoiceRepository.save(
                invoiceWithGroup(outside.id(), "INV-IT-900", LocalDate.of(2026, 12, 5), "50.00"),
                List.of());

        Set<Long> visible = Set.of(parent.id(), child.id());
        InvoicePage all = invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, null, null, null));
        assertThat(all.content()).extracting(Invoice::id).containsExactly(
                parentNewer.id(), childSameDateSecond.id(), parentSameDateFirst.id(),
                parentOlder.id());
        assertThat(all.totalElements()).isEqualTo(4);
        assertThat(all.totalPages()).isEqualTo(1);
        assertThat(all.page()).isZero();
        assertThat(all.size()).isEqualTo(20);

        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, "IBERDROLA", null, null, null)).content())
                .hasSize(4);
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, "OTHER", null, null, null)).content()).isEmpty();

        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, "200", null, null)).content())
                .extracting(Invoice::id).containsExactly(childSameDateSecond.id());
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, "%", null, null)).content())
                .extracting(Invoice::id).containsExactly(parentOlder.id());
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, "100", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 1)))
                .content())
                .extracting(Invoice::id)
                .containsExactly(parentSameDateFirst.id(), parentOlder.id());
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, null, LocalDate.of(2026, 11, 2), null)).content())
                .extracting(Invoice::id).containsExactly(parentNewer.id());
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, null, null, LocalDate.of(2026, 10, 31))).content())
                .extracting(Invoice::id).containsExactly(parentOlder.id());

        InvoicePage firstPage = invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 2, null, null, null, null));
        assertThat(firstPage.content()).extracting(Invoice::id)
                .containsExactly(parentNewer.id(), childSameDateSecond.id());
        assertThat(firstPage.totalElements()).isEqualTo(4);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                1, 2, null, null, null, null)).content())
                .extracting(Invoice::id)
                .containsExactly(parentSameDateFirst.id(), parentOlder.id());
        InvoicePage beyond = invoiceRepository.findPage(visible, new InvoiceQuery(
                5, 2, null, null, null, null));
        assertThat(beyond.content()).isEmpty();
        assertThat(beyond.totalElements()).isEqualTo(4);

        assertThat(invoiceRepository.findPage(Set.of(), new InvoiceQuery(
                0, 20, null, null, null, null)).content()).isEmpty();
    }

    private Invoice invoice(Long ownerGroupId, String number, LocalDate issueDate, String total) {
        return invoiceWithGroup(ownerGroupId, number, issueDate, total);
    }

    private Invoice invoiceWithGroup(
            Long ownerGroupId, String number, LocalDate issueDate, String total) {
        return new Invoice(
                null,
                ownerGroupId,
                InvoiceSupplier.IBERDROLA,
                InvoiceType.ELECTRICITY,
                number,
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
                "EUR",
                message.id(),
                attachment.id(),
                filter.id(),
                NOW);
    }

    private InvoiceLine line(
            InvoiceLineType type, String concept, String amount, int sortOrder) {
        return new InvoiceLine(
                null,
                null,
                type,
                concept,
                new BigDecimal("31"),
                "%",
                new BigDecimal("0.163604"),
                new BigDecimal("15"),
                new BigDecimal(amount),
                LocalDate.of(2026, 11, 22),
                sortOrder);
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM invoice WHERE owner_group_id IN "
                + "(SELECT id FROM app_group WHERE name LIKE 'invoice-it-%')");
        jdbcTemplate.update("DELETE FROM mail_filter WHERE name LIKE 'invoice-it-%'");
        jdbcTemplate.update("DELETE FROM mail_message WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'invoice-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'invoice-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'invoice-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
