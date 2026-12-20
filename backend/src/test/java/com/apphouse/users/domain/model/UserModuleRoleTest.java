package com.apphouse.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class UserModuleRoleTest {

    @Test
    void validAssignmentKeepsData() {
        UserModuleRole role = new UserModuleRole(1L, 2L, ModuleRole.ADMIN);

        assertThat(role.userId()).isEqualTo(1L);
        assertThat(role.moduleId()).isEqualTo(2L);
        assertThat(role.role()).isEqualTo(ModuleRole.ADMIN);
    }

    @Test
    void fieldsAreRequired() {
        assertThatThrownBy(() -> new UserModuleRole(null, 2L, ModuleRole.READER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User id");
        assertThatThrownBy(() -> new UserModuleRole(1L, null, ModuleRole.READER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Module id");
        assertThatThrownBy(() -> new UserModuleRole(1L, 2L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Role");
    }
}
