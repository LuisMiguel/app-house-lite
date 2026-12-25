package com.apphouse.audit.infrastructure.events;

import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.auth.domain.model.AccessDenialReason;
import com.apphouse.auth.domain.model.AccessEvent;

/**
 * Traducción de los eventos de dominio de {@code auth} a los tipos estables de {@code access_log}.
 * {@code PROFILE_INCOMPLETE} se registra como {@code LOGIN_FAILED} (RSK-117).
 */
public final class AccessLogTypeMapper {

    private AccessLogTypeMapper() {
    }

    public static AccessLogType toType(AccessEvent event) {
        if (event == null || event.outcome() == null) {
            return AccessLogType.LOGIN_FAILED;
        }
        return switch (event.outcome()) {
            case SUCCESS -> AccessLogType.LOGIN_OK;
            case FAILED -> AccessLogType.LOGIN_FAILED;
            case LOGOUT -> AccessLogType.LOGOUT;
            case DENIED -> fromDenialReason(event.reason());
        };
    }

    private static AccessLogType fromDenialReason(AccessDenialReason reason) {
        if (reason == null) {
            return AccessLogType.LOGIN_FAILED;
        }
        return switch (reason) {
            case EMAIL_NOT_VERIFIED -> AccessLogType.LOGIN_DENIED_EMAIL_NOT_VERIFIED;
            case DOMAIN_NOT_ALLOWED -> AccessLogType.LOGIN_DENIED_DOMAIN;
            case PROFILE_INCOMPLETE -> AccessLogType.LOGIN_FAILED;
            case USER_PENDING -> AccessLogType.LOGIN_DENIED_PENDING;
            case USER_REJECTED -> AccessLogType.LOGIN_DENIED_REJECTED;
            case USER_DISABLED -> AccessLogType.LOGIN_DENIED_DISABLED;
        };
    }
}
