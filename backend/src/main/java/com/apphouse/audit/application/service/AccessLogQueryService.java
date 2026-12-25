package com.apphouse.audit.application.service;

import com.apphouse.audit.domain.model.AccessLogPage;
import com.apphouse.audit.domain.model.AccessLogQuery;
import com.apphouse.audit.domain.port.in.AccessLogQueryUseCase;
import com.apphouse.audit.domain.port.out.AccessLogRepository;
import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.modules.domain.model.DeclaredModule;
import java.time.Instant;
import java.util.Objects;

/**
 * Consulta paginada de {@code access_log} restringida al módulo {@code access-logs} y al alcance
 * por subárbol del actor. Java puro: sin transacciones ni framework.
 */
public class AccessLogQueryService implements AccessLogQueryUseCase {

    private static final int MAX_PAGE_SIZE = 100;

    private final AuthorizationUseCase authorization;
    private final AccessLogRepository accessLogRepository;

    public AccessLogQueryService(
            AuthorizationUseCase authorization,
            AccessLogRepository accessLogRepository) {
        this.authorization = Objects.requireNonNull(authorization, "authorization must not be null");
        this.accessLogRepository = Objects.requireNonNull(
                accessLogRepository, "accessLogRepository must not be null");
    }

    @Override
    public AccessLogPage listAccessLogs(
            String actorEmail, AccessLogQuery query, int page, int size) {
        AuthorizationContext context = authorization.authorizeModule(
                actorEmail, DeclaredModule.ACCESS_LOGS.code());
        authorization.requireScopeAvailable(context);
        if (query == null) {
            throw new IllegalArgumentException("Query is required");
        }
        validateRange(query.from(), query.to());
        validatePage(page, size);
        AccessScope scope = context.scope();
        return accessLogRepository.findVisible(
                query,
                scope.visibleGroupIds(),
                scope.includesRoot(),
                page,
                size);
    }

    private static void validateRange(Instant from, Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must be before or equal to to");
        }
    }

    private static void validatePage(int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }
}
