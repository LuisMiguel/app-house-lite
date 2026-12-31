package com.apphouse.mailfilters.domain.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProcessorPasswordTest {

    private static final String SENTINEL = "centinela-contrasena-secreta";

    @Test
    void absentAndUnavailableStatesNeverRevealAndRedactToString() {
        ProcessorPassword absent = ProcessorPassword.absent();
        ProcessorPassword unavailable = ProcessorPassword.unavailable();

        assertThat(absent.state()).isEqualTo(ProcessorPassword.State.ABSENT);
        assertThat(unavailable.state()).isEqualTo(ProcessorPassword.State.UNAVAILABLE);
        assertThat(absent.isPresent()).isFalse();
        assertThat(unavailable.isPresent()).isFalse();
        assertThatThrownBy(absent::reveal).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(unavailable::reveal).isInstanceOf(IllegalStateException.class);
        assertThat(absent.toString()).isEqualTo("ProcessorPassword[state=ABSENT, value=null]");
        assertThat(unavailable.toString())
                .isEqualTo("ProcessorPassword[state=UNAVAILABLE, value=null]");
    }

    @Test
    void presentRevealsValueAndRedactsToString() {
        ProcessorPassword present = ProcessorPassword.present(SENTINEL);

        assertThat(present.state()).isEqualTo(ProcessorPassword.State.PRESENT);
        assertThat(present.isPresent()).isTrue();
        assertThat(present.reveal()).isEqualTo(SENTINEL);
        assertThat(present.toString())
                .contains("state=PRESENT")
                .contains("REDACTED")
                .doesNotContain(SENTINEL);
    }

    @Test
    void presentRejectsNullOrEmptyValue() {
        assertThatThrownBy(() -> ProcessorPassword.present(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProcessorPassword.present(""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void contextDefaultsToAbsentWithFourArgumentsAndKeepsRedactedPassword() {
        MailMessageRecord message = new MailMessageRecord(
                1L, 2L, "gmail-1", "thread-1", "sender@example.com", List.of("dest@example.com"),
                "Factura", Instant.parse("2026-12-25T10:00:00Z"), Instant.parse("2026-12-25T11:00:00Z"),
                true, "snippet");
        List<MailAttachment> attachments =
                List.of(new MailAttachment("factura.pdf", "application/pdf", new byte[] {1}));
        MailFilter filter = MailFilter.create(
                2L, "filter", null,
                new MailFilterCriteria(new TextCriterion(MatchMode.CONTAINS, "factura"),
                        null, null, null, null),
                "IBERDROLA_ELECTRICITY_BILL", 5, Instant.parse("2026-12-25T10:00:00Z"));

        MailProcessingContext defaultContext =
                new MailProcessingContext(message, attachments, 9L, filter);
        assertThat(defaultContext.processorPassword().state())
                .isEqualTo(ProcessorPassword.State.ABSENT);
        assertThat(defaultContext.attachments()).isEqualTo(attachments);

        MailProcessingContext withPassword = new MailProcessingContext(
                message, attachments, 9L, filter, ProcessorPassword.present(SENTINEL));
        assertThat(withPassword.processorPassword().reveal()).isEqualTo(SENTINEL);
        assertThat(withPassword.toString()).doesNotContain(SENTINEL);

        MailProcessingContext nullPassword = new MailProcessingContext(
                message, attachments, 9L, filter, null);
        assertThat(nullPassword.processorPassword().state())
                .isEqualTo(ProcessorPassword.State.ABSENT);
    }
}
