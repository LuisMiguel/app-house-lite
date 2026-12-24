package com.apphouse.groups.api.mapper;

import com.apphouse.groups.api.dto.GroupResponse;
import com.apphouse.groups.api.dto.GroupTreeNodeResponse;
import com.apphouse.groups.api.dto.GroupUserPageResponse;
import com.apphouse.groups.api.dto.GroupUserResponse;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupUserPage;
import com.apphouse.groups.domain.model.GroupUserSummary;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Traduce modelos de dominio de grupos a DTOs públicos, incluida la construcción del árbol
 * anidado a partir de la lista plana del subárbol visible.
 */
@Component
public class GroupResponseMapper {

    public GroupResponse toResponse(Group group) {
        return new GroupResponse(
                group.id(),
                group.name(),
                group.description(),
                group.parentId(),
                group.createdAt(),
                group.version());
    }

    public List<GroupResponse> toResponses(List<Group> groups) {
        return groups.stream().map(this::toResponse).toList();
    }

    public List<GroupTreeNodeResponse> toTree(List<Group> groups) {
        Set<Long> visibleIds = new LinkedHashSet<>();
        groups.forEach(group -> visibleIds.add(group.id()));
        Map<Long, List<Group>> childrenByParent = new LinkedHashMap<>();
        List<Group> roots = new ArrayList<>();
        for (Group group : groups) {
            if (group.parentId() == null || !visibleIds.contains(group.parentId())) {
                roots.add(group);
            } else {
                childrenByParent.computeIfAbsent(group.parentId(), key -> new ArrayList<>())
                        .add(group);
            }
        }
        return roots.stream()
                .map(root -> toTreeNode(root, childrenByParent))
                .toList();
    }

    public GroupUserResponse toUserResponse(GroupUserSummary summary) {
        return new GroupUserResponse(
                summary.id(),
                summary.email(),
                summary.firstName(),
                summary.lastName(),
                summary.status());
    }

    public GroupUserPageResponse toUserPage(GroupUserPage page) {
        List<GroupUserResponse> content = page.content().stream()
                .map(this::toUserResponse)
                .toList();
        return new GroupUserPageResponse(
                content,
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages());
    }

    private GroupTreeNodeResponse toTreeNode(
            Group group, Map<Long, List<Group>> childrenByParent) {
        List<GroupTreeNodeResponse> children = childrenByParent
                .getOrDefault(group.id(), List.of())
                .stream()
                .map(child -> toTreeNode(child, childrenByParent))
                .toList();
        return new GroupTreeNodeResponse(
                group.id(),
                group.name(),
                group.description(),
                group.parentId(),
                group.createdAt(),
                group.version(),
                children);
    }
}
