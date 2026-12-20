package com.apphouse.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.UserModuleRole;
import org.junit.jupiter.api.Test;

class UserModuleRoleMapperTest {

    private final UserModuleRoleMapper mapper = new UserModuleRoleMapper();

    @Test
    void mapsEntityToDomain() {
        UserModuleRoleJpaEntity entity =
                new UserModuleRoleJpaEntity(1L, 2L, ModuleRole.ADMIN);

        UserModuleRole role = mapper.toDomain(entity);

        assertThat(role).isEqualTo(new UserModuleRole(1L, 2L, ModuleRole.ADMIN));
    }

    @Test
    void mapsDomainToEntity() {
        UserModuleRoleJpaEntity entity =
                mapper.toEntity(new UserModuleRole(3L, 4L, ModuleRole.READER));

        assertThat(entity.getUserId()).isEqualTo(3L);
        assertThat(entity.getModuleId()).isEqualTo(4L);
        assertThat(entity.getRole()).isEqualTo(ModuleRole.READER);
    }
}
