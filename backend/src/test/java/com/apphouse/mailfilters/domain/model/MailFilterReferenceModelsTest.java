package com.apphouse.mailfilters.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MailFilterReferenceModelsTest {

    @Test
    void accountOptionValidatesRequiredFieldsAndNormalizesBlankGroupName() {
        MailFilterAccountOption option = new MailFilterAccountOption(1L, "Cuenta", 2L, " ");
        assertThat(option.id()).isEqualTo(1L);
        assertThat(option.name()).isEqualTo("Cuenta");
        assertThat(option.groupId()).isEqualTo(2L);
        assertThat(option.groupName()).isNull();

        assertThat(new MailFilterAccountOption(1L, "Cuenta", 2L, "Grupo").groupName())
                .isEqualTo("Grupo");
        assertThatThrownBy(() -> new MailFilterAccountOption(null, "Cuenta", 2L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterAccountOption(1L, " ", 2L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterAccountOption(1L, null, 2L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterAccountOption(1L, "Cuenta", null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void limitsValidatePositiveBounds() {
        MailFilterLimits limits = new MailFilterLimits(1, 1);
        assertThat(limits.minPeriodicityMinutes()).isEqualTo(1);
        assertThat(limits.regexMaxLength()).isEqualTo(1);
        assertThatThrownBy(() -> new MailFilterLimits(0, 200))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterLimits(5, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
