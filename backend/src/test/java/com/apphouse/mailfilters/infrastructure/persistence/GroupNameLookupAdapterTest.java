package com.apphouse.mailfilters.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GroupNameLookupAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");

    private final GroupRepository groupRepository = mock(GroupRepository.class);
    private final GroupNameLookupAdapter adapter = new GroupNameLookupAdapter(groupRepository);

    @Test
    void resolvesNamesOncePerDistinctGroupAndOmitsMissingOrNullGroups() {
        given(groupRepository.findById(2L))
                .willReturn(Optional.of(new Group(2L, "team", "desc", 1L, NOW)));
        given(groupRepository.findById(3L)).willReturn(Optional.empty());

        Map<Long, String> names =
                adapter.findNamesByIds(new LinkedHashSet<>(Arrays.asList(null, 2L, 3L)));

        assertThat(names).containsExactly(Map.entry(2L, "team"));
        verify(groupRepository).findById(2L);
        verify(groupRepository).findById(3L);
        verify(groupRepository, never()).findById(null);
    }

    @Test
    void returnsEmptyMapForNullOrEmptyGroupsWithoutQuerying() {
        assertThat(adapter.findNamesByIds(null)).isEmpty();
        assertThat(adapter.findNamesByIds(Set.of())).isEmpty();
        verifyNoInteractions(groupRepository);
    }
}
