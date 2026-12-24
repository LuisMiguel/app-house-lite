package com.apphouse.groups.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.groups.api.dto.GroupResponse;
import com.apphouse.groups.api.dto.GroupTreeNodeResponse;
import com.apphouse.groups.api.dto.GroupUserPageResponse;
import com.apphouse.groups.api.dto.GroupUserResponse;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupUserPage;
import com.apphouse.groups.domain.model.GroupUserSummary;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class GroupResponseMapperTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-24T10:00:00Z");

    private final GroupResponseMapper mapper = new GroupResponseMapper();

    @Test
    void mapsGroupToResponse() {
        Group group = new Group(3L, "Child", "desc", 2L, CREATED_AT, 4);

        GroupResponse response = mapper.toResponse(group);

        assertThat(response.id()).isEqualTo(3L);
        assertThat(response.name()).isEqualTo("Child");
        assertThat(response.description()).isEqualTo("desc");
        assertThat(response.parentId()).isEqualTo(2L);
        assertThat(response.createdAt()).isEqualTo(CREATED_AT);
        assertThat(response.version()).isEqualTo(4);
    }

    @Test
    void mapsGroupListToResponsesKeepingOrder() {
        List<GroupResponse> responses = mapper.toResponses(List.of(
                new Group(1L, "Root", null, null, CREATED_AT, 0),
                new Group(2L, "Child", null, 1L, CREATED_AT, 1)));

        assertThat(responses).extracting(GroupResponse::id).containsExactly(1L, 2L);
    }

    @Test
    void buildsThreeLevelTreeWithVisibleSubtreeAsRoot() {
        Group root = new Group(1L, "Root", null, null, CREATED_AT, 0);
        Group child = new Group(2L, "Child", null, 1L, CREATED_AT, 0);
        Group grandChild = new Group(3L, "Grand child", null, 2L, CREATED_AT, 0);
        Group sibling = new Group(4L, "Sibling", null, 1L, CREATED_AT, 0);

        List<GroupTreeNodeResponse> tree = mapper.toTree(List.of(root, child, grandChild, sibling));

        assertThat(tree).hasSize(1);
        GroupTreeNodeResponse rootNode = tree.getFirst();
        assertThat(rootNode.id()).isEqualTo(1L);
        assertThat(rootNode.children()).extracting(GroupTreeNodeResponse::id)
                .containsExactly(2L, 4L);
        GroupTreeNodeResponse childNode = rootNode.children().getFirst();
        assertThat(childNode.children()).extracting(GroupTreeNodeResponse::id)
                .containsExactly(3L);
        assertThat(childNode.children().getFirst().children()).isEmpty();
    }

    @Test
    void buildsTreeTreatingOrphanChildAsRootWhenParentOutsideVisibleSubtree() {
        Group scopeRoot = new Group(2L, "Scope", null, 1L, CREATED_AT, 0);
        Group child = new Group(3L, "Child", null, 2L, CREATED_AT, 0);

        List<GroupTreeNodeResponse> tree = mapper.toTree(List.of(scopeRoot, child));

        assertThat(tree).hasSize(1);
        assertThat(tree.getFirst().id()).isEqualTo(2L);
        assertThat(tree.getFirst().children()).extracting(GroupTreeNodeResponse::id)
                .containsExactly(3L);
    }

    @Test
    void treeNodeDefaultsNullChildrenToEmptyList() {
        GroupTreeNodeResponse node = new GroupTreeNodeResponse(
                1L, "Root", null, null, CREATED_AT, 0, null);

        assertThat(node.children()).isEmpty();
    }

    @Test
    void mapsUserSummaryToResponse() {
        GroupUserSummary summary = new GroupUserSummary(
                9L, "user@example.com", "Jane", "Doe", "APPROVED");

        GroupUserResponse response = mapper.toUserResponse(summary);

        assertThat(response.id()).isEqualTo(9L);
        assertThat(response.email()).isEqualTo("user@example.com");
        assertThat(response.firstName()).isEqualTo("Jane");
        assertThat(response.lastName()).isEqualTo("Doe");
        assertThat(response.status()).isEqualTo("APPROVED");
    }

    @Test
    void mapsUserPageWithPaginationMetadata() {
        GroupUserPage page = new GroupUserPage(
                List.of(new GroupUserSummary(
                        9L, "user@example.com", "Jane", "Doe", "APPROVED")),
                1, 2, 3, 2);

        GroupUserPageResponse response = mapper.toUserPage(page);

        assertThat(response.content()).hasSize(1);
        assertThat(response.content().getFirst().email()).isEqualTo("user@example.com");
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(3);
        assertThat(response.totalPages()).isEqualTo(2);
    }

    @Test
    void pageSummariesDefaultNullContentToEmptyList() {
        assertThat(new GroupUserPage(null, 0, 20, 0, 0).content()).isEmpty();
        assertThat(new GroupUserPageResponse(null, 0, 20, 0, 0).content()).isEmpty();
    }
}
