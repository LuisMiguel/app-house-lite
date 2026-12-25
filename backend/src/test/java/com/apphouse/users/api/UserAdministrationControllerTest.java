package com.apphouse.users.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import com.apphouse.users.api.dto.ApproveUserRequest;
import com.apphouse.users.api.dto.PendingCountResponse;
import com.apphouse.users.api.dto.UpdateUserGroupRequest;
import com.apphouse.users.api.dto.UpdateUserModuleRoleRequest;
import com.apphouse.users.api.dto.UpdateUserRequest;
import com.apphouse.users.api.dto.UserDetailResponse;
import com.apphouse.users.api.dto.UserPageResponse;
import com.apphouse.users.api.mapper.UserAdministrationResponseMapper;
import com.apphouse.users.domain.model.InvalidStateTransitionException;
import com.apphouse.users.domain.model.LastAdminProtectedException;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.RoleExceedsOwnException;
import com.apphouse.users.domain.model.SelfDisableForbiddenException;
import com.apphouse.users.domain.model.SelfRoleReductionForbiddenException;
import com.apphouse.users.domain.model.UpdateUserCommand;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserDetail;
import com.apphouse.users.domain.model.UserModuleEntry;
import com.apphouse.users.domain.model.UserNotFoundException;
import com.apphouse.users.domain.model.UserPage;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.in.UserAdministrationUseCase;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;

class UserAdministrationControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final User USER = new User(
            1L, "target@example.com", "Ada", "Lovelace", UserStatus.APPROVED, 2L,
            NOW, NOW, null, 3);
    private static final UserDetail DETAIL = new UserDetail(USER, List.of(
            new UserModuleEntry("users", "Users", ModuleRole.ADMIN)));
    private static final UserPage PAGE = new UserPage(List.of(USER), 0, 20, 1, 1);

    private final UserAdministrationUseCase useCase = mock(UserAdministrationUseCase.class);
    private final UserAdministrationResponseMapper mapper =
            new UserAdministrationResponseMapper();
    private final UserAdministrationController controller =
            new UserAdministrationController(useCase, mapper);
    private final Authentication authentication = mock(Authentication.class);

    @BeforeEach
    void setUp() {
        given(authentication.getName()).willReturn("actor@example.com");
    }

    @Test
    void translatesDomainExceptionsToHttpSemantics() {
        given(useCase.getUser(eq("actor@example.com"), eq(1L)))
                .willThrow(new AuthenticationRequiredException("unauthenticated"));
        assertThatThrownBy(() -> controller.get(1L, authentication))
                .isInstanceOf(InsufficientAuthenticationException.class);

        given(useCase.getUser(eq("actor@example.com"), eq(1L)))
                .willThrow(new ModuleInaccessibleException("module"));
        assertApiCode(() -> controller.get(1L, authentication), ErrorCode.RESOURCE_NOT_FOUND);

        given(useCase.getUser(eq("actor@example.com"), eq(1L)))
                .willThrow(new ScopeViolationException("scope"));
        assertApiCode(() -> controller.get(1L, authentication), ErrorCode.RESOURCE_NOT_FOUND);

        given(useCase.getUser(eq("actor@example.com"), eq(1L)))
                .willThrow(new WriteOperationForbiddenException("forbidden"));
        assertThatThrownBy(() -> controller.get(1L, authentication))
                .isInstanceOf(AccessDeniedException.class);

        given(useCase.getUser(eq("actor@example.com"), eq(1L)))
                .willThrow(new UserNotFoundException("missing"));
        assertApiCode(() -> controller.get(1L, authentication), ErrorCode.RESOURCE_NOT_FOUND);

        given(useCase.getUser(eq("actor@example.com"), eq(1L)))
                .willThrow(new InvalidStateTransitionException("state"));
        assertApiCode(() -> controller.get(1L, authentication), ErrorCode.INVALID_STATE_TRANSITION);

        given(useCase.getUser(eq("actor@example.com"), eq(1L)))
                .willThrow(new RoleExceedsOwnException("role"));
        assertApiCode(() -> controller.get(1L, authentication), ErrorCode.ROLE_EXCEEDS_OWN);

        given(useCase.getUser(eq("actor@example.com"), eq(1L)))
                .willThrow(new SelfDisableForbiddenException("self-disable"));
        assertApiCode(() -> controller.get(1L, authentication), ErrorCode.SELF_DISABLE_FORBIDDEN);

        given(useCase.getUser(eq("actor@example.com"), eq(1L)))
                .willThrow(new SelfRoleReductionForbiddenException("self-role"));
        assertApiCode(() -> controller.get(1L, authentication),
                ErrorCode.SELF_ROLE_REDUCTION_FORBIDDEN);

        given(useCase.getUser(eq("actor@example.com"), eq(1L)))
                .willThrow(new LastAdminProtectedException("last-admin"));
        assertApiCode(() -> controller.get(1L, authentication), ErrorCode.LAST_ADMIN_PROTECTED);

        IllegalArgumentException unexpected = new IllegalArgumentException("unexpected");
        given(useCase.getUser(eq("actor@example.com"), eq(1L))).willThrow(unexpected);
        assertThatThrownBy(() -> controller.get(1L, authentication)).isSameAs(unexpected);
    }

    @Test
    void mapsSuccessfulOperations() {
        given(useCase.getUser("actor@example.com", 1L)).willReturn(DETAIL);
        given(useCase.listUsers("actor@example.com", UserStatus.PENDING, 2L, 0, 20))
                .willReturn(PAGE);
        given(useCase.listUsers("actor@example.com", null, null, 1, 5)).willReturn(PAGE);
        given(useCase.pendingCount("actor@example.com")).willReturn(4L);
        given(useCase.updateUser(eq("actor@example.com"), eq(1L), any(UpdateUserCommand.class)))
                .willReturn(DETAIL);
        given(useCase.changeGroup("actor@example.com", 1L, 2L, 0)).willReturn(DETAIL);
        given(useCase.changeModuleRole(
                        "actor@example.com", 1L, "users", ModuleRole.ADMIN))
                .willReturn(DETAIL);
        given(useCase.approveUser("actor@example.com", 1L, 2L, Map.of("users", ModuleRole.ADMIN)))
                .willReturn(DETAIL);
        given(useCase.rejectUser("actor@example.com", 1L)).willReturn(DETAIL);
        given(useCase.reopenUser("actor@example.com", 1L)).willReturn(DETAIL);
        given(useCase.disableUser("actor@example.com", 1L)).willReturn(DETAIL);
        given(useCase.enableUser("actor@example.com", 1L)).willReturn(DETAIL);

        UserDetailResponse detail = controller.get(1L, authentication);
        UserPageResponse filtered = controller.list("PENDING", 2L, 0, 20, authentication);
        UserPageResponse unfiltered = controller.list(null, null, 1, 5, authentication);
        PendingCountResponse count = controller.pendingCount(authentication);
        UserDetailResponse patched = controller.update(
                1L, new UpdateUserRequest("Janet", null, 0), authentication);
        UserDetailResponse groupChanged = controller.changeGroup(
                1L, new UpdateUserGroupRequest(2L, 0), authentication);
        UserDetailResponse roleChanged = controller.changeModuleRole(
                1L, "users", new UpdateUserModuleRoleRequest(ModuleRole.ADMIN), authentication);
        UserDetailResponse approved = controller.approve(
                1L,
                new ApproveUserRequest(2L, Map.of("users", ModuleRole.ADMIN)),
                authentication);
        UserDetailResponse rejected = controller.reject(1L, authentication);
        UserDetailResponse reopened = controller.reopen(1L, authentication);
        UserDetailResponse disabled = controller.disable(1L, authentication);
        UserDetailResponse enabled = controller.enable(1L, authentication);

        assertThat(detail.id()).isEqualTo(1L);
        assertThat(detail.modules()).hasSize(1);
        assertThat(filtered.content()).hasSize(1);
        assertThat(unfiltered.page()).isZero();
        assertThat(count.count()).isEqualTo(4L);
        assertThat(patched.id()).isEqualTo(1L);
        assertThat(groupChanged.id()).isEqualTo(1L);
        assertThat(roleChanged.id()).isEqualTo(1L);
        assertThat(approved.id()).isEqualTo(1L);
        assertThat(rejected.id()).isEqualTo(1L);
        assertThat(reopened.id()).isEqualTo(1L);
        assertThat(disabled.id()).isEqualTo(1L);
        assertThat(enabled.id()).isEqualTo(1L);
    }

    private static void assertApiCode(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(expected);
    }
}
