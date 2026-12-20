package com.apphouse.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UserModuleRoleIdTest {

    @Test
    void exposesFieldsAndImplementsEquality() {
        UserModuleRoleId id = new UserModuleRoleId(1L, 2L);
        UserModuleRoleId same = new UserModuleRoleId(1L, 2L);
        UserModuleRoleId different = new UserModuleRoleId(1L, 3L);

        assertThat(id.getUserId()).isEqualTo(1L);
        assertThat(id.getModuleId()).isEqualTo(2L);
        assertThat(id).isEqualTo(id).isEqualTo(same).isNotEqualTo(different);
        assertThat(id.hashCode()).isEqualTo(same.hashCode());
        assertThat(id).isNotEqualTo(null).isNotEqualTo("other");
    }

    @Test
    void defaultConstructorLeavesNullFields() {
        UserModuleRoleId id = new UserModuleRoleId();

        assertThat(id.getUserId()).isNull();
        assertThat(id.getModuleId()).isNull();
        assertThat(id).isEqualTo(new UserModuleRoleId());
    }
}
