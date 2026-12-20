package com.apphouse.groups.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupNotFoundException;
import com.apphouse.groups.domain.model.InvalidGroupHierarchyException;
import com.apphouse.groups.domain.port.out.GroupRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GroupHierarchyServiceTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-19T10:00:00Z");

    private final GroupRepository repository = mock(GroupRepository.class);
    private final GroupHierarchyService service = new GroupHierarchyService(repository);

    @Test
    void moveGroupValidatesAndSavesNewParent() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT);
        Group newParent = new Group(3L, "New parent", null, 1L, CREATED_AT);
        Group descendant = new Group(4L, "Descendant", null, 2L, CREATED_AT);
        given(repository.findById(2L)).willReturn(Optional.of(group));
        given(repository.findById(3L)).willReturn(Optional.of(newParent));
        given(repository.findSubtreeIncludingSelf(2L)).willReturn(List.of(group, descendant));
        given(repository.save(any(Group.class))).willAnswer(invocation -> invocation.getArgument(0));

        Group moved = service.moveGroup(2L, 3L);

        assertThat(moved.parentId()).isEqualTo(3L);
        verify(repository).save(any(Group.class));
    }

    @Test
    void moveGroupFailsWhenGroupDoesNotExist() {
        given(repository.findById(2L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.moveGroup(2L, 3L))
                .isInstanceOf(GroupNotFoundException.class)
                .hasMessageContaining("2");
        verify(repository, never()).save(any());
    }

    @Test
    void moveGroupFailsWhenNewParentDoesNotExist() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT);
        given(repository.findById(2L)).willReturn(Optional.of(group));
        given(repository.findById(3L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.moveGroup(2L, 3L))
                .isInstanceOf(GroupNotFoundException.class)
                .hasMessageContaining("3");
        verify(repository, never()).save(any());
    }

    @Test
    void moveGroupFailsWithoutRepositoryAccessWhenNewParentIsNull() {
        assertThatThrownBy(() -> service.moveGroup(2L, null))
                .isInstanceOf(InvalidGroupHierarchyException.class)
                .hasMessageContaining("parent");
        verifyNoInteractions(repository);
    }

    @Test
    void moveGroupRejectsCycleIntoOwnSubtree() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT);
        Group descendant = new Group(4L, "Descendant", null, 2L, CREATED_AT);
        given(repository.findById(2L)).willReturn(Optional.of(group));
        given(repository.findById(4L)).willReturn(Optional.of(descendant));
        given(repository.findSubtreeIncludingSelf(2L)).willReturn(List.of(group, descendant));

        assertThatThrownBy(() -> service.moveGroup(2L, 4L))
                .isInstanceOf(InvalidGroupHierarchyException.class)
                .hasMessageContaining("descendants");
        verify(repository, never()).save(any());
    }

    @Test
    void moveGroupRejectsSelfAsParent() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT);
        given(repository.findById(2L)).willReturn(Optional.of(group));
        given(repository.findSubtreeIncludingSelf(2L)).willReturn(List.of(group));

        assertThatThrownBy(() -> service.moveGroup(2L, 2L))
                .isInstanceOf(InvalidGroupHierarchyException.class)
                .hasMessageContaining("own parent");
        verify(repository, never()).save(any());
    }

    @Test
    void findSubtreeReturnsDescendantsIncludingSelf() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT);
        given(repository.findById(2L)).willReturn(Optional.of(group));
        given(repository.findSubtreeIncludingSelf(2L)).willReturn(List.of(group));

        assertThat(service.findSubtree(2L)).containsExactly(group);
    }

    @Test
    void findSubtreeFailsWhenGroupDoesNotExist() {
        given(repository.findById(2L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.findSubtree(2L))
                .isInstanceOf(GroupNotFoundException.class);
        verify(repository, never()).findSubtreeIncludingSelf(any());
    }
}
