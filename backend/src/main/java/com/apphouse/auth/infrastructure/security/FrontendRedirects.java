package com.apphouse.auth.infrastructure.security;

import com.apphouse.auth.domain.model.AccessDenialReason;
import java.util.Objects;

/**
 * Construye las redirecciones fijas del flujo de login a partir de la URL base validada del
 * frontend. Solo concatena la base configurada y códigos de error de una enumeración cerrada;
 * nunca usa parámetros de la petición.
 */
public class FrontendRedirects {

    private static final String LOGIN_ERROR_PATH = "/login?error=";

    private final String frontendUrl;

    public FrontendRedirects(String frontendUrl) {
        if (frontendUrl == null || frontendUrl.isBlank()) {
            throw new IllegalArgumentException("frontendUrl must not be blank");
        }
        this.frontendUrl = Objects.requireNonNull(frontendUrl.trim(), "frontendUrl must not be null");
    }

    public String successUrl() {
        return frontendUrl;
    }

    public String deniedUrl(AccessDenialReason reason) {
        return frontendUrl + LOGIN_ERROR_PATH + errorCode(reason);
    }

    public String errorUrl() {
        return frontendUrl + LOGIN_ERROR_PATH + "ERROR";
    }

    private static String errorCode(AccessDenialReason reason) {
        if (reason == null) {
            return "ERROR";
        }
        return switch (reason) {
            case USER_PENDING -> "PENDING";
            case USER_REJECTED -> "REJECTED";
            case USER_DISABLED -> "DISABLED";
            case DOMAIN_NOT_ALLOWED -> "DOMAIN_NOT_ALLOWED";
            case EMAIL_NOT_VERIFIED -> "EMAIL_NOT_VERIFIED";
            case PROFILE_INCOMPLETE -> "ERROR";
        };
    }
}
