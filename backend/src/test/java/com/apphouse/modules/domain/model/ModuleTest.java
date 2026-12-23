package com.apphouse.modules.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ModuleTest {

    @Test
    void validModuleKeepsData() {
        Module module = new Module(1L, "users", "Users", "Users module", true);

        assertThat(module.code()).isEqualTo("users");
        assertThat(module.name()).isEqualTo("Users");
        assertThat(module.description()).isEqualTo("Users module");
        assertThat(module.active()).isTrue();
    }

    @Test
    void codeMustNotBeBlank() {
        assertThatThrownBy(() -> new Module(null, " ", "Users", null, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("code");
        assertThatThrownBy(() -> new Module(null, null, "Users", null, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("code");
    }

    @Test
    void nameMustNotBeBlank() {
        assertThatThrownBy(() -> new Module(null, "users", "", null, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
        assertThatThrownBy(() -> new Module(null, "users", null, null, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
    }

    @Test
    void versionDefaultsToZeroAndExplicitVersionIsKept() {
        Module legacy = new Module(1L, "users", "Users", null, true);
        Module versioned = new Module(1L, "users", "Users", null, true, 3);

        assertThat(legacy.version()).isZero();
        assertThat(versioned.version()).isEqualTo(3);
    }
}
