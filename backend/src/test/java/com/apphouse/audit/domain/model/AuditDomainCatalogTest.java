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
                AuditActions.MODULE_UPDATED,
                AuditActions.MAIL_ACCOUNT_CREATED,
                AuditActions.MAIL_ACCOUNT_UPDATED,
                AuditActions.MAIL_ACCOUNT_CONNECTED,
                AuditActions.MAIL_ACCOUNT_ERROR,
                AuditActions.MAIL_ACCOUNT_DELETED,
                AuditActions.MAIL_FILTER_CREATED,
                AuditActions.MAIL_FILTER_UPDATED,
                AuditActions.MAIL_FILTER_ACTIVATED,
                AuditActions.MAIL_FILTER_DEACTIVATED,
                AuditActions.MAIL_FILTER_DELETED,
                AuditActions.MAIL_FILTER_RUN_MANUAL,
                AuditActions.MAIL_FILTER_REPROCESSED,
                AuditActions.MAIL_ATTACHMENT_DOWNLOADED}) {
            assertThat(action).matches(AuditActions.ACTION_PATTERN);
        }
        assertThat(AuditEntityTypes.USER).isEqualTo("USER");
        assertThat(AuditEntityTypes.GROUP).isEqualTo("GROUP");
        assertThat(AuditEntityTypes.MODULE).isEqualTo("MODULE");
        assertThat(AuditEntityTypes.MAIL_ACCOUNT).isEqualTo("MAIL_ACCOUNT");
        assertThat(AuditEntityTypes.MAIL_FILTER).isEqualTo("MAIL_FILTER");
        assertThat(AuditEntityTypes.MAIL_ATTACHMENT).isEqualTo("MAIL_ATTACHMENT");
        assertThat(AccessLogType.values()).hasSize(8);
    }
}
