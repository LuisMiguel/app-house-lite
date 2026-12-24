package com.apphouse.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UserAdministrationDomainModelsTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final User USER = new User(
            1L, "a@b.co", "Ada", "Lovelace", UserStatus.PENDING, null, NOW, null, null);

    @Test
    void moduleEntryValidatesFields() {
        UserModuleEntry entry = new UserModuleEntry("users", "Users", ModuleRole.READER);

        assertThat(entry.code()).isEqualTo("users");
        assertThat(entry.name()).isEqualTo("Users");
        assertThat(entry.role()).isEqualTo(ModuleRole.READER);
        assertThatThrownBy(() -> new UserModuleEntry(" ", "Users", ModuleRole.READER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UserModuleEntry(null, "Users", ModuleRole.READER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UserModuleEntry("users", " ", ModuleRole.READER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UserModuleEntry("users", null, ModuleRole.READER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UserModuleEntry("users", "Users", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void detailRequiresUserAndCopiesModules() {
        List<UserModuleEntry> modules = new ArrayList<>();
        modules.add(new UserModuleEntry("users", "Users", ModuleRole.ADMIN));

        UserDetail detail = new UserDetail(USER, modules);
        UserDetail empty = new UserDetail(USER, null);

        assertThat(detail.user()).isSameAs(USER);
        assertThat(detail.modules()).containsExactly(
                new UserModuleEntry("users", "Users", ModuleRole.ADMIN));
        assertThat(empty.modules()).isEmpty();
        assertThatThrownBy(() -> new UserDetail(null, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User");
    }

    @Test
    void pageCopiesContentAndNormalizesNull() {
        UserPage page = new UserPage(List.of(USER), 0, 20, 1, 1);
        UserPage empty = new UserPage(null, 0, 20, 0, 0);

        assertThat(page.content()).containsExactly(USER);
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.totalPages()).isEqualTo(1);
        assertThat(empty.content()).isEmpty();
    }

    @Test
    void queryCopiesVisibleGroupsAndNormalizesNull() {
        Set<Long> groups = new HashSet<>();
        groups.add(1L);
        groups.add(2L);

        UserQuery query = new UserQuery(UserStatus.APPROVED, groups, true, 2L);
        UserQuery empty = new UserQuery(null, null, false, null);

        assertThat(query.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(query.visibleGroupIds()).containsExactlyInAnyOrder(1L, 2L);
        assertThat(query.includeWithoutGroup()).isTrue();
        assertThat(query.groupId()).isEqualTo(2L);
        assertThat(empty.visibleGroupIds()).isEmpty();
        assertThat(empty.status()).isNull();
        assertThat(empty.includeWithoutGroup()).isFalse();
    }

    @Test
    void updateCommandKeepsValues() {
        UpdateUserCommand command = new UpdateUserCommand("Ada", null, 3);

        assertThat(command.firstName()).isEqualTo("Ada");
        assertThat(command.lastName()).isNull();
        assertThat(command.version()).isEqualTo(3);
    }

    @Test
    void domainExceptionsExposeMessage() {
        assertThat(new InvalidStateTransitionException("state")).hasMessage("state");
        assertThat(new UserAccessDeniedException("denied")).hasMessage("denied");
        assertThat(new UserAccessUnavailableException("unavailable")).hasMessage("unavailable");
        assertThat(new UserNotFoundException("missing")).hasMessage("missing");
        assertThat(new RoleExceedsOwnException("role")).hasMessage("role");
        assertThat(new SelfDisableForbiddenException("self-disable")).hasMessage("self-disable");
        assertThat(new SelfRoleReductionForbiddenException("self-role")).hasMessage("self-role");
        assertThat(new LastAdminProtectedException("last-admin")).hasMessage("last-admin");
    }
}
