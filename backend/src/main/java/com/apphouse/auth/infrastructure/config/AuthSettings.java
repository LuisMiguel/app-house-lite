package com.apphouse.auth.infrastructure.config;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Propiedades de configuración del dominio auth ya normalizadas y validadas.
 */
public record AuthSettings(List<String> allowedEmailDomains, String successRedirectUri) {

    public static final String DEFAULT_SUCCESS_REDIRECT_URI = "/";

    public AuthSettings {
        allowedEmailDomains = List.copyOf(allowedEmailDomains);
    }

    /**
     * Normaliza la lista de dominios (minúsculas, sin vacíos ni duplicados) y falla si queda vacía.
     */
    public static AuthSettings from(String rawAllowedEmailDomains, String rawSuccessRedirectUri) {
        List<String> domains = rawAllowedEmailDomains == null
                ? List.of()
                : Arrays.stream(rawAllowedEmailDomains.split(","))
                        .map(String::trim)
                        .filter(domain -> !domain.isEmpty())
                        .map(domain -> domain.toLowerCase(Locale.ROOT))
                        .distinct()
                        .toList();
        if (domains.isEmpty()) {
            throw new IllegalStateException(
                    "app.auth.allowed-email-domains must contain at least one domain");
        }
        String redirectUri = rawSuccessRedirectUri == null || rawSuccessRedirectUri.isBlank()
                ? DEFAULT_SUCCESS_REDIRECT_URI
                : rawSuccessRedirectUri.trim();
        return new AuthSettings(domains, redirectUri);
    }
}
