package com.apphouse.groups.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.groups.domain.model.Group;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class GroupMapperTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-19T10:00:00Z");

    private final GroupMapper mapper = new GroupMapper();

    @Test
    void mapsEntityToDomain() {
        GroupJpaEntity entity = new GroupJpaEntity(1L, "Root", "desc", null, CREATED_AT, 2);

        Group group = mapper.toDomain(entity);

        assertThat(group.id()).isEqualTo(1L);
        assertThat(group.name()).isEqualTo("Root");
        assertThat(group.description()).isEqualTo("desc");
        assertThat(group.parentId()).isNull();
        assertThat(group.createdAt()).isEqualTo(CREATED_AT);
        assertThat(group.version()).isEqualTo(2);
    }

    @Test
    void mapsDomainToEntity() {
        Group group = new Group(2L, "Child", "desc", 1L, CREATED_AT, 5);

        GroupJpaEntity entity = mapper.toEntity(group);

        assertThat(entity.getId()).isEqualTo(2L);
        assertThat(entity.getName()).isEqualTo("Child");
        assertThat(entity.getDescription()).isEqualTo("desc");
        assertThat(entity.getParentId()).isEqualTo(1L);
        assertThat(entity.getCreatedAt()).isEqualTo(CREATED_AT);
        assertThat(entity.getVersion()).isEqualTo(5);
    }
}
