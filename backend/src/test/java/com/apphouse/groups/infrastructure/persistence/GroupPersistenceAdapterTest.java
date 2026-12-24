package com.apphouse.groups.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupNameDuplicatedException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

class GroupPersistenceAdapterTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-19T10:00:00Z");

    private final GroupSpringDataRepository repository =
            mock(GroupSpringDataRepository.class);
    private final GroupPersistenceAdapter adapter =
            new GroupPersistenceAdapter(repository, new GroupMapper());

    @Test
    void findByIdDelegatesAndMaps() {
        GroupJpaEntity entity = new GroupJpaEntity(1L, "Root", null, null, CREATED_AT);
        given(repository.findById(1L)).willReturn(Optional.of(entity));

        Optional<Group> result = adapter.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("Root");
    }

    @Test
    void findByIdReturnsEmptyWhenMissing() {
        given(repository.findById(9L)).willReturn(Optional.empty());

        assertThat(adapter.findById(9L)).isEmpty();
    }

    @Test
    void findRootDelegatesAndMaps() {
        GroupJpaEntity root = new GroupJpaEntity(1L, "Root", null, null, CREATED_AT);
        given(repository.findByParentIdIsNull()).willReturn(Optional.of(root));

        assertThat(adapter.findRoot()).map(Group::id).contains(1L);
    }

    @Test
    void findSubtreeIncludingSelfMapsAllRows() {
        GroupJpaEntity first = new GroupJpaEntity(1L, "Root", null, null, CREATED_AT);
        GroupJpaEntity child = new GroupJpaEntity(2L, "Child", null, 1L, CREATED_AT);
        given(repository.findSubtreeIncludingSelf(1L)).willReturn(List.of(first, child));

        List<Group> subtree = adapter.findSubtreeIncludingSelf(1L);

        assertThat(subtree).extracting(Group::id).containsExactly(1L, 2L);
    }

    @Test
    void existsByParentIdDelegates() {
        given(repository.existsByParentId(1L)).willReturn(true);

        assertThat(adapter.existsByParentId(1L)).isTrue();
    }

    @Test
    void existsByParentIdAndNameDelegates() {
        given(repository.existsByParentIdAndName(1L, "Child")).willReturn(true);

        assertThat(adapter.existsByParentIdAndName(1L, "Child")).isTrue();
    }

    @Test
    void existsByParentIdAndNameAndIdNotDelegates() {
        given(repository.existsByParentIdAndNameAndIdNot(1L, "Child", 4L)).willReturn(true);

        assertThat(adapter.existsByParentIdAndNameAndIdNot(1L, "Child", 4L)).isTrue();
    }

    @Test
    void saveMapsEntityAndResult() {
        Group group = new Group(null, "Child", "desc", 1L, CREATED_AT);
        given(repository.saveAndFlush(any(GroupJpaEntity.class))).willAnswer(invocation -> {
            GroupJpaEntity entity = invocation.getArgument(0);
            return new GroupJpaEntity(
                    5L,
                    entity.getName(),
                    entity.getDescription(),
                    entity.getParentId(),
                    entity.getCreatedAt(),
                    1);
        });

        Group saved = adapter.save(group);

        ArgumentCaptor<GroupJpaEntity> captor = ArgumentCaptor.forClass(GroupJpaEntity.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getId()).isNull();
        assertThat(captor.getValue().getName()).isEqualTo("Child");
        assertThat(captor.getValue().getVersion()).isZero();
        assertThat(saved.id()).isEqualTo(5L);
        assertThat(saved.parentId()).isEqualTo(1L);
        assertThat(saved.version()).isEqualTo(1);
    }

    @Test
    void saveTranslatesSiblingNameUniqueViolationToGroupNameDuplicatedException() {
        Group group = new Group(null, "Duplicate", null, 1L, CREATED_AT);
        given(repository.saveAndFlush(any(GroupJpaEntity.class))).willThrow(
                new DataIntegrityViolationException(
                        "outer",
                        new RuntimeException("duplicate key value violates unique constraint "
                                + "\"ux_app_group_sibling_name\"")));

        assertThatThrownBy(() -> adapter.save(group))
                .isInstanceOf(GroupNameDuplicatedException.class);
    }

    @Test
    void saveTranslatesRootNameUniqueViolationToGroupNameDuplicatedException() {
        Group group = new Group(1L, "Duplicate root", null, null, CREATED_AT);
        given(repository.saveAndFlush(any(GroupJpaEntity.class))).willThrow(
                new DataIntegrityViolationException(
                        "duplicate key value violates unique constraint \"ux_app_group_root_name\""));

        assertThatThrownBy(() -> adapter.save(group))
                .isInstanceOf(GroupNameDuplicatedException.class);
    }

    @Test
    void savePropagatesOtherIntegrityViolations() {
        Group group = new Group(null, "Orphan", null, 999L, CREATED_AT);
        DataIntegrityViolationException failure = new DataIntegrityViolationException(
                "violates foreign key constraint fk_app_group_parent");
        given(repository.saveAndFlush(any(GroupJpaEntity.class))).willThrow(failure);

        assertThatThrownBy(() -> adapter.save(group))
                .isSameAs(failure);
    }

    @Test
    void deleteByIdDeletesAndFlushes() {
        adapter.deleteById(7L);

        verify(repository).deleteById(7L);
        verify(repository).flush();
    }
}
