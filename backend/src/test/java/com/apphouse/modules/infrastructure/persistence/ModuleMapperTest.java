package com.apphouse.modules.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.modules.domain.model.Module;
import org.junit.jupiter.api.Test;

class ModuleMapperTest {

    private final ModuleMapper mapper = new ModuleMapper();

    @Test
    void mapsEntityToDomain() {
        ModuleJpaEntity entity =
                new ModuleJpaEntity(1L, "users", "Users", "Users module", true, 3);

        Module module = mapper.toDomain(entity);

        assertThat(module.id()).isEqualTo(1L);
        assertThat(module.code()).isEqualTo("users");
        assertThat(module.name()).isEqualTo("Users");
        assertThat(module.description()).isEqualTo("Users module");
        assertThat(module.active()).isTrue();
        assertThat(module.version()).isEqualTo(3);
    }

    @Test
    void mapsDomainToEntity() {
        Module module = new Module(2L, "groups", "Groups", "Groups module", false, 6);

        ModuleJpaEntity entity = mapper.toEntity(module);

        assertThat(entity.getId()).isEqualTo(2L);
        assertThat(entity.getCode()).isEqualTo("groups");
        assertThat(entity.getName()).isEqualTo("Groups");
        assertThat(entity.getDescription()).isEqualTo("Groups module");
        assertThat(entity.isActive()).isFalse();
        assertThat(entity.getVersion()).isEqualTo(6);
    }
}
