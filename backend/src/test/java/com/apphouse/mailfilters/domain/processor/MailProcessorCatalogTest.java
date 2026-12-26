package com.apphouse.mailfilters.domain.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MailProcessorCatalogTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    @Test
    void listsCodesSortedFindsByCodeAndContains() {
        MailProcessor first = processor("EXAMPLE_WATER_INVOICE");
        MailProcessor second = processor("EXAMPLE_LIGHT_INVOICE");
        MailProcessorCatalog catalog = new MailProcessorCatalog(List.of(first, second));

        assertThat(catalog.codes())
                .containsExactly("EXAMPLE_LIGHT_INVOICE", "EXAMPLE_WATER_INVOICE");
        assertThat(catalog.findByCode("EXAMPLE_LIGHT_INVOICE")).contains(second);
        assertThat(catalog.findByCode("EXAMPLE_WATER_INVOICE")).contains(first);
        assertThat(catalog.findByCode("missing")).isEmpty();
        assertThat(catalog.findByCode(null)).isEmpty();
        assertThat(catalog.contains("EXAMPLE_LIGHT_INVOICE")).isTrue();
        assertThat(catalog.contains("missing")).isFalse();
        assertThat(catalog.contains(null)).isFalse();
        assertThat(new MailProcessorCatalog(List.of()).codes()).isEmpty();
    }

    @Test
    void rejectsNullListNullProcessorBlankAndDuplicateCodes() {
        assertThatThrownBy(() -> new MailProcessorCatalog(null))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new MailProcessorCatalog(
                java.util.Arrays.asList((MailProcessor) null)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new MailProcessorCatalog(List.of(processor(null))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new MailProcessorCatalog(List.of(processor("  "))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new MailProcessorCatalog(
                List.of(processor("EXAMPLE_A"), processor("EXAMPLE_A"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("EXAMPLE_A");
    }

    @Test
    void catalogIsNotAffectedByLaterInputListChanges() {
        List<MailProcessor> processors = new ArrayList<>();
        processors.add(processor("EXAMPLE_A"));
        MailProcessorCatalog catalog = new MailProcessorCatalog(processors);
        processors.add(processor("EXAMPLE_B"));

        assertThat(catalog.codes()).containsExactly("EXAMPLE_A");
    }

    @Test
    void processingResultValidatesSuccessAndFailure() {
        ProcessingResult success = ProcessingResult.success();
        assertThat(success.isSuccess()).isTrue();
        assertThat(success.reason()).isNull();
        assertThat(success).isEqualTo(new ProcessingResult(true, null));
        assertThat(success.hashCode()).isEqualTo(new ProcessingResult(true, null).hashCode());
        assertThat(success.toString()).contains("success=true");

        ProcessingResult failure = ProcessingResult.failure("Invoice missing");
        assertThat(failure.isSuccess()).isFalse();
        assertThat(failure.reason()).isEqualTo("Invoice missing");
        assertThat(failure).isEqualTo(new ProcessingResult(false, "Invoice missing"));
        assertThat(failure).isNotEqualTo(success);
        assertThat(failure).isNotEqualTo(ProcessingResult.failure("Other reason"));
        assertThat(ProcessingResult.failure("a".repeat(500)).reason()).hasSize(500);

        assertThatThrownBy(() -> new ProcessingResult(true, "reason"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProcessingResult.failure(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProcessingResult.failure("  "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProcessingResult.failure("a".repeat(501)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void processingContextValidatesAndCopiesAttachments() {
        MailFilter filter = MailFilter.create(
                1L, "Filter", null,
                new MailFilterCriteria(null, null, true, null, null),
                "EXAMPLE_A", 5, NOW);
        MailMessageRecord message = new MailMessageRecord(
                null, 1L, "g-1", "t-1", "sender@example.com", List.of("to@example.com"),
                "Subject", NOW, NOW, true, "snippet");
        MailAttachment attachment = new MailAttachment("a.pdf", "application/pdf", new byte[] {1});

        MailProcessingContext context = new MailProcessingContext(
                message, List.of(attachment), 7L, filter);
        assertThat(context.message()).isEqualTo(message);
        assertThat(context.attachments()).containsExactly(attachment);
        assertThat(context.ownerGroupId()).isEqualTo(7L);
        assertThat(context.filter()).isEqualTo(filter);
        assertThat(new MailProcessingContext(message, null, 7L, filter).attachments()).isEmpty();

        assertThatThrownBy(() -> new MailProcessingContext(null, List.of(), 7L, filter))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailProcessingContext(message, List.of(), null, filter))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailProcessingContext(message, List.of(), 7L, null))
                .isInstanceOf(IllegalArgumentException.class);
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
