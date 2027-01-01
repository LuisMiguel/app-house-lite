package com.apphouse.mailfilters.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ProcessorPasswordTest {

    private static final String SENTINEL = "centinela-secreto-123";

    @Test
    void revealsValueAndRedactsToStringWithMaximumLength() {
        ProcessorPassword password = new ProcessorPassword(SENTINEL);

        assertThat(password.reveal()).isEqualTo(SENTINEL);
        assertThat(password.toString())
                .contains("REDACTED")
                .doesNotContain(SENTINEL);

        ProcessorPassword max = new ProcessorPassword("a".repeat(500));
        assertThat(max.reveal()).hasSize(500);

        assertThatThrownBy(() -> new ProcessorPassword("a".repeat(501)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProcessorPassword(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProcessorPassword(""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void passwordChangeVariantsRedactSecrets() {
        assertThat(ProcessorPasswordChange.KEEP.toString()).isEqualTo("KEEP");
        assertThat(ProcessorPasswordChange.CLEAR.toString()).isEqualTo("CLEAR");
        assertThat(ProcessorPasswordChange.KEEP).isEqualTo(new ProcessorPasswordChange.Keep());
        assertThat(ProcessorPasswordChange.CLEAR).isEqualTo(new ProcessorPasswordChange.Clear());

        ProcessorPasswordChange replace =
                ProcessorPasswordChange.replace(SENTINEL);
        assertThat(replace).isInstanceOf(ProcessorPasswordChange.Replace.class);
        ProcessorPasswordChange.Replace typed = (ProcessorPasswordChange.Replace) replace;
        assertThat(typed.password().reveal()).isEqualTo(SENTINEL);
        assertThat(replace.toString())
                .contains("REDACTED")
                .doesNotContain(SENTINEL);

        ProcessorPasswordChange fromValue =
                ProcessorPasswordChange.replace(new ProcessorPassword("otra"));
        assertThat(((ProcessorPasswordChange.Replace) fromValue).password().reveal())
                .isEqualTo("otra");

        assertThatThrownBy(() -> ProcessorPasswordChange.replace((ProcessorPassword) null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ProcessorPasswordChange.replace(""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void commandsValidateAllowedPasswordChanges() {
        MailFilterCriteria criteria = new MailFilterCriteria(null, null, true, null, null);

        assertThat(ProcessorPasswordChange.KEEP)
                .isInstanceOf(ProcessorPasswordChange.Keep.class);
        assertThat(new CreateMailFilterCommand(
                "name", null, 1L, criteria, "EXAMPLE_A", 5,
                ProcessorPasswordChange.KEEP)).isNotNull();
        assertThat(new CreateMailFilterCommand(
                "name", null, 1L, criteria, "EXAMPLE_A", 5)).isNotNull();
        assertThat(new CreateMailFilterCommand(
                "name", null, 1L, criteria, "EXAMPLE_A", 5,
                ProcessorPasswordChange.replace(SENTINEL))).isNotNull();
        assertThatThrownBy(() -> new CreateMailFilterCommand(
                "name", null, 1L, criteria, "EXAMPLE_A", 5, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CreateMailFilterCommand(
                "name", null, 1L, criteria, "EXAMPLE_A", 5,
                ProcessorPasswordChange.CLEAR))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CreateMailFilterCommand(
                "name", null, 1L, criteria, "EXAMPLE_A", 5, new ProcessorPasswordChange.Clear()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(new UpdateMailFilterCommand(
                "name", null, 1L, criteria, "EXAMPLE_A", 5, 0)).isNotNull();
        assertThat(new UpdateMailFilterCommand(
                "name", null, 1L, criteria, "EXAMPLE_A", 5,
                ProcessorPasswordChange.CLEAR, 0)).isNotNull();
        assertThat(new UpdateMailFilterCommand(
                "name", null, 1L, criteria, "EXAMPLE_A", 5,
                ProcessorPasswordChange.replace(SENTINEL), 0)).isNotNull();
        assertThatThrownBy(() -> new UpdateMailFilterCommand(
                "name", null, 1L, criteria, "EXAMPLE_A", 5, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
