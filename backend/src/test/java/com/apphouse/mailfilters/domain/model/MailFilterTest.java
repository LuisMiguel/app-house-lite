package com.apphouse.mailfilters.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class MailFilterTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final MailFilterCriteria CRITERIA =
            new MailFilterCriteria(null, null, true, null, null);

    @Test
    void createStartsInactiveNotDeletedWithVersionZero() {
        MailFilter filter = MailFilter.create(
                7L, "  Facturas ", "   ", CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5, NOW);

        assertThat(filter.id()).isNull();
        assertThat(filter.accountId()).isEqualTo(7L);
        assertThat(filter.name()).isEqualTo("  Facturas ");
        assertThat(filter.description()).isNull();
        assertThat(filter.criteria()).isEqualTo(CRITERIA);
        assertThat(filter.processorCode()).isEqualTo("EXAMPLE_LIGHT_INVOICE");
        assertThat(filter.periodicityMinutes()).isEqualTo(5);
        assertThat(filter.active()).isFalse();
        assertThat(filter.deleted()).isFalse();
        assertThat(filter.createdAt()).isEqualTo(NOW);
        assertThat(filter.version()).isZero();
    }

    @Test
    void validatesInvariantsAndLimits() {
        assertThat(MailFilter.create(
                1L, "a".repeat(120), "d".repeat(500), CRITERIA,
                "A".repeat(64), 1, NOW)).isNotNull();
        assertThat(MailFilter.create(
                1L, "name", "description", CRITERIA, "A", 1, NOW).description())
                .isEqualTo("description");

        assertThatThrownBy(() -> MailFilter.create(
                null, "name", null, CRITERIA, "A", 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, null, null, CRITERIA, "A", 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "   ", null, CRITERIA, "A", 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "a".repeat(121), null, CRITERIA, "A", 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", "d".repeat(501), CRITERIA, "A", 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", null, null, "A", 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", null, CRITERIA, null, 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", null, CRITERIA, "  ", 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", null, CRITERIA, "lowercase", 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", null, CRITERIA, "1ABC", 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", null, CRITERIA, "A-B", 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", null, CRITERIA, "A".repeat(65), 1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", null, CRITERIA, "A", 0, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", null, CRITERIA, "A", -1, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailFilter.create(
                1L, "name", null, CRITERIA, "A", 1, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilter(
                1L, 1L, "name", null, CRITERIA, "A", 1, false, false, NOW, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void withDetailsPreservesStateAndCreatedAtAndAppliesExpectedVersion() {
        MailFilter active = MailFilter.create(
                7L, "Name", "desc", CRITERIA, "EXAMPLE_A", 5, NOW)
                .activate();

        MailFilter updated = active.withDetails(
                "New name", "new desc", 9L,
                new MailFilterCriteria(null, new TextCriterion(MatchMode.REGEX, "^Factura"),
                        null, null, null),
                "EXAMPLE_B", 10, 3);

        assertThat(updated.id()).isEqualTo(active.id());
        assertThat(updated.name()).isEqualTo("New name");
        assertThat(updated.description()).isEqualTo("new desc");
        assertThat(updated.accountId()).isEqualTo(9L);
        assertThat(updated.criteria().subject().value()).isEqualTo("^Factura");
        assertThat(updated.processorCode()).isEqualTo("EXAMPLE_B");
        assertThat(updated.periodicityMinutes()).isEqualTo(10);
        assertThat(updated.active()).isTrue();
        assertThat(updated.deleted()).isFalse();
        assertThat(updated.createdAt()).isEqualTo(NOW);
        assertThat(updated.version()).isEqualTo(3);
    }

    @Test
    void activateDeactivateAndMarkDeletedProduceNewInstances() {
        MailFilter inactive = MailFilter.create(
                7L, "Name", null, CRITERIA, "EXAMPLE_A", 5, NOW);
        MailFilter active = inactive.activate();
        MailFilter deactivated = active.deactivate();
        MailFilter deleted = active.markDeleted();

        assertThat(inactive.active()).isFalse();
        assertThat(active.active()).isTrue();
        assertThat(active.deleted()).isFalse();
        assertThat(deactivated.active()).isFalse();
        assertThat(deactivated.deleted()).isFalse();
        assertThat(deleted.active()).isFalse();
        assertThat(deleted.deleted()).isTrue();
        assertThat(deleted.name()).isEqualTo("Name");
        assertThat(deleted.createdAt()).isEqualTo(NOW);
    }

    @Test
    void encryptedPasswordIsRedactedAndPreservedReplacedOrCleared() {
        MailFilter withPassword = MailFilter.create(
                7L, "Name", null, CRITERIA, "EXAMPLE_A", 5, NOW, "cifrado-centinela");

        assertThat(withPassword.hasProcessorPassword()).isTrue();
        assertThat(withPassword.processorPasswordEncrypted()).isEqualTo("cifrado-centinela");
        assertThat(withPassword.toString())
                .contains("processorPasswordEncrypted=REDACTED")
                .doesNotContain("cifrado-centinela");

        MailFilter withoutPassword = MailFilter.create(
                7L, "Name", null, CRITERIA, "EXAMPLE_A", 5, NOW);
        assertThat(withoutPassword.hasProcessorPassword()).isFalse();
        assertThat(withoutPassword.toString()).contains("processorPasswordEncrypted=null");

        MailFilter kept = withPassword.withDetails(
                "New", null, 7L, CRITERIA, "EXAMPLE_A", 5, 1);
        assertThat(kept.hasProcessorPassword()).isTrue();
        assertThat(kept.processorPasswordEncrypted()).isEqualTo("cifrado-centinela");

        MailFilter replaced = withPassword.withDetails(
                "New", null, 7L, CRITERIA, "EXAMPLE_A", 5, 1, "cifrado-nuevo");
        assertThat(replaced.processorPasswordEncrypted()).isEqualTo("cifrado-nuevo");

        MailFilter cleared = withPassword.withDetails(
                "New", null, 7L, CRITERIA, "EXAMPLE_A", 5, 1, null);
        assertThat(cleared.hasProcessorPassword()).isFalse();
        assertThat(cleared.processorPasswordEncrypted()).isNull();

        assertThat(withPassword.activate().processorPasswordEncrypted())
                .isEqualTo("cifrado-centinela");
        assertThat(withPassword.deactivate().processorPasswordEncrypted())
                .isEqualTo("cifrado-centinela");
        assertThat(withPassword.markDeleted().processorPasswordEncrypted())
                .isEqualTo("cifrado-centinela");
    }

    @Test
    void rejectsBlankEncryptedPassword() {
        assertThatThrownBy(() -> MailFilter.create(
                7L, "Name", null, CRITERIA, "EXAMPLE_A", 5, NOW, "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
