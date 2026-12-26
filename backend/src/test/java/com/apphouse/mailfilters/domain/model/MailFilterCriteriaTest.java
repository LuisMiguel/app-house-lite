package com.apphouse.mailfilters.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class MailFilterCriteriaTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    @Test
    void textCriterionValidatesModeValueAndMaxLength() {
        assertThat(new TextCriterion(MatchMode.EQUALS, "value").value()).isEqualTo("value");
        assertThat(new TextCriterion(MatchMode.REGEX, "a".repeat(1000)).value())
                .hasSize(1000);

        assertThatThrownBy(() -> new TextCriterion(null, "value"))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> new TextCriterion(MatchMode.CONTAINS, null))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> new TextCriterion(MatchMode.CONTAINS, "   "))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> new TextCriterion(MatchMode.CONTAINS, "a".repeat(1001)))
                .isInstanceOf(InvalidFilterCriteriaException.class);
    }

    @Test
    void attachmentCriteriaRequiresAtLeastOneAndOnlyEqualsOrContainsWithFieldLimits() {
        assertThat(new AttachmentCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "factura"), null)
                .filename().value()).isEqualTo("factura");
        assertThat(new AttachmentCriteria(
                        null, new TextCriterion(MatchMode.EQUALS, "application/pdf"))
                .mimeType().mode()).isEqualTo(MatchMode.EQUALS);
        assertThat(new AttachmentCriteria(
                        new TextCriterion(MatchMode.EQUALS, "a".repeat(500)),
                        new TextCriterion(MatchMode.EQUALS, "b".repeat(255))))
                .isNotNull();

        assertThatThrownBy(() -> new AttachmentCriteria(null, null))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> new AttachmentCriteria(
                        new TextCriterion(MatchMode.REGEX, "factura"), null))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> new AttachmentCriteria(
                        null, new TextCriterion(MatchMode.REGEX, "application/pdf")))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> new AttachmentCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "a".repeat(501)), null))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> new AttachmentCriteria(
                        null, new TextCriterion(MatchMode.CONTAINS, "b".repeat(256))))
                .isInstanceOf(InvalidFilterCriteriaException.class);
    }

    @Test
    void criteriaRequiresAtLeastOneCriterion() {
        assertThatThrownBy(() -> new MailFilterCriteria(null, null, null, null, null))
                .isInstanceOf(InvalidFilterCriteriaException.class);

        assertThat(new MailFilterCriteria(
                new TextCriterion(MatchMode.EQUALS, "sender@example.com"),
                null, null, null, null)).isNotNull();
        assertThat(new MailFilterCriteria(
                new TextCriterion(MatchMode.EQUALS, "Subject"),
                null, null, null, null).sender().mode()).isEqualTo(MatchMode.EQUALS);
        assertThat(new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "@example.com"),
                null, null, null, null).sender().mode()).isEqualTo(MatchMode.CONTAINS);
        assertThat(new MailFilterCriteria(
                null, new TextCriterion(MatchMode.REGEX, "^Factura"), null, null, null))
                .isNotNull();
        assertThat(new MailFilterCriteria(null, null, true, null, null).hasAttachment())
                .isTrue();
        assertThat(new MailFilterCriteria(null, null, false, null, null).hasAttachment())
                .isFalse();
        assertThat(new MailFilterCriteria(null, null, null, new AttachmentCriteria(
                new TextCriterion(MatchMode.CONTAINS, "factura"), null), null)).isNotNull();
        assertThat(new MailFilterCriteria(null, null, null, null, NOW).receivedFrom())
                .isEqualTo(NOW);
    }

    @Test
    void criteriaRejectsSenderRegexAndFalseAttachmentContradictionAndLengths() {
        assertThatThrownBy(() -> new MailFilterCriteria(
                        new TextCriterion(MatchMode.REGEX, "sender"), null, null, null, null))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> new MailFilterCriteria(
                        null, null, false,
                        new AttachmentCriteria(
                                new TextCriterion(MatchMode.CONTAINS, "factura"), null),
                        null))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThat(new MailFilterCriteria(
                null, null, true,
                new AttachmentCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "factura"), null),
                null)).isNotNull();

        assertThat(new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "a".repeat(1000)),
                new TextCriterion(MatchMode.CONTAINS, "b".repeat(1000)),
                null, null, null)).isNotNull();
        assertThatThrownBy(() -> new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "a".repeat(1001)),
                null, null, null, null))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> new MailFilterCriteria(
                null, new TextCriterion(MatchMode.CONTAINS, "b".repeat(1001)),
                null, null, null))
                .isInstanceOf(InvalidFilterCriteriaException.class);
    }

    @Test
    void queryAndPagesValidateAndCopyContent() {
        assertThat(new MailFilterQuery(null, null, 0, 100).size()).isEqualTo(100);
        assertThat(new MailFilterQuery(1L, true, 2, 1).page()).isEqualTo(2);
        assertThatThrownBy(() -> new MailFilterQuery(null, null, -1, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterQuery(null, null, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterQuery(null, null, 0, 101))
                .isInstanceOf(IllegalArgumentException.class);

        MailFilter filter = MailFilter.create(
                1L, "Filter", null,
                new MailFilterCriteria(null, null, true, null, null),
                "EXAMPLE_A", 5, NOW);
        MailFilterPage page = new MailFilterPage(List.of(filter), 0, 20, 1, 1);
        assertThat(page.content()).containsExactly(filter);
        assertThat(new MailFilterPage(null, 0, 20, 0, 0).content()).isEmpty();

        MailMatchPage matchPage = new MailMatchPage(null, 0, 20, 0, 0);
        assertThat(matchPage.content()).isEmpty();
    }
}
