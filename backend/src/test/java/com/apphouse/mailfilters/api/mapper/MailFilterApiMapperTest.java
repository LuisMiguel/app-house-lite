package com.apphouse.mailfilters.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.mailfilters.api.dto.CreateMailFilterRequest;
import com.apphouse.mailfilters.api.dto.MailFilterCriteriaDto;
import com.apphouse.mailfilters.api.dto.UpdateMailFilterRequest;
import com.apphouse.mailfilters.domain.model.InvalidProcessorPasswordChangeException;
import com.apphouse.mailfilters.domain.model.ProcessorPasswordChange;
import org.junit.jupiter.api.Test;

class MailFilterApiMapperTest {

    private static final String SENTINEL = "centinela-api-secreto-123";
    private static final MailFilterCriteriaDto CRITERIA =
            new MailFilterCriteriaDto(null, null, true, null, null);

    private final MailFilterApiMapper mapper = new MailFilterApiMapper();

    @Test
    void createPasswordChangeTreatsNullAndEmptyAsKeepAndRedactsValue() {
        assertThat(mapper.toCreatePasswordChange(null)).isSameAs(ProcessorPasswordChange.KEEP);
        assertThat(mapper.toCreatePasswordChange("")).isSameAs(ProcessorPasswordChange.KEEP);

        ProcessorPasswordChange change = mapper.toCreatePasswordChange(SENTINEL);
        assertThat(change).isInstanceOf(ProcessorPasswordChange.Replace.class);
        ProcessorPasswordChange.Replace replace = (ProcessorPasswordChange.Replace) change;
        assertThat(replace.password().reveal()).isEqualTo(SENTINEL);
        assertThat(change.toString()).doesNotContain(SENTINEL);
    }

    @Test
    void updatePasswordChangeSupportsKeepReplaceClearAndRejectsConflictingInput() {
        assertThat(mapper.toUpdatePasswordChange(null, null))
                .isSameAs(ProcessorPasswordChange.KEEP);
        assertThat(mapper.toUpdatePasswordChange("", null))
                .isSameAs(ProcessorPasswordChange.KEEP);
        assertThat(mapper.toUpdatePasswordChange(null, false))
                .isSameAs(ProcessorPasswordChange.KEEP);
        assertThat(mapper.toUpdatePasswordChange("", false))
                .isSameAs(ProcessorPasswordChange.KEEP);
        assertThat(mapper.toUpdatePasswordChange(null, true))
                .isSameAs(ProcessorPasswordChange.CLEAR);
        assertThat(mapper.toUpdatePasswordChange("", true))
                .isSameAs(ProcessorPasswordChange.CLEAR);

        ProcessorPasswordChange replaced = mapper.toUpdatePasswordChange(SENTINEL, false);
        assertThat(replaced).isInstanceOf(ProcessorPasswordChange.Replace.class);
        assertThat(((ProcessorPasswordChange.Replace) replaced).password().reveal())
                .isEqualTo(SENTINEL);
        assertThat(replaced.toString()).doesNotContain(SENTINEL);

        assertThatThrownBy(() -> mapper.toUpdatePasswordChange(SENTINEL, true))
                .isInstanceOf(InvalidProcessorPasswordChangeException.class)
                .hasMessageNotContaining(SENTINEL);
    }

    @Test
    void requestDtosRedactProcessorPasswordInToString() {
        CreateMailFilterRequest create = new CreateMailFilterRequest(
                "name", "desc", 1L, CRITERIA, "EXAMPLE_A", 5, SENTINEL);
        assertThat(create.toString())
                .contains("processorPassword=REDACTED")
                .doesNotContain(SENTINEL);
        CreateMailFilterRequest createWithoutPassword = new CreateMailFilterRequest(
                "name", "desc", 1L, CRITERIA, "EXAMPLE_A", 5, null);
        assertThat(createWithoutPassword.toString()).contains("processorPassword=null");

        UpdateMailFilterRequest update = new UpdateMailFilterRequest(
                "name", "desc", 1L, CRITERIA, "EXAMPLE_A", 5, SENTINEL, true, 0);
        assertThat(update.toString())
                .contains("processorPassword=REDACTED")
                .contains("clearProcessorPassword=true")
                .doesNotContain(SENTINEL);
        UpdateMailFilterRequest updateWithoutPassword = new UpdateMailFilterRequest(
                "name", "desc", 1L, CRITERIA, "EXAMPLE_A", 5, null, null, 0);
        assertThat(updateWithoutPassword.toString()).contains("processorPassword=null");
    }
}
