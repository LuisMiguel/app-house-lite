package com.apphouse.groups.domain.port.in;

import com.apphouse.groups.domain.model.Group;
import java.util.List;

/**
 * Puerto de entrada para operaciones de jerarquía de grupos.
 */
public interface GroupHierarchyUseCase {

    Group moveGroup(Long groupId, Long newParentId);

    List<Group> findSubtree(Long groupId);
}
