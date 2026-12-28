package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailfilters.domain.port.out.GroupNameLookup;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Adaptador de {@link GroupNameLookup} que resuelve los nombres con el repositorio de grupos de
 * {@code groups}. Consulta como máximo una vez por grupo distinto.
 */
public class GroupNameLookupAdapter implements GroupNameLookup {

    private final GroupRepository groupRepository;

    public GroupNameLookupAdapter(GroupRepository groupRepository) {
        this.groupRepository = groupRepository;
    }

    @Override
    public Map<Long, String> findNamesByIds(Set<Long> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> names = new LinkedHashMap<>();
        for (Long groupId : groupIds) {
            if (groupId == null) {
                continue;
            }
            groupRepository.findById(groupId)
                    .map(Group::name)
                    .ifPresent(name -> names.put(groupId, name));
        }
        return Collections.unmodifiableMap(names);
    }
}
