package com.apphouse.audit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.apphouse.audit.domain.model.AccessLogPage;
import com.apphouse.audit.domain.model.AccessLogQuery;
import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.audit.domain.port.out.AccessLogRepository;
import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ScopeType;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AccessLogQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final User ACTOR = new User(
            1L, "admin@example.com", "Ada", "Lovelace", UserStatus.APPROVED, 2L,
            NOW, NOW, null, 0);
    private static final AuthorizationContext CONTEXT = new AuthorizationContext(
            ACTOR, ModuleRole.READER, ScopeType.GROUP_SUBTREE,
            new AccessScope(Set.of(2L, 3L), true));

    private final AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);
    private final AccessLogRepository repository = mock(AccessLogRepository.class);
    private final AccessLogQueryService service =
            new AccessLogQueryService(authorization, repository);

    @BeforeEach
    void setUp() {
        given(authorization.authorizeModule("admin@example.com", DeclaredModule.ACCESS_LOGS.code()))
                .willReturn(CONTEXT);
        given(repository.findVisible(any(), any(), anyBoolean(), anyInt(), anyInt()))
                .willReturn(new AccessLogPage(List.of(), 0, 20, 0, 0));
    }

    @Test
    void delegatesVisibleQueryWithResolvedScope() {
        AccessLogQuery query = new AccessLogQuery(
                5L, AccessLogType.LOGIN_OK, NOW.minusSeconds(60), NOW);

        AccessLogPage page = service.listAccessLogs("admin@example.com", query, 0, 20);

        assertThat(page.totalElements()).isZero();
        verify(authorization).requireScopeAvailable(CONTEXT);
        verify(repository).findVisible(
                query, Set.of(2L, 3L), true, 0, 20);
    }

    @Test
    void acceptsBoundaryPaginationAndEqualRange() {
        AccessLogQuery query = new AccessLogQuery(null, null, NOW, NOW);
        given(repository.findVisible(any(), any(), anyBoolean(), anyInt(), anyInt()))
                .willReturn(new AccessLogPage(List.of(), 0, 1, 0, 0));

        service.listAccessLogs("admin@example.com", query, 0, 1);
        service.listAccessLogs("admin@example.com", query, 0, 100);

        verify(repository).findVisible(query, Set.of(2L, 3L), true, 0, 1);
        verify(repository).findVisible(query, Set.of(2L, 3L), true, 0, 100);
    }

    @Test
    void rejectsInvalidQueryAndPagination() {
        assertThatThrownBy(() -> service.listAccessLogs("admin@example.com", null, 0, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAccessLogs(
                        "admin@example.com",
                        new AccessLogQuery(null, null, NOW, NOW.minusSeconds(1)), 0, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAccessLogs(
                        "admin@example.com", new AccessLogQuery(null, null, null, null), -1, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAccessLogs(
                        "admin@example.com", new AccessLogQuery(null, null, null, null), 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAccessLogs(
                        "admin@example.com", new AccessLogQuery(null, null, null, null), 0, 101))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).findVisible(any(), any(), anyBoolean(), anyInt(), anyInt());
    }

    @Test
    void propagatesAuthenticationRequiredBeforeRepositoryAccess() {
        given(authorization.authorizeModule("nobody@example.com", DeclaredModule.ACCESS_LOGS.code()))
                .willThrow(new AuthenticationRequiredException("not approved"));

        assertThatThrownBy(() -> service.listAccessLogs(
                        "nobody@example.com", new AccessLogQuery(null, null, null, null), 0, 20))
                .isInstanceOf(AuthenticationRequiredException.class);
        verify(repository, never()).findVisible(any(), any(), anyBoolean(), anyInt(), anyInt());
    }

    @Test
    void propagatesScopeRequirementFailure() {
        org.mockito.Mockito.doThrow(new com.apphouse.authorization.domain.model
                        .ScopeViolationException("no scope"))
                .when(authorization).requireScopeAvailable(CONTEXT);

        assertThatThrownBy(() -> service.listAccessLogs(
                        "admin@example.com", new AccessLogQuery(null, null, null, null), 0, 20))
                .isInstanceOf(com.apphouse.authorization.domain.model.ScopeViolationException.class);
        verify(repository, never()).findVisible(any(), any(), anyBoolean(), anyInt(), anyInt());
    }
}
