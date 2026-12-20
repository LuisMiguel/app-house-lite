package com.apphouse.groups.application.service;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupNotFoundException;
import com.apphouse.groups.domain.model.InvalidGroupHierarchyException;
import com.apphouse.groups.domain.port.in.GroupHierarchyUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Caso de uso de jerarquía de grupos. Java puro: el bean se registra en una configuración de
 * infraestructura.
 */
public class GroupHierarchyService implements GroupHierarchyUseCase {

    private final GroupRepository groupRepository;

    public GroupHierarchyService(GroupRepository groupRepository) {
        this.groupRepository = groupRepository;
    }

    @Override
    public Group moveGroup(Long groupId, Long newParentId) {
        if (newParentId == null) {
            throw new InvalidGroupHierarchyException("The new parent is required");
        }
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new GroupNotFoundException("Group not found: " + groupId));
        groupRepository.findById(newParentId)
                .orElseThrow(() -> new GroupNotFoundException("Parent group not found: " + newParentId));

        List<Group> subtree = groupRepository.findSubtreeIncludingSelf(groupId);
        Set<Long> subtreeIds = subtree.stream()
                .map(Group::id)
                .collect(Collectors.toSet());
        Group moved = group.changeParent(newParentId, subtreeIds);
        return groupRepository.save(moved);
    }

    @Override
    public List<Group> findSubtree(Long groupId) {
        groupRepository.findById(groupId)
                .orElseThrow(() -> new GroupNotFoundException("Group not found: " + groupId));
        return groupRepository.findSubtreeIncludingSelf(groupId);
    }
}
