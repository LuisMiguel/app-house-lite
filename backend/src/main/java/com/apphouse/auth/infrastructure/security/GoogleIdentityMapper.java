package com.apphouse.auth.infrastructure.security;

import com.apphouse.auth.domain.model.GoogleIdentity;
import java.util.Map;

/**
 * Extrae la identidad de Google de los claims OIDC ({@code email}, {@code email_verified},
 * {@code given_name}, {@code family_name} y {@code sub}) sin confiar en otros atributos.
 */
public class GoogleIdentityMapper {

    public GoogleIdentity map(Map<String, Object> claims) {
        Map<String, Object> source = claims == null ? Map.of() : claims;
        return new GoogleIdentity(
                stringClaim(source, "email"),
                stringClaim(source, "given_name"),
                stringClaim(source, "family_name"),
                booleanClaim(source.get("email_verified")),
                stringClaim(source, "sub"));
    }

    private static String stringClaim(Map<String, Object> claims, String name) {
        Object value = claims.get(name);
        return value instanceof String text ? text : null;
    }

    private static boolean booleanClaim(Object value) {
        if (value instanceof Boolean flag) {
            return flag;
        }
        if (value instanceof String text) {
            return "true".equalsIgnoreCase(text.trim());
        }
        return false;
    }
}
