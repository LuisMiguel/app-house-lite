package com.apphouse.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.users.domain.model.ModuleRole;
import org.junit.jupiter.api.Test;

class UserModuleRoleJpaEntityTest {

    @Test
    void newEntityIsReportedAsNewWithCompositeId() {
        UserModuleRoleJpaEntity entity =
                new UserModuleRoleJpaEntity(1L, 2L, ModuleRole.ADMIN);

        assertThat(entity.isNew()).isTrue();
        assertThat(entity.getId()).isEqualTo(new UserModuleRoleId(1L, 2L));
    }

    @Test
    void loadedEntityIsNotReportedAsNew() {
        UserModuleRoleJpaEntity entity =
                new UserModuleRoleJpaEntity(1L, 2L, ModuleRole.READER);

        entity.markNotNew();

        assertThat(entity.isNew()).isFalse();
    }
}
