package com.apphouse.modules.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class DeclaredModuleTest {

    @Test
    void declaresTheFourSystemModulesInCode() {
        assertThat(Arrays.stream(DeclaredModule.values()).map(DeclaredModule::code))
                .containsExactly("users", "groups", "modules", "access-logs");
        assertThat(Arrays.stream(DeclaredModule.values()).allMatch(DeclaredModule::system))
                .isTrue();
    }

    @Test
    void recognizesOnlyDeclaredSystemCodes() {
        for (DeclaredModule declared : DeclaredModule.values()) {
            assertThat(DeclaredModule.isSystemCode(declared.code())).isTrue();
        }
        assertThat(DeclaredModule.isSystemCode("reports")).isFalse();
        assertThat(DeclaredModule.isSystemCode("")).isFalse();
        assertThat(DeclaredModule.isSystemCode(null)).isFalse();
    }
}
