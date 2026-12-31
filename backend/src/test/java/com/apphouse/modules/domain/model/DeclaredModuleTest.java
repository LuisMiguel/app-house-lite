package com.apphouse.modules.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class DeclaredModuleTest {

    @Test
    void declaresTheFourSystemModulesAndThreeBusinessModulesInCode() {
        assertThat(Arrays.stream(DeclaredModule.values()).map(DeclaredModule::code))
                .containsExactly(
                        "users", "groups", "modules", "access-logs", "mailbox", "mail-filters",
                        "invoices");
        assertThat(Arrays.stream(DeclaredModule.values())
                .filter(DeclaredModule::system)
                .map(DeclaredModule::code))
                .containsExactly("users", "groups", "modules", "access-logs");
        assertThat(DeclaredModule.MAILBOX.system()).isFalse();
        assertThat(DeclaredModule.MAIL_FILTERS.system()).isFalse();
        assertThat(DeclaredModule.INVOICES.system()).isFalse();
    }

    @Test
    void recognizesOnlyDeclaredSystemCodes() {
        assertThat(DeclaredModule.isSystemCode("users")).isTrue();
        assertThat(DeclaredModule.isSystemCode("groups")).isTrue();
        assertThat(DeclaredModule.isSystemCode("modules")).isTrue();
        assertThat(DeclaredModule.isSystemCode("access-logs")).isTrue();
        assertThat(DeclaredModule.isSystemCode("mailbox")).isFalse();
        assertThat(DeclaredModule.isSystemCode("mail-filters")).isFalse();
        assertThat(DeclaredModule.isSystemCode("invoices")).isFalse();
        assertThat(DeclaredModule.isSystemCode("reports")).isFalse();
        assertThat(DeclaredModule.isSystemCode("")).isFalse();
        assertThat(DeclaredModule.isSystemCode(null)).isFalse();
    }
}
