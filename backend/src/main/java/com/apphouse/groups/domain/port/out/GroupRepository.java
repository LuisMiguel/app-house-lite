package com.apphouse.groups.domain.port.out;

import com.apphouse.groups.domain.model.Group;
import java.util.List;
import java.util.Optional;

/**
 * Puerto de persistencia de grupos. Expone modelos de dominio, nunca entidades JPA.
 */
public interface GroupRepository {

    Optional<Group> findById(Long id);

    Optional<Group> findRoot();

    List<Group> findSubtreeIncludingSelf(Long groupId);

    boolean existsByParentIdAndName(Long parentId, String name);

    Group save(Group group);
}
