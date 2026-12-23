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

    @Test
    void withDetailsKeepsIdAndCodeAndUpdatesMutableFields() {
        Module original = new Module(7L, "reports", "Reports", "Old description", true, 2);

        Module updated = original.withDetails("Sales reports", "New description", false, 4);

        assertThat(updated.id()).isEqualTo(7L);
        assertThat(updated.code()).isEqualTo("reports");
        assertThat(updated.name()).isEqualTo("Sales reports");
        assertThat(updated.description()).isEqualTo("New description");
        assertThat(updated.active()).isFalse();
        assertThat(updated.version()).isEqualTo(4);
    }

    @Test
    void withDetailsValidatesName() {
        Module original = new Module(7L, "reports", "Reports", null, true, 2);

        assertThatThrownBy(() -> original.withDetails(" ", null, true, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
        assertThatThrownBy(() -> original.withDetails(null, null, true, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
    }
}
