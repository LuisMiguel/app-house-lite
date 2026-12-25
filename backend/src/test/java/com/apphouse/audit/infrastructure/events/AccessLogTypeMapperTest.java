package com.apphouse.audit.infrastructure.events;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.auth.domain.model.AccessDenialReason;
import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.model.AccessEventOutcome;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AccessLogTypeMapperTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    @Test
    void mapsSuccessfulFailedAndLogoutOutcomes() {
        assertThat(AccessLogTypeMapper.toType(event(AccessEventOutcome.SUCCESS, null)))
                .isEqualTo(AccessLogType.LOGIN_OK);
        assertThat(AccessLogTypeMapper.toType(event(AccessEventOutcome.FAILED, null)))
                .isEqualTo(AccessLogType.LOGIN_FAILED);
        assertThat(AccessLogTypeMapper.toType(event(AccessEventOutcome.LOGOUT, null)))
                .isEqualTo(AccessLogType.LOGOUT);
    }

    @Test
    void mapsEveryDenialReasonAndProfileIncompleteAsLoginFailed() {
        assertThat(AccessLogTypeMapper.toType(
                event(AccessEventOutcome.DENIED, AccessDenialReason.EMAIL_NOT_VERIFIED)))
                .isEqualTo(AccessLogType.LOGIN_DENIED_EMAIL_NOT_VERIFIED);
        assertThat(AccessLogTypeMapper.toType(
                event(AccessEventOutcome.DENIED, AccessDenialReason.DOMAIN_NOT_ALLOWED)))
                .isEqualTo(AccessLogType.LOGIN_DENIED_DOMAIN);
        assertThat(AccessLogTypeMapper.toType(
                event(AccessEventOutcome.DENIED, AccessDenialReason.PROFILE_INCOMPLETE)))
                .isEqualTo(AccessLogType.LOGIN_FAILED);
        assertThat(AccessLogTypeMapper.toType(
                event(AccessEventOutcome.DENIED, AccessDenialReason.USER_PENDING)))
                .isEqualTo(AccessLogType.LOGIN_DENIED_PENDING);
        assertThat(AccessLogTypeMapper.toType(
                event(AccessEventOutcome.DENIED, AccessDenialReason.USER_REJECTED)))
                .isEqualTo(AccessLogType.LOGIN_DENIED_REJECTED);
        assertThat(AccessLogTypeMapper.toType(
                event(AccessEventOutcome.DENIED, AccessDenialReason.USER_DISABLED)))
                .isEqualTo(AccessLogType.LOGIN_DENIED_DISABLED);
    }

    @Test
    void missingEventOutcomeOrReasonFallbackToLoginFailed() {
        assertThat(AccessLogTypeMapper.toType(null)).isEqualTo(AccessLogType.LOGIN_FAILED);
        assertThat(AccessLogTypeMapper.toType(new AccessEvent(
                "ada@gmail.com", null, null, NOW, null, null)))
                .isEqualTo(AccessLogType.LOGIN_FAILED);
        assertThat(AccessLogTypeMapper.toType(event(AccessEventOutcome.DENIED, null)))
                .isEqualTo(AccessLogType.LOGIN_FAILED);
    }

    private static AccessEvent event(AccessEventOutcome outcome, AccessDenialReason reason) {
        return new AccessEvent("ada@gmail.com", outcome, reason, NOW, "203.0.113.1", "UA");
    }
}
