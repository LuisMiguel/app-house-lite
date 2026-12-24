package com.apphouse.groups.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GroupTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-19T10:00:00Z");

    @Test
    void rootGroupCanBeBuiltFromSeed() {
        Group root = new Group(1L, "Root", "Root group", null, CREATED_AT);

        assertThat(root.id()).isEqualTo(1L);
        assertThat(root.parentId()).isNull();
        assertThat(root.createdAt()).isEqualTo(CREATED_AT);
    }

    @Test
    void newGroupMustHaveParent() {
        assertThatThrownBy(() -> new Group(null, "Child", null, null, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("root");
    }

    @Test
    void nameMustNotBeBlank() {
        assertThatThrownBy(() -> new Group(null, "   ", null, 1L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
        assertThatThrownBy(() -> new Group(null, null, null, 1L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
    }

    @Test
    void creationDateIsRequired() {
        assertThatThrownBy(() -> new Group(null, "Child", null, 1L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("creation date");
    }

    @Test
    void changeParentReturnsUpdatedCopy() {
        Group group = new Group(2L, "Child", "desc", 1L, CREATED_AT);

        Group moved = group.changeParent(3L, Set.of(2L, 4L));

        assertThat(moved.parentId()).isEqualTo(3L);
        assertThat(moved.id()).isEqualTo(2L);
        assertThat(moved.name()).isEqualTo("Child");
        assertThat(moved.description()).isEqualTo("desc");
        assertThat(moved.createdAt()).isEqualTo(CREATED_AT);
        assertThat(group.parentId()).isEqualTo(1L);
    }

    @Test
    void changeParentRejectsNullParent() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT);

        assertThatThrownBy(() -> group.changeParent(null, Set.of(2L)))
                .isInstanceOf(InvalidGroupHierarchyException.class)
                .hasMessageContaining("parent");
    }

    @Test
    void changeParentRejectsSelf() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT);

        assertThatThrownBy(() -> group.changeParent(2L, Set.of(2L, 3L)))
                .isInstanceOf(InvalidGroupHierarchyException.class)
                .hasMessageContaining("own parent");
    }

    @Test
    void changeParentRejectsDescendantInThreeLevelSubtree() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT);

        assertThatThrownBy(() -> group.changeParent(4L, Set.of(2L, 3L, 4L)))
                .isInstanceOf(InvalidGroupHierarchyException.class)
                .hasMessageContaining("descendant");
    }

    @Test
    void changeParentAcceptsParentOutsideSubtreeWhenSubtreeIsNull() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT);

        Group moved = group.changeParent(9L, null);

        assertThat(moved.parentId()).isEqualTo(9L);
    }

    @Test
    void versionDefaultsToZeroAndChangeParentKeepsVersion() {
        Group legacy = new Group(2L, "Child", null, 1L, CREATED_AT);
        Group versioned = new Group(2L, "Child", null, 1L, CREATED_AT, 5);

        Group moved = versioned.changeParent(3L, Set.of(2L));

        assertThat(legacy.version()).isZero();
        assertThat(versioned.version()).isEqualTo(5);
        assertThat(moved.version()).isEqualTo(5);
    }

    @Test
    void withDetailsUpdatesNameAndDescriptionKeepingIdentityAndSettingVersion() {
        Group group = new Group(2L, "Child", "old desc", 1L, CREATED_AT, 3);

        Group updated = group.withDetails("New name", "new desc", 7);

        assertThat(updated.id()).isEqualTo(2L);
        assertThat(updated.name()).isEqualTo("New name");
        assertThat(updated.description()).isEqualTo("new desc");
        assertThat(updated.parentId()).isEqualTo(1L);
        assertThat(updated.createdAt()).isEqualTo(CREATED_AT);
        assertThat(updated.version()).isEqualTo(7);
    }

    @Test
    void withDetailsAllowsNullDescriptionAndKeepsNullParentForRoot() {
        Group root = new Group(1L, "Root", "desc", null, CREATED_AT, 4);

        Group updated = root.withDetails("Renamed root", null, 4);

        assertThat(updated.name()).isEqualTo("Renamed root");
        assertThat(updated.description()).isNull();
        assertThat(updated.parentId()).isNull();
        assertThat(updated.version()).isEqualTo(4);
    }

    @Test
    void withDetailsRejectsBlankName() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT, 0);

        assertThatThrownBy(() -> group.withDetails("   ", null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
    }

    @Test
    void changeParentWithVersionUsesProvidedVersion() {
        Group group = new Group(2L, "Child", "desc", 1L, CREATED_AT, 5);

        Group moved = group.changeParent(3L, Set.of(2L, 4L), 9);

        assertThat(moved.parentId()).isEqualTo(3L);
        assertThat(moved.id()).isEqualTo(2L);
        assertThat(moved.name()).isEqualTo("Child");
        assertThat(moved.description()).isEqualTo("desc");
        assertThat(moved.createdAt()).isEqualTo(CREATED_AT);
        assertThat(moved.version()).isEqualTo(9);
    }

    @Test
    void changeParentCycleThrowsGroupCycleExceptionCompatibleWithHierarchyException() {
        Group group = new Group(2L, "Child", null, 1L, CREATED_AT, 0);

        assertThatThrownBy(() -> group.changeParent(4L, Set.of(2L, 4L), 0))
                .isInstanceOf(GroupCycleException.class)
                .isInstanceOf(InvalidGroupHierarchyException.class);
        assertThatThrownBy(() -> group.changeParent(2L, Set.of(2L), 0))
                .isInstanceOf(GroupCycleException.class);
    }
}
