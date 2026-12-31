package com.apphouse.invoices.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoiceDocument;
import com.apphouse.invoices.domain.model.InvoiceDraft;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceQuery;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.model.WaterInvoiceDetail;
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
                0, 20, null, null, null, null, null));
        assertThat(all.content()).extracting(Invoice::id).containsExactly(
                parentNewer.id(), childSameDateSecond.id(), parentSameDateFirst.id(),
                parentOlder.id());
        assertThat(all.totalElements()).isEqualTo(4);
        assertThat(all.totalPages()).isEqualTo(1);
        assertThat(all.page()).isZero();
        assertThat(all.size()).isEqualTo(20);

        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, "IBERDROLA", null, null, null, null)).content())
                .hasSize(4);
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, "OTHER", null, null, null, null)).content()).isEmpty();

        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, "200", null, null, null)).content())
                .extracting(Invoice::id).containsExactly(childSameDateSecond.id());
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, "%", null, null, null)).content())
                .extracting(Invoice::id).containsExactly(parentOlder.id());
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, "100", null, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 1)))
                .content())
                .extracting(Invoice::id)
                .containsExactly(parentSameDateFirst.id(), parentOlder.id());
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, null, null, LocalDate.of(2026, 11, 2), null)).content())
                .extracting(Invoice::id).containsExactly(parentNewer.id());
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 20, null, null, null, null, LocalDate.of(2026, 10, 31))).content())
                .extracting(Invoice::id).containsExactly(parentOlder.id());

        InvoicePage firstPage = invoiceRepository.findPage(visible, new InvoiceQuery(
                0, 2, null, null, null, null, null));
        assertThat(firstPage.content()).extracting(Invoice::id)
                .containsExactly(parentNewer.id(), childSameDateSecond.id());
        assertThat(firstPage.totalElements()).isEqualTo(4);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(invoiceRepository.findPage(visible, new InvoiceQuery(
                1, 2, null, null, null, null, null)).content())
                .extracting(Invoice::id)
                .containsExactly(parentSameDateFirst.id(), parentOlder.id());
        InvoicePage beyond = invoiceRepository.findPage(visible, new InvoiceQuery(
                5, 2, null, null, null, null, null));
        assertThat(beyond.content()).isEmpty();
        assertThat(beyond.totalElements()).isEqualTo(4);

        assertThat(invoiceRepository.findPage(Set.of(), new InvoiceQuery(
                0, 20, null, null, null, null, null)).content()).isEmpty();
    }

    @Test
    void saveDocumentPersistsBothInvoicesLinesAndWaterDetailIdempotently() {
        Invoice water = aqualiaInvoice(
                InvoiceType.WATER, "AGUA-IT-001", "DOC-IT-001", "24.40", "2.54");
        Invoice waste = aqualiaInvoice(
                InvoiceType.WASTE, "BASURA-IT-001", "DOC-IT-001", "44.00", "0.00");
        WaterInvoiceDetail waterDetail = new WaterInvoiceDetail(
                "263 JULIO / SEPTIEMBRE 2026", "H22VA000001", "13", new BigDecimal("2.5"),
                "INDIVIDUAL NORMAL", new BigDecimal("10"), LocalDate.of(2026, 5, 18),
                new BigDecimal("20"), LocalDate.of(2026, 8, 13), new BigDecimal("10"), "REAL",
                87, "DOMESTICA", "UNICA", "DOMESTICA", 1, new BigDecimal("0.32"),
                new BigDecimal("0.78"));
        InvoiceLine block = richLine(
                InvoiceLineType.WATER_CONSUMPTION, "CONSUMO DE AGUA", new BigDecimal("15"),
                new BigDecimal("15"), "m3", new BigDecimal("1.2433"), new BigDecimal("18.65"),
                new BigDecimal("10"), new BigDecimal("1.87"), new BigDecimal("18.65"),
                new BigDecimal("20.52"), 0);
        InvoiceLine totalToPay = richLine(
                InvoiceLineType.TOTAL_TO_PAY, "TOTAL A PAGAR", null, null, null, null,
                null, null, null, new BigDecimal("68.40"), new BigDecimal("68.40"), 1);
        InvoiceLine wasteCollection = richLine(
                InvoiceLineType.WASTE_COLLECTION, "BASURA", null, null, null, null, null,
                new BigDecimal("0"), new BigDecimal("0"), new BigDecimal("44.00"),
                new BigDecimal("44.00"), 0);
        InvoiceDocument document = new InvoiceDocument(List.of(
                new InvoiceDraft(water, List.of(block, totalToPay), waterDetail),
                new InvoiceDraft(waste, List.of(wasteCollection), null)));

        InvoiceDocument saved = invoiceRepository.saveDocument(document);

        assertThat(saved.invoices()).hasSize(2);
        Invoice savedWater = saved.invoices().get(0).invoice();
        Invoice savedWaste = saved.invoices().get(1).invoice();
        assertThat(savedWater.id()).isNotNull();
        assertThat(savedWaste.id()).isNotNull().isNotEqualTo(savedWater.id());
        assertThat(savedWater.supplier()).isEqualTo(InvoiceSupplier.AQUALIA);
        assertThat(savedWater.type()).isEqualTo(InvoiceType.WATER);
        assertThat(savedWater.documentNumber()).isEqualTo("DOC-IT-001");
        assertThat(savedWater.issuerName()).isEqualTo("FCC Aqualia");
        assertThat(savedWater.issuerTaxId()).isEqualTo("A00000001");
        assertThat(savedWater.paymentTotalAmount()).isEqualByComparingTo("68.40");
        assertThat(savedWaste.type()).isEqualTo(InvoiceType.WASTE);
        assertThat(savedWaste.documentNumber()).isEqualTo("DOC-IT-001");
        assertThat(savedWaste.issuerName()).isEqualTo("Excmo. Ayto. de Ejemplo");
        assertThat(savedWaste.paymentTotalAmount()).isEqualByComparingTo("68.40");

        InvoiceDetail waterReloaded = invoiceRepository.findById(savedWater.id()).orElseThrow();
        assertThat(waterReloaded.invoice().documentNumber()).isEqualTo("DOC-IT-001");
        assertThat(waterReloaded.invoice().paymentTotalAmount()).isEqualByComparingTo("68.40");
        assertThat(waterReloaded.waterDetail()).isNotNull();
        WaterInvoiceDetail reloadedDetail = waterReloaded.waterDetail();
        assertThat(reloadedDetail.billingPeriodLabel())
                .isEqualTo("263 JULIO / SEPTIEMBRE 2026");
        assertThat(reloadedDetail.meterNumber()).isEqualTo("H22VA000001");
        assertThat(reloadedDetail.caliber()).isEqualTo("13");
        assertThat(reloadedDetail.maxFlowM3h()).isEqualByComparingTo("2.5");
        assertThat(reloadedDetail.meterType()).isEqualTo("INDIVIDUAL NORMAL");
        assertThat(reloadedDetail.previousReading()).isEqualByComparingTo("10");
        assertThat(reloadedDetail.previousReadingDate()).isEqualTo(LocalDate.of(2026, 5, 18));
        assertThat(reloadedDetail.currentReading()).isEqualByComparingTo("20");
        assertThat(reloadedDetail.currentReadingDate()).isEqualTo(LocalDate.of(2026, 8, 13));
        assertThat(reloadedDetail.consumptionM3()).isEqualByComparingTo("10");
        assertThat(reloadedDetail.readingType()).isEqualTo("REAL");
        assertThat(reloadedDetail.billedDays()).isEqualTo(87);
        assertThat(reloadedDetail.tariff()).isEqualTo("DOMESTICA");
        assertThat(reloadedDetail.category()).isEqualTo("UNICA");
        assertThat(reloadedDetail.mainActivity()).isEqualTo("DOMESTICA");
        assertThat(reloadedDetail.users()).isEqualTo(1);
        assertThat(reloadedDetail.averageDailyConsumptionM3()).isEqualByComparingTo("0.32");
        assertThat(reloadedDetail.averageDailyAmount()).isEqualByComparingTo("0.78");
        assertThat(waterReloaded.lines()).hasSize(2);
        InvoiceLine reloadedBlock = waterReloaded.lines().get(0);
        assertThat(reloadedBlock.lineType()).isEqualTo(InvoiceLineType.WATER_CONSUMPTION);
        assertThat(reloadedBlock.limitQuantity()).isEqualByComparingTo("15");
        assertThat(reloadedBlock.quantity()).isEqualByComparingTo("15");
        assertThat(reloadedBlock.unit()).isEqualTo("m3");
        assertThat(reloadedBlock.unitPrice()).isEqualByComparingTo("1.2433");
        assertThat(reloadedBlock.taxBaseAmount()).isEqualByComparingTo("18.65");
        assertThat(reloadedBlock.vatRate()).isEqualByComparingTo("10");
        assertThat(reloadedBlock.vatAmount()).isEqualByComparingTo("1.87");
        assertThat(reloadedBlock.amount()).isEqualByComparingTo("18.65");
        assertThat(reloadedBlock.totalAmount()).isEqualByComparingTo("20.52");
        assertThat(waterReloaded.lines().get(1).lineType())
                .isEqualTo(InvoiceLineType.TOTAL_TO_PAY);

        InvoiceDetail wasteReloaded = invoiceRepository.findById(savedWaste.id()).orElseThrow();
        assertThat(wasteReloaded.waterDetail()).isNull();
        assertThat(wasteReloaded.lines()).hasSize(1);
        assertThat(wasteReloaded.lines().get(0).lineType())
                .isEqualTo(InvoiceLineType.WASTE_COLLECTION);
        assertThat(wasteReloaded.lines().get(0).vatRate()).isEqualByComparingTo("0");
        assertThat(wasteReloaded.lines().get(0).totalAmount()).isEqualByComparingTo("44.00");

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice WHERE document_number = ?",
                Integer.class, "DOC-IT-001")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice_line WHERE invoice_id = ?",
                Integer.class, savedWater.id())).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM water_invoice_detail WHERE invoice_id = ?",
                Integer.class, savedWater.id())).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT meter_number FROM water_invoice_detail WHERE invoice_id = ?",
                String.class, savedWater.id())).isEqualTo("H22VA000001");

        InvoiceDocument reprocessed = invoiceRepository.saveDocument(document);

        assertThat(reprocessed.invoices()).extracting(draft -> draft.invoice().id())
                .containsExactly(savedWater.id(), savedWaste.id());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice WHERE document_number = ?",
                Integer.class, "DOC-IT-001")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice_line il JOIN invoice i ON i.id = il.invoice_id "
                        + "WHERE i.document_number = ?",
                Integer.class, "DOC-IT-001")).isEqualTo(3);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM water_invoice_detail",
                Integer.class)).isGreaterThanOrEqualTo(1);
    }

    @Test
    void saveDocumentInsertsMissingRowAndWaterDetailForPartialExistingDocument() {
        Invoice water = aqualiaInvoice(
                InvoiceType.WATER, "AGUA-IT-002", "DOC-IT-002", "24.40", "2.54");
        Invoice waste = aqualiaInvoice(
                InvoiceType.WASTE, "BASURA-IT-002", "DOC-IT-002", "44.00", "0.00");
        Invoice existingWater = invoiceRepository.save(water, List.of());
        WaterInvoiceDetail detail = new WaterInvoiceDetail(
                "10/2026", "M-2", null, null, null, null, null, null, null, null,
                null, 31, null, null, null, null, null, null);
        InvoiceDocument saved = invoiceRepository.saveDocument(new InvoiceDocument(List.of(
                new InvoiceDraft(water, List.of(), detail),
                new InvoiceDraft(waste, List.of(), null))));

        assertThat(saved.invoices().get(0).invoice().id()).isEqualTo(existingWater.id());
        assertThat(saved.invoices().get(1).invoice().id()).isNotNull()
                .isNotEqualTo(existingWater.id());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice WHERE document_number = ?",
                Integer.class, "DOC-IT-002")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM water_invoice_detail WHERE invoice_id = ?",
                Integer.class, existingWater.id())).isEqualTo(1);

        Invoice waterReverse = aqualiaInvoice(
                InvoiceType.WATER, "AGUA-IT-003", "DOC-IT-003", "24.40", "2.54");
        Invoice wasteReverse = aqualiaInvoice(
                InvoiceType.WASTE, "BASURA-IT-003", "DOC-IT-003", "44.00", "0.00");
        Invoice existingWaste = invoiceRepository.save(wasteReverse, List.of());
        WaterInvoiceDetail reverseDetail = new WaterInvoiceDetail(
                "11/2026", "M-3", null, null, null, null, null, null, null, null,
                null, 30, null, null, null, null, null, null);
        InvoiceDocument reverseSaved = invoiceRepository.saveDocument(
                new InvoiceDocument(List.of(
                        new InvoiceDraft(waterReverse, List.of(), reverseDetail),
                        new InvoiceDraft(wasteReverse, List.of(), null))));

        assertThat(reverseSaved.invoices().get(1).invoice().id()).isEqualTo(existingWaste.id());
        assertThat(reverseSaved.invoices().get(0).invoice().id()).isNotNull()
                .isNotEqualTo(existingWaste.id());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM water_invoice_detail WHERE invoice_id = ?",
                Integer.class, reverseSaved.invoices().get(0).invoice().id())).isEqualTo(1);
    }

    @Test
    void saveDocumentResolvesConcurrentUniqueKeyRaceWithoutDuplicates() throws Exception {
        Invoice waterA = aqualiaInvoice(
                InvoiceType.WATER, "AGUA-IT-RACE", "DOC-IT-RACE", "24.40", "2.54");
        Invoice wasteA = aqualiaInvoice(
                InvoiceType.WASTE, "BASURA-IT-RACE", "DOC-IT-RACE", "44.00", "0.00");
        Invoice waterB = aqualiaInvoice(
                InvoiceType.WATER, "AGUA-IT-RACE", "DOC-IT-RACE", "24.40", "2.54");
        Invoice wasteB = aqualiaInvoice(
                InvoiceType.WASTE, "BASURA-IT-RACE", "DOC-IT-RACE", "44.00", "0.00");
        WaterInvoiceDetail detail = new WaterInvoiceDetail(
                "10/2026", "M-RACE", null, null, null, null, null, null, null, null,
                null, 31, null, null, null, null, null, null);
        InvoiceDocument documentA = new InvoiceDocument(List.of(
                new InvoiceDraft(waterA, List.of(), detail),
                new InvoiceDraft(wasteA, List.of(), null)));
        InvoiceDocument documentB = new InvoiceDocument(List.of(
                new InvoiceDraft(waterB, List.of(), detail),
                new InvoiceDraft(wasteB, List.of(), null)));
        CyclicBarrier barrier = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Callable<InvoiceDocument> taskA = () -> {
                barrier.await(10, TimeUnit.SECONDS);
                return invoiceRepository.saveDocument(documentA);
            };
            Callable<InvoiceDocument> taskB = () -> {
                barrier.await(10, TimeUnit.SECONDS);
                return invoiceRepository.saveDocument(documentB);
            };
            Future<InvoiceDocument> resultA = executor.submit(taskA);
            Future<InvoiceDocument> resultB = executor.submit(taskB);

            InvoiceDocument savedA = resultA.get(30, TimeUnit.SECONDS);
            InvoiceDocument savedB = resultB.get(30, TimeUnit.SECONDS);
            assertThat(savedA.invoices()).extracting(draft -> draft.invoice().id())
                    .doesNotContainNull();
            assertThat(savedB.invoices()).extracting(draft -> draft.invoice().id())
                    .containsExactlyElementsOf(savedA.invoices().stream()
                            .map(draft -> draft.invoice().id()).toList());
        } finally {
            executor.shutdownNow();
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice WHERE document_number = ?",
                Integer.class, "DOC-IT-RACE")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM water_invoice_detail d JOIN invoice i ON i.id = d.invoice_id "
                        + "WHERE i.document_number = ?",
                Integer.class, "DOC-IT-RACE")).isEqualTo(1);
    }

    @Test
    void saveDocumentRollsBackWholeDocumentWhenPersistenceFails() {
        Invoice water = aqualiaInvoice(
                InvoiceType.WATER, "AGUA-IT-ROLLBACK", "DOC-IT-ROLLBACK", "24.40", "2.54");
        Invoice invalid = new Invoice(
                null, null, InvoiceSupplier.AQUALIA, InvoiceType.WASTE, "BASURA-IT-ROLLBACK",
                "DOC-IT-ROLLBACK", "Excmo. Ayto. de Ejemplo", "P0000000A", "TITULAR ANONIMO",
                "CALLE EJEMPLO 135", null, "99999", null, null, null, null, 87,
                ISSUE_DATE, null, null, null, null, null, BigDecimal.ZERO,
                new BigDecimal("44.00"), new BigDecimal("68.40"), "EUR", message.id(),
                attachment.id(), filter.id(), NOW);
        WaterInvoiceDetail detail = new WaterInvoiceDetail(
                "10/2026", "M-ROLLBACK", null, null, null, null, null, null, null, null,
                null, 31, null, null, null, null, null, null);

        assertThatThrownBy(() -> invoiceRepository.saveDocument(new InvoiceDocument(List.of(
                new InvoiceDraft(water, List.of(), detail),
                new InvoiceDraft(invalid, List.of(), null)))))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM invoice WHERE document_number = ?",
                Integer.class, "DOC-IT-ROLLBACK")).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM water_invoice_detail WHERE invoice_id IN "
                        + "(SELECT id FROM invoice WHERE document_number = ?)",
                Integer.class, "DOC-IT-ROLLBACK")).isZero();
    }

    private Invoice aqualiaInvoice(
            InvoiceType type, String number, String documentNumber, String total, String vat) {
        return new Invoice(
                null,
                team.id(),
                InvoiceSupplier.AQUALIA,
                type,
                number,
                documentNumber,
                type == InvoiceType.WATER ? "FCC Aqualia" : "Excmo. Ayto. de Ejemplo",
                type == InvoiceType.WATER ? "A00000001" : "P0000000A",
                "TITULAR ANONIMO",
                "CALLE EJEMPLO 135",
                null,
                "99999-1/1 - 000000",
                null,
                null,
                null,
                null,
                87,
                ISSUE_DATE,
                null,
                null,
                null,
                null,
                null,
                new BigDecimal(vat),
                new BigDecimal(total),
                new BigDecimal("68.40"),
                "EUR",
                message.id(),
                attachment.id(),
                filter.id(),
                NOW);
    }

    private InvoiceLine richLine(
            InvoiceLineType type,
            String concept,
            BigDecimal limitQuantity,
            BigDecimal quantity,
            String unit,
            BigDecimal unitPrice,
            BigDecimal taxBase,
            BigDecimal vatRate,
            BigDecimal vatAmount,
            BigDecimal amount,
            BigDecimal totalAmount,
            int sortOrder) {
        return new InvoiceLine(
                null, null, type, concept, limitQuantity, quantity, unit, unitPrice, null,
                taxBase, vatRate, vatAmount, amount, totalAmount, null, sortOrder);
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
