package com.apphouse.mailfilters.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAccountUsagePort;
import com.apphouse.mailbox.domain.port.out.MailFilterUsagePort;
import com.apphouse.mailfilters.domain.model.AttachmentCriteria;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterNameDuplicatedException;
import com.apphouse.mailfilters.domain.model.MailFilterPage;
import com.apphouse.mailfilters.domain.model.MailFilterQuery;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.out.MailFilterHistoryPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.support.PostgresTestSupport;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=mail-filter-persist-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mail-filters.execution.poll-cron=-"
})
class MailFilterPersistenceIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant RECEIVED_FROM = Instant.parse("2026-01-01T00:00:00Z");
    private static final MailFilterCriteria CRITERIA = new MailFilterCriteria(
            new TextCriterion(MatchMode.CONTAINS, "@iberdrola.es"),
            new TextCriterion(MatchMode.REGEX, "^Factura"),
            true,
            new AttachmentCriteria(
                    new TextCriterion(MatchMode.CONTAINS, "factura"),
                    new TextCriterion(MatchMode.EQUALS, "application/pdf")),
            RECEIVED_FROM);

    @Autowired
    private MailFilterRepository mailFilterRepository;

    @Autowired
    private MailAccountRepository mailAccountRepository;

    @Autowired
    private MailAccountUsagePort mailAccountUsagePort;

    @Autowired
    private MailFilterUsagePort mailFilterUsagePort;

    @Autowired
    private MailFilterHistoryPort mailFilterHistoryPort;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private Environment environment;

    private JdbcTemplate jdbcTemplate;
    private Group root;
    private Group team;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        root = groupRepository.findRoot().orElseThrow();
        team = saveGroup("mail-filter-it-team", root.id());
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void persistsJsonbCriteriaVersionAndOptimisticLockAndLogicalDelete() {
        MailAccount account = saveAccount("mail-filter-it-account-1", team.id());
        MailFilter saved = mailFilterRepository.save(newFilter(
                account.id(), "Factura Luz", CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5));

        assertThat(saved.id()).isNotNull();
        assertThat(saved.accountId()).isEqualTo(account.id());
        assertThat(saved.name()).isEqualTo("Factura Luz");
        assertThat(saved.description()).isNull();
        assertThat(saved.criteria()).isEqualTo(CRITERIA);
        assertThat(saved.processorCode()).isEqualTo("EXAMPLE_LIGHT_INVOICE");
        assertThat(saved.periodicityMinutes()).isEqualTo(5);
        assertThat(saved.active()).isFalse();
        assertThat(saved.deleted()).isFalse();
        assertThat(saved.createdAt()).isEqualTo(NOW);
        assertThat(saved.version()).isZero();
        assertThat(mailFilterRepository.findActiveById(saved.id())).contains(saved);

        String criteriaType = jdbcTemplate.queryForObject(
                "SELECT data_type FROM information_schema.columns "
                        + "WHERE table_name = 'mail_filter' AND column_name = 'criteria'",
                String.class);
        assertThat(criteriaType).isEqualTo("jsonb");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT criteria->>'receivedFrom' FROM mail_filter WHERE id = ?",
                String.class, saved.id())).isEqualTo("2026-01-01T00:00:00Z");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT criteria->'subject'->>'mode' FROM mail_filter WHERE id = ?",
                String.class, saved.id())).isEqualTo("REGEX");

        MailFilter updated = mailFilterRepository.save(
                saved.withDetails("Factura Luz 2", "desc", account.id(), CRITERIA,
                        "EXAMPLE_LIGHT_INVOICE", 10, 0));
        assertThat(updated.version()).isEqualTo(1);
        assertThat(updated.name()).isEqualTo("Factura Luz 2");
        assertThat(updated.description()).isEqualTo("desc");
        assertThat(updated.periodicityMinutes()).isEqualTo(10);
        assertThat(updated.createdAt()).isEqualTo(NOW);
        assertThat(updated.active()).isFalse();

        MailFilter stale = updated.withDetails(
                "Stale", null, account.id(), CRITERIA, "EXAMPLE_LIGHT_INVOICE", 10, 0);
        assertThatThrownBy(() -> mailFilterRepository.save(stale))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(mailFilterRepository.findActiveById(saved.id()))
                .map(MailFilter::name).contains("Factura Luz 2");

        MailFilter deleted = mailFilterRepository.save(updated.markDeleted());
        assertThat(deleted.deleted()).isTrue();
        assertThat(deleted.active()).isFalse();
        assertThat(deleted.version()).isEqualTo(2);
        assertThat(mailFilterRepository.findActiveById(saved.id())).isEmpty();
        assertThat(mailFilterRepository.existsByAccountIdIncludingDeleted(account.id())).isTrue();

        MailFilter temporal = mailFilterRepository.save(newFilter(
                account.id(), "Temporal", CRITERIA, "EXAMPLE_A", 5));
        mailFilterRepository.deleteById(temporal.id());
        assertThat(mailFilterRepository.findActiveById(temporal.id())).isEmpty();
    }

    @Test
    void enforcesCaseInsensitivePartialUniqueNameAndAllowsOtherAccountsAndIdenticalCriteria() {
        MailAccount firstAccount = saveAccount("mail-filter-it-account-dup-1", team.id());
        MailAccount secondAccount = saveAccount("mail-filter-it-account-dup-2", team.id());
        MailFilter first = mailFilterRepository.save(newFilter(
                firstAccount.id(), "Factura Luz", CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5));

        assertThat(mailFilterRepository.existsVisibleName(
                firstAccount.id(), "FACTURA LUZ", null)).isTrue();
        assertThat(mailFilterRepository.existsVisibleName(
                firstAccount.id(), "FACTURA LUZ", first.id())).isFalse();
        assertThat(mailFilterRepository.existsVisibleName(
                secondAccount.id(), "FACTURA LUZ", null)).isFalse();

        assertThatThrownBy(() -> mailFilterRepository.save(newFilter(
                firstAccount.id(), "factura luz", CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5)))
                .isInstanceOf(MailFilterNameDuplicatedException.class);

        MailFilter sameCriteriaDifferentName = mailFilterRepository.save(newFilter(
                firstAccount.id(), "Factura Agua", CRITERIA, "EXAMPLE_WATER_INVOICE", 5));
        assertThat(sameCriteriaDifferentName.criteria()).isEqualTo(CRITERIA);
        MailFilter otherAccountSameName = mailFilterRepository.save(newFilter(
                secondAccount.id(), "FACTURA LUZ", CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5));
        assertThat(otherAccountSameName.accountId()).isEqualTo(secondAccount.id());

        mailFilterRepository.save(first.markDeleted());
        assertThat(mailFilterRepository.existsVisibleName(
                firstAccount.id(), "factura luz", null)).isFalse();
        MailFilter reusedName = mailFilterRepository.save(newFilter(
                firstAccount.id(), "FACTURA LUZ", CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5));
        assertThat(reusedName.id()).isNotEqualTo(first.id());
        assertThat(mailFilterRepository.existsByAccountIdIncludingDeleted(firstAccount.id()))
                .isTrue();
        assertThat(mailFilterRepository.existsByAccountIdIncludingDeleted(999999L)).isFalse();
    }

    @Test
    void findVisiblePageFiltersByScopeAccountAndStateOrdersByIdAndExcludesDeleted() {
        Group parent = saveGroup("mail-filter-it-parent", root.id());
        Group child = saveGroup("mail-filter-it-child", parent.id());
        Group outside = saveGroup("mail-filter-it-outside", root.id());
        MailAccount parentAccount = saveAccount("mail-filter-it-parent-acc", parent.id());
        MailAccount childAccount = saveAccount("mail-filter-it-child-acc", child.id());
        MailAccount outsideAccount = saveAccount("mail-filter-it-outside-acc", outside.id());

        MailFilter parentInactive = mailFilterRepository.save(newFilter(
                parentAccount.id(), "Parent inactive", CRITERIA, "EXAMPLE_A", 5));
        MailFilter parentActive = mailFilterRepository.save(newFilter(
                parentAccount.id(), "Parent active", CRITERIA, "EXAMPLE_A", 5).activate());
        MailFilter childInactive = mailFilterRepository.save(newFilter(
                childAccount.id(), "Child inactive", CRITERIA, "EXAMPLE_A", 5));
        mailFilterRepository.save(newFilter(
                outsideAccount.id(), "Outside", CRITERIA, "EXAMPLE_A", 5));
        MailFilter deleted = mailFilterRepository.save(newFilter(
                parentAccount.id(), "Deleted", CRITERIA, "EXAMPLE_A", 5));
        mailFilterRepository.save(deleted.markDeleted());

        Set<Long> visible = Set.of(parent.id(), child.id());
        MailFilterPage all = mailFilterRepository.findVisiblePage(
                visible, new MailFilterQuery(null, null, 0, 20));
        assertThat(all.content()).extracting(MailFilter::id)
                .containsExactly(parentInactive.id(), parentActive.id(), childInactive.id());
        assertThat(all.totalElements()).isEqualTo(3);
        assertThat(all.totalPages()).isEqualTo(1);
        assertThat(all.page()).isZero();
        assertThat(all.size()).isEqualTo(20);

        assertThat(mailFilterRepository.findVisiblePage(
                        visible, new MailFilterQuery(parentAccount.id(), null, 0, 20)).content())
                .extracting(MailFilter::id)
                .containsExactly(parentInactive.id(), parentActive.id());
        assertThat(mailFilterRepository.findVisiblePage(
                        visible, new MailFilterQuery(null, true, 0, 20)).content())
                .extracting(MailFilter::id).containsExactly(parentActive.id());
        assertThat(mailFilterRepository.findVisiblePage(
                        visible, new MailFilterQuery(parentAccount.id(), false, 0, 20)).content())
                .extracting(MailFilter::id).containsExactly(parentInactive.id());

        MailFilterPage firstPage = mailFilterRepository.findVisiblePage(
                visible, new MailFilterQuery(null, null, 0, 2));
        assertThat(firstPage.content()).extracting(MailFilter::id)
                .containsExactly(parentInactive.id(), parentActive.id());
        assertThat(firstPage.totalElements()).isEqualTo(3);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(mailFilterRepository.findVisiblePage(
                        visible, new MailFilterQuery(null, null, 1, 2)).content())
                .extracting(MailFilter::id).containsExactly(childInactive.id());
        MailFilterPage beyond = mailFilterRepository.findVisiblePage(
                visible, new MailFilterQuery(null, null, 5, 2));
        assertThat(beyond.content()).isEmpty();
        assertThat(beyond.totalElements()).isEqualTo(3);

        assertThat(mailFilterRepository.findVisiblePage(
                Set.of(), new MailFilterQuery(null, null, 0, 20)).content()).isEmpty();
        assertThat(mailFilterRepository.findVisiblePage(
                        visible, new MailFilterQuery(outsideAccount.id(), null, 0, 20)).content())
                .isEmpty();
    }

    @Test
    void findAllActiveReturnsActiveNonDeletedFiltersFromAllAccountsOrderedById() {
        MailAccount firstAccount = saveAccount("mail-filter-it-global-active-1", team.id());
        MailAccount secondAccount = saveAccount("mail-filter-it-global-active-2", team.id());
        mailFilterRepository.save(newFilter(
                firstAccount.id(), "Global inactive", CRITERIA, "EXAMPLE_A", 5));
        MailFilter activeFirst = mailFilterRepository.save(newFilter(
                firstAccount.id(), "Global active first", CRITERIA, "EXAMPLE_A", 5).activate());
        MailFilter deleted = mailFilterRepository.save(newFilter(
                firstAccount.id(), "Global deleted", CRITERIA, "EXAMPLE_A", 5).activate());
        mailFilterRepository.save(deleted.markDeleted());
        MailFilter activeSecond = mailFilterRepository.save(newFilter(
                secondAccount.id(), "Global active second", CRITERIA, "EXAMPLE_A", 5).activate());

        assertThat(mailFilterRepository.findAllActive().stream()
                .filter(filter -> filter.accountId().equals(firstAccount.id())
                        || filter.accountId().equals(secondAccount.id())))
                .extracting(MailFilter::id)
                .containsExactly(activeFirst.id(), activeSecond.id());
    }

    @Test
    void findActiveByAccountIdReturnsOnlyActiveNonDeletedFiltersOrderedById() {
        MailAccount account = saveAccount("mail-filter-it-account-active", team.id());
        MailAccount otherAccount = saveAccount("mail-filter-it-account-active-other", team.id());
        MailFilter inactive = mailFilterRepository.save(newFilter(
                account.id(), "Inactive", CRITERIA, "EXAMPLE_A", 5));
        MailFilter activeFirst = mailFilterRepository.save(newFilter(
                account.id(), "Active first", CRITERIA, "EXAMPLE_A", 5).activate());
        MailFilter activeSecond = mailFilterRepository.save(newFilter(
                account.id(), "Active second", CRITERIA, "EXAMPLE_A", 5).activate());
        MailFilter deleted = mailFilterRepository.save(newFilter(
                account.id(), "Deleted active", CRITERIA, "EXAMPLE_A", 5).activate());
        mailFilterRepository.save(deleted.markDeleted());
        mailFilterRepository.save(newFilter(
                otherAccount.id(), "Other active", CRITERIA, "EXAMPLE_A", 5).activate());

        assertThat(mailFilterRepository.findActiveByAccountId(account.id()))
                .extracting(MailFilter::id)
                .containsExactly(activeFirst.id(), activeSecond.id());
        assertThat(mailFilterRepository.findActiveByAccountId(otherAccount.id()))
                .extracting(MailFilter::name)
                .containsExactly("Other active");
        assertThat(mailFilterRepository.findActiveByAccountId(999999L)).isEmpty();
        assertThat(inactive.active()).isFalse();
    }

    @Test
    void usagePortsIncludeDeletedFiltersAndHistoryAdapterReturnsFalse() {
        MailAccount account = saveAccount("mail-filter-it-account-usage", team.id());

        assertThat(mailFilterUsagePort.hasFilters(account.id())).isFalse();
        assertThat(mailAccountUsagePort.hasData(account.id())).isFalse();
        assertThat(mailFilterRepository.existsByAccountIdIncludingDeleted(account.id())).isFalse();

        MailFilter saved = mailFilterRepository.save(newFilter(
                account.id(), "Usage filter", CRITERIA, "EXAMPLE_A", 5));
        assertThat(mailFilterHistoryPort.hasProcessingHistory(saved.id())).isFalse();

        MailFilter deleted = mailFilterRepository.save(saved.markDeleted());
        assertThat(mailFilterUsagePort.hasFilters(account.id())).isTrue();
        assertThat(mailAccountUsagePort.hasData(account.id())).isTrue();
        assertThat(mailFilterRepository.existsByAccountIdIncludingDeleted(account.id())).isTrue();
        assertThat(mailFilterHistoryPort.hasProcessingHistory(deleted.id())).isFalse();

        assertThatThrownBy(() -> mailAccountRepository.deleteById(account.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(mailAccountRepository.findById(account.id())).isPresent();
    }

    @Test
    void persistsProcessorPasswordEncryptedColumnWithValidatedSchema() {
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto"))
                .isEqualTo("validate");
        MailAccount account = saveAccount("mail-filter-it-account-password", team.id());

        MailFilter saved = mailFilterRepository.save(MailFilter.create(
                account.id(), "Factura con clave", null, CRITERIA,
                "IBERDROLA_ELECTRICITY_BILL", 5, NOW, "cifrado-centinela-1"));

        assertThat(saved.hasProcessorPassword()).isTrue();
        assertThat(saved.processorPasswordEncrypted()).isEqualTo("cifrado-centinela-1");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT data_type FROM information_schema.columns "
                        + "WHERE table_name = 'mail_filter' "
                        + "AND column_name = 'processor_password_encrypted'",
                String.class)).isEqualTo("text");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT processor_password_encrypted FROM mail_filter WHERE id = ?",
                String.class, saved.id())).isEqualTo("cifrado-centinela-1");
        assertThat(mailFilterRepository.findActiveById(saved.id()))
                .map(MailFilter::processorPasswordEncrypted)
                .contains("cifrado-centinela-1");

        MailFilter replaced = mailFilterRepository.save(saved.withDetails(
                "Factura con clave", "desc-1", account.id(), CRITERIA,
                "IBERDROLA_ELECTRICITY_BILL", 5, 0, "cifrado-centinela-2"));
        assertThat(replaced.processorPasswordEncrypted()).isEqualTo("cifrado-centinela-2");
        assertThat(replaced.version()).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT processor_password_encrypted FROM mail_filter WHERE id = ?",
                String.class, saved.id())).isEqualTo("cifrado-centinela-2");

        MailFilter kept = mailFilterRepository.save(replaced.withDetails(
                "Factura con clave", "desc-2", account.id(), CRITERIA,
                "IBERDROLA_ELECTRICITY_BILL", 5, 1));
        assertThat(kept.processorPasswordEncrypted()).isEqualTo("cifrado-centinela-2");
        assertThat(kept.version()).isEqualTo(2);

        MailFilter cleared = mailFilterRepository.save(kept.withDetails(
                "Factura con clave", "desc-2", account.id(), CRITERIA,
                "IBERDROLA_ELECTRICITY_BILL", 5, 2, null));
        assertThat(cleared.hasProcessorPassword()).isFalse();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT processor_password_encrypted FROM mail_filter WHERE id = ?",
                String.class, saved.id())).isNull();
        assertThat(mailFilterRepository.findActiveById(saved.id()))
                .map(MailFilter::hasProcessorPassword)
                .contains(false);
    }

    private MailFilter newFilter(
            Long accountId,
            String name,
            MailFilterCriteria criteria,
            String processorCode,
            int periodicityMinutes) {
        return MailFilter.create(
                accountId, name, null, criteria, processorCode, periodicityMinutes, NOW);
    }

    private MailAccount saveAccount(String name, Long groupId) {
        return mailAccountRepository.save(new MailAccount(
                null, name, name + "@example.com", null, groupId, MailAccountStatus.PENDING_AUTH,
                null, null, null, null, NOW, 0));
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM mail_filter WHERE account_id IN "
                + "(SELECT id FROM mail_account WHERE name LIKE 'mail-filter-it-%')");
        jdbcTemplate.update("DELETE FROM mail_account WHERE name LIKE 'mail-filter-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'mail-filter-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
