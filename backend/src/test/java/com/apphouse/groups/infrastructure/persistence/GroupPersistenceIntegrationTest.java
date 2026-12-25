package com.apphouse.groups.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupNameDuplicatedException;
import com.apphouse.groups.domain.model.InvalidGroupHierarchyException;
import com.apphouse.groups.domain.port.in.GroupHierarchyUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.support.PostgresTestSupport;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

@SpringBootTest(properties = {
        "app.initial-admin-email=admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class GroupPersistenceIntegrationTest extends PostgresTestSupport {

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private GroupHierarchyUseCase groupHierarchyUseCase;

    @Autowired
    private ModuleRepository moduleRepository;

    @Test
    void seedDataCreatesSingleRootAndSystemModules() {
        assertThat(groupRepository.findRoot())
                .isPresent()
                .get()
                .satisfies(root -> assertThat(root.parentId()).isNull());
        assertThat(moduleRepository.findAll())
                .extracting(Module::code)
                .contains("users", "groups", "modules", "access-logs");
    }

    @Test
    void recursiveQueryReturnsSelfAndDescendantsOnThreeLevels() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group level1 = saveChild("subtree-level-1", root.id());
        Group level2 = saveChild("subtree-level-2", level1.id());
        Group level3 = saveChild("subtree-level-3", level2.id());

        List<Group> subtree = groupRepository.findSubtreeIncludingSelf(level1.id());

        assertThat(subtree)
                .extracting(Group::id)
                .containsExactlyInAnyOrder(level1.id(), level2.id(), level3.id());
        assertThat(groupRepository.findSubtreeIncludingSelf(root.id()))
                .extracting(Group::id)
                .contains(root.id(), level1.id(), level2.id(), level3.id());
        assertThat(groupRepository.findSubtreeIncludingSelf(level3.id()))
                .extracting(Group::id)
                .containsExactly(level3.id());
    }

    @Test
    void siblingNameIsUniqueUnderSameParent() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group parent = saveChild("sibling-parent", root.id());
        saveChild("duplicate-sibling", parent.id());

        assertThat(groupRepository.existsByParentIdAndName(parent.id(), "duplicate-sibling"))
                .isTrue();
        assertThat(groupRepository.existsByParentIdAndName(parent.id(), "missing-sibling"))
                .isFalse();
        assertThatThrownBy(() -> saveChild("duplicate-sibling", parent.id()))
                .isInstanceOf(GroupNameDuplicatedException.class);
    }

    @Test
    void queriesChildrenUniquenessExcludingSelfAndDeleteWithFlush() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group parent = saveChild("it-group-query-parent", root.id());
        Group first = saveChild("it-group-query-first", parent.id());
        Group second = saveChild("it-group-query-second", parent.id());

        assertThat(groupRepository.existsByParentId(parent.id())).isTrue();
        assertThat(groupRepository.existsByParentId(first.id())).isFalse();
        assertThat(groupRepository.existsByParentIdAndNameAndIdNot(
                parent.id(), "it-group-query-first", first.id())).isFalse();
        assertThat(groupRepository.existsByParentIdAndNameAndIdNot(
                parent.id(), "it-group-query-first", second.id())).isTrue();

        assertThatThrownBy(() -> groupRepository.deleteById(parent.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(groupRepository.findById(parent.id())).isPresent();

        groupRepository.deleteById(first.id());
        assertThat(groupRepository.findById(first.id())).isEmpty();
        groupRepository.deleteById(second.id());
        groupRepository.deleteById(parent.id());
        assertThat(groupRepository.findById(parent.id())).isEmpty();
    }

    @Test
    void savePropagatesNonNameIntegrityViolations() {
        Group orphan = new Group(
                null, "it-group-query-orphan", null, 999999L, Instant.now());

        assertThatThrownBy(() -> groupRepository.save(orphan))
                .isInstanceOf(DataIntegrityViolationException.class)
                .isNotInstanceOf(GroupNameDuplicatedException.class);
    }

    @Test
    void moveGroupRejectsCyclesAndAllowsValidMove() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group parent = saveChild("move-parent", root.id());
        Group child = saveChild("move-child", parent.id());
        Group grandchild = saveChild("move-grandchild", child.id());

        assertThatThrownBy(() -> groupHierarchyUseCase.moveGroup(parent.id(), grandchild.id()))
                .isInstanceOf(InvalidGroupHierarchyException.class);
        assertThat(groupRepository.findById(parent.id()).orElseThrow().parentId())
                .isEqualTo(root.id());

        Group moved = groupHierarchyUseCase.moveGroup(grandchild.id(), root.id());

        assertThat(moved.parentId()).isEqualTo(root.id());
        assertThat(moved.version()).isEqualTo(1);
        assertThat(groupHierarchyUseCase.findSubtree(parent.id()))
                .extracting(Group::id)
                .containsExactlyInAnyOrder(parent.id(), child.id());
    }

    @Test
    void optimisticLockConflictDetectedOnStaleGroupVersion() {
        Group root = groupRepository.findRoot().orElseThrow();
        Group saved = saveChild("optimistic-group", root.id());
        assertThat(saved.version()).isZero();

        Group updated = groupRepository.save(new Group(
                saved.id(), saved.name(), "updated description", saved.parentId(),
                saved.createdAt(), saved.version()));
        assertThat(updated.version()).isEqualTo(1);

        Group stale = new Group(
                saved.id(), saved.name(), "stale description", saved.parentId(),
                saved.createdAt(), saved.version());
        assertThatThrownBy(() -> groupRepository.save(stale))
                .isInstanceOf(OptimisticLockingFailureException.class);

        Group reloaded = groupRepository.findById(saved.id()).orElseThrow();
        assertThat(reloaded.description()).isEqualTo("updated description");
        assertThat(reloaded.version()).isEqualTo(1);
    }

    private Group saveChild(String name, Long parentId) {
        return groupRepository.save(
                new Group(null, name, "integration test", parentId, Instant.now()));
    }
}
