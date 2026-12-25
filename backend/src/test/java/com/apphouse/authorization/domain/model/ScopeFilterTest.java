package com.apphouse.authorization.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ScopeFilterTest {

    private final ScopeFilter filter = new ScopeFilter();

    @Test
    void byGroupKeepsVisibleGroupsAndHidesOutsideGroups() {
        AccessScope scope = new AccessScope(Set.of(2L, 3L, 4L), false);
        List<Element> elements = List.of(
                new Element("root", 1L),
                new Element("team", 2L),
                new Element("child", 3L),
                new Element("grandchild", 4L),
                new Element("sibling", 5L),
                new Element("ungrouped", null));

        List<String> visible = elements.stream()
                .filter(filter.byGroup(Element::groupId, scope))
                .map(Element::name)
                .toList();

        assertThat(visible).containsExactly("team", "child", "grandchild");
    }

    @Test
    void ungroupedElementsAreVisibleOnlyWhenScopeIncludesRoot() {
        AccessScope rootScope = new AccessScope(Set.of(1L, 2L, 3L), true);
        AccessScope nonRootScope = new AccessScope(Set.of(2L, 3L), false);

        assertThat(filter.isVisible(null, rootScope)).isTrue();
        assertThat(filter.isVisible(null, nonRootScope)).isFalse();
        assertThat(Set.of(new Element("ungrouped", null), new Element("team", 2L)).stream()
                .filter(filter.byGroup(Element::groupId, rootScope)))
                .extracting(Element::name)
                .containsExactlyInAnyOrder("ungrouped", "team");
    }

    @Test
    void emptyScopeHidesEverythingUnlessRootIsIncluded() {
        AccessScope empty = AccessScope.empty();
        AccessScope emptyWithRoot = new AccessScope(Set.of(), true);

        assertThat(filter.isVisible(1L, empty)).isFalse();
        assertThat(filter.isVisible(null, empty)).isFalse();
        assertThat(filter.isVisible(null, emptyWithRoot)).isTrue();
        assertThat(filter.isVisible(1L, emptyWithRoot)).isFalse();
    }

    @Test
    void accessScopeIsImmutableAndHandlesNullInputsAndMissingRoot() {
        Set<Long> source = new java.util.HashSet<>(Set.of(2L, 3L));
        AccessScope scope = new AccessScope(source, false);
        source.add(99L);

        assertThat(scope.visibleGroupIds()).containsExactlyInAnyOrder(2L, 3L);
        assertThat(scope.containsGroup(2L)).isTrue();
        assertThat(scope.containsGroup(null)).isFalse();
        assertThat(scope.containsGroup(99L)).isFalse();
        assertThat(new AccessScope(null, false).visibleGroupIds()).isEmpty();
        assertThat(AccessScope.empty().includesRoot()).isFalse();
        assertThatThrownBy(() -> scope.visibleGroupIds().add(7L))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void filterValidatesRequiredArguments() {
        AccessScope scope = AccessScope.empty();

        assertThatThrownBy(() -> filter.byGroup(null, scope))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> filter.byGroup(Element::groupId, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> filter.isVisible(1L, null))
                .isInstanceOf(NullPointerException.class);
    }

    private record Element(String name, Long groupId) {
    }
}
