package com.apphouse.audit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditLogPage;
import com.apphouse.audit.domain.model.AuditLogQuery;
import com.apphouse.audit.domain.port.out.AuditLogRepository;
import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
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

class AuditLogQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final User ACTOR = new User(
            1L, "admin@example.com", "Ada", "Lovelace", UserStatus.APPROVED, 2L,
            NOW, NOW, null, 0);
    private static final AuthorizationContext CONTEXT = new AuthorizationContext(
            ACTOR, ModuleRole.ADMIN, ScopeType.GROUP_SUBTREE,
            new AccessScope(Set.of(2L, 4L), false));

    private final AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);
    private final AuditLogRepository repository = mock(AuditLogRepository.class);
    private final AuditLogQueryService service =
            new AuditLogQueryService(authorization, repository);

    @BeforeEach
    void setUp() {
        given(authorization.authorizeModule("admin@example.com", DeclaredModule.ACCESS_LOGS.code()))
                .willReturn(CONTEXT);
        given(repository.findVisible(any(), any(), anyBoolean(), anyInt(), anyInt()))
                .willReturn(new AuditLogPage(List.of(), 0, 20, 0, 0));
    }

    @Test
    void delegatesVisibleQueryWithResolvedScope() {
        AuditLogQuery query = new AuditLogQuery(
                9L, AuditActions.USER_UPDATED, NOW.minusSeconds(10), NOW);

        AuditLogPage page = service.listAuditLogs("admin@example.com", query, 2, 50);

        assertThat(page.page()).isZero();
        verify(authorization).requireScopeAvailable(CONTEXT);
        verify(repository).findVisible(query, Set.of(2L, 4L), false, 2, 50);
    }

    @Test
    void acceptsBoundaryPaginationAndEqualRange() {
        AuditLogQuery query = new AuditLogQuery(null, null, NOW, NOW);

        service.listAuditLogs("admin@example.com", query, 0, 1);
        service.listAuditLogs("admin@example.com", query, 0, 100);

        verify(repository).findVisible(query, Set.of(2L, 4L), false, 0, 1);
        verify(repository).findVisible(query, Set.of(2L, 4L), false, 0, 100);
    }

    @Test
    void rejectsInvalidQueryActionAndPagination() {
        assertThatThrownBy(() -> service.listAuditLogs("admin@example.com", null, 0, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAuditLogs(
                        "admin@example.com",
                        new AuditLogQuery(null, "lowercase", null, null), 0, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAuditLogs(
                        "admin@example.com",
                        new AuditLogQuery(null, "A".repeat(65), null, null), 0, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAuditLogs(
                        "admin@example.com",
                        new AuditLogQuery(null, null, NOW, NOW.minusSeconds(1)), 0, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAuditLogs(
                        "admin@example.com", new AuditLogQuery(null, null, null, null), -1, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAuditLogs(
                        "admin@example.com", new AuditLogQuery(null, null, null, null), 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listAuditLogs(
                        "admin@example.com", new AuditLogQuery(null, null, null, null), 0, 101))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).findVisible(any(), any(), anyBoolean(), anyInt(), anyInt());
    }

    @Test
    void propagatesModuleInaccessible() {
        given(authorization.authorizeModule("nobody@example.com", DeclaredModule.ACCESS_LOGS.code()))
                .willThrow(new ModuleInaccessibleException("no role"));

        assertThatThrownBy(() -> service.listAuditLogs(
                        "nobody@example.com", new AuditLogQuery(null, null, null, null), 0, 20))
                .isInstanceOf(ModuleInaccessibleException.class);
        verify(repository, never()).findVisible(any(), any(), anyBoolean(), anyInt(), anyInt());
    }
}
