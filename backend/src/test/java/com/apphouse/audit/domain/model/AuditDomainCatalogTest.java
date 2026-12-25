package com.apphouse.audit.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AuditDomainCatalogTest {

    @Test
    void actionPatternAcceptsStableCodesAndCatalogConstantsMatch() {
        assertThat(AuditActions.ACTION_PATTERN).isEqualTo("^[A-Z][A-Z0-9_]{0,63}$");
        for (String action : new String[] {
                AuditActions.USER_APPROVED,
                AuditActions.USER_REJECTED,
                AuditActions.USER_REOPENED,
                AuditActions.USER_DISABLED,
                AuditActions.USER_ENABLED,
                AuditActions.USER_UPDATED,
                AuditActions.USER_GROUP_CHANGED,
                AuditActions.USER_ROLE_CHANGED,
                AuditActions.GROUP_CREATED,
                AuditActions.GROUP_UPDATED,
                AuditActions.GROUP_MOVED,
                AuditActions.GROUP_DELETED,
                AuditActions.MODULE_UPDATED}) {
            assertThat(action).matches(AuditActions.ACTION_PATTERN);
        }
        assertThat(AuditEntityTypes.USER).isEqualTo("USER");
        assertThat(AuditEntityTypes.GROUP).isEqualTo("GROUP");
        assertThat(AuditEntityTypes.MODULE).isEqualTo("MODULE");
        assertThat(AccessLogType.values()).hasSize(8);
    }
}
