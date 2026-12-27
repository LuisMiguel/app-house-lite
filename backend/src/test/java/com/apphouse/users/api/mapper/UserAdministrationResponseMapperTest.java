package com.apphouse.users.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.users.api.dto.PendingCountResponse;
import com.apphouse.users.api.dto.UserDetailResponse;
import com.apphouse.users.api.dto.UserPageResponse;
import com.apphouse.users.api.dto.UserResponse;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserDetail;
import com.apphouse.users.domain.model.UserModuleEntry;
import com.apphouse.users.domain.model.UserPage;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class UserAdministrationResponseMapperTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final Instant LAST_ACCESS = Instant.parse("2026-12-23T08:30:00Z");
    private static final User USER = new User(
            1L, "user@example.com", "Ada", "Lovelace", UserStatus.APPROVED, 7L,
            NOW, NOW, null, 3);
    private static final User USER_WITH_LAST_ACCESS = new User(
            2L, "accessed@example.com", "Grace", "Hopper", UserStatus.APPROVED, 7L,
            NOW, NOW, LAST_ACCESS, 4);
    private final UserAdministrationResponseMapper mapper =
            new UserAdministrationResponseMapper();

    @Test
    void mapsUserResponse() {
        UserResponse response = mapper.toUserResponse(USER);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo("user@example.com");
        assertThat(response.firstName()).isEqualTo("Ada");
        assertThat(response.lastName()).isEqualTo("Lovelace");
        assertThat(response.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(response.groupId()).isEqualTo(7L);
        assertThat(response.createdAt()).isEqualTo(NOW);
        assertThat(response.approvedAt()).isEqualTo(NOW);
        assertThat(response.lastAccessAt()).isNull();
        assertThat(response.version()).isEqualTo(3);
    }

    @Test
    void mapsLastAccessAtWhenPresent() {
        UserResponse listResponse = mapper.toUserResponse(USER_WITH_LAST_ACCESS);
        UserDetailResponse detailResponse = mapper.toDetailResponse(
                new UserDetail(USER_WITH_LAST_ACCESS, List.of()));

        assertThat(listResponse.id()).isEqualTo(2L);
        assertThat(listResponse.lastAccessAt()).isEqualTo(LAST_ACCESS);
        assertThat(detailResponse.id()).isEqualTo(2L);
        assertThat(detailResponse.lastAccessAt()).isEqualTo(LAST_ACCESS);
        assertThat(mapper.toDetailResponse(new UserDetail(USER, List.of())).lastAccessAt())
                .isNull();
    }

    @Test
    void mapsDetailWithModules() {
        UserDetail detail = new UserDetail(USER, List.of(
                new UserModuleEntry("groups", "Groups", ModuleRole.READER),
                new UserModuleEntry("users", "Users", ModuleRole.ADMIN)));

        UserDetailResponse response = mapper.toDetailResponse(detail);

        assertThat(response.id()).isEqualTo(USER.id());
        assertThat(response.email()).isEqualTo(USER.email());
        assertThat(response.lastAccessAt()).isNull();
        assertThat(response.version()).isEqualTo(USER.version());
        assertThat(response.modules()).extracting("code", "name", "role")
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(
                                "groups", "Groups", ModuleRole.READER),
                        org.assertj.core.groups.Tuple.tuple(
                                "users", "Users", ModuleRole.ADMIN));
    }

    @Test
    void mapsPageAndPendingCount() {
        UserPage page = new UserPage(List.of(USER), 1, 2, 5, 3);

        UserPageResponse response = mapper.toPageResponse(page);
        PendingCountResponse count = mapper.toPendingCountResponse(4L);

        assertThat(response.content()).hasSize(1);
        assertThat(response.content().get(0).email()).isEqualTo("user@example.com");
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(5);
        assertThat(response.totalPages()).isEqualTo(3);
        assertThat(count.count()).isEqualTo(4L);
    }
}
