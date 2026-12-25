package com.apphouse.auth.infrastructure.config;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Propiedades de configuración del dominio auth ya normalizadas y validadas.
 */
public record AuthSettings(List<String> allowedEmailDomains, String frontendUrl) {

    public AuthSettings {
        allowedEmailDomains = List.copyOf(allowedEmailDomains);
    }

    /**
     * Normaliza la lista de dominios (minúsculas, sin vacíos ni duplicados) y valida la URL base
     * del frontend (obligatoria, http/https, con host, sin usuario/contraseña, query ni fragmento y
     * sin barras finales). Falla si la configuración no es válida.
     */
    public static AuthSettings from(String rawAllowedEmailDomains, String rawFrontendUrl) {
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
        return new AuthSettings(domains, normalizeFrontendUrl(rawFrontendUrl));
    }

    private static String normalizeFrontendUrl(String rawFrontendUrl) {
        if (rawFrontendUrl == null || rawFrontendUrl.isBlank()) {
            throw new IllegalStateException(
                    "app.auth.frontend-url (APP_FRONTEND_URL) is required");
        }
        String trimmed = rawFrontendUrl.trim();
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException ex) {
            throw invalidFrontendUrl();
        }
        String scheme = uri.getScheme();
        if (scheme == null
                || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                || uri.isOpaque()
                || uri.getHost() == null
                || uri.getHost().isBlank()
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw invalidFrontendUrl();
        }
        int end = trimmed.length();
        while (end > 0 && trimmed.charAt(end - 1) == '/') {
            end--;
        }
        return trimmed.substring(0, end);
    }

    private static IllegalStateException invalidFrontendUrl() {
        return new IllegalStateException(
                "app.auth.frontend-url (APP_FRONTEND_URL) must be an absolute http/https URL "
                        + "with host, without credentials, query or fragment");
    }
}
