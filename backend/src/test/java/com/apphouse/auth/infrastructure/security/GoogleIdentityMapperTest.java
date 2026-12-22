package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.auth.domain.model.GoogleIdentity;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GoogleIdentityMapperTest {

    private final GoogleIdentityMapper mapper = new GoogleIdentityMapper();

    @Test
    void mapsAllClaimsWithBooleanEmailVerified() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("email", "ada@gmail.com");
        claims.put("email_verified", true);
        claims.put("given_name", "Ada");
        claims.put("family_name", "Lovelace");
        claims.put("sub", "google-sub-1");
        claims.put("untrusted", "ignored");

        GoogleIdentity identity = mapper.map(claims);

        assertThat(identity.email()).isEqualTo("ada@gmail.com");
        assertThat(identity.firstName()).isEqualTo("Ada");
        assertThat(identity.lastName()).isEqualTo("Lovelace");
        assertThat(identity.emailVerified()).isTrue();
        assertThat(identity.subject()).isEqualTo("google-sub-1");
    }

    @Test
    void acceptsTextTrueForEmailVerifiedCaseInsensitively() {
        GoogleIdentity upper = mapper.map(Map.of(
                "email", "a@gmail.com", "email_verified", "TRUE"));
        GoogleIdentity lower = mapper.map(Map.of(
                "email", "b@gmail.com", "email_verified", "true"));

        assertThat(upper.emailVerified()).isTrue();
        assertThat(lower.emailVerified()).isTrue();
    }

    @Test
    void rejectsFalseTextAndUnexpectedTypesForEmailVerified() {
        assertThat(mapper.map(Map.of("email_verified", false)).emailVerified()).isFalse();
        assertThat(mapper.map(Map.of("email_verified", "false")).emailVerified()).isFalse();
        assertThat(mapper.map(Map.of("email_verified", "1")).emailVerified()).isFalse();
        assertThat(mapper.map(Map.of("email_verified", 1)).emailVerified()).isFalse();
        assertThat(mapper.map(Map.of()).emailVerified()).isFalse();
    }

    @Test
    void missingOrNonStringClaimsBecomeNull() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("email", 123);
        claims.put("given_name", null);
        claims.remove("family_name");

        GoogleIdentity identity = mapper.map(claims);

        assertThat(identity.email()).isNull();
        assertThat(identity.firstName()).isNull();
        assertThat(identity.lastName()).isNull();
        assertThat(identity.subject()).isNull();
        assertThat(identity.emailVerified()).isFalse();
    }

    @Test
    void nullClaimsMapToEmptyIdentity() {
        GoogleIdentity identity = mapper.map(null);

        assertThat(identity.email()).isNull();
        assertThat(identity.firstName()).isNull();
        assertThat(identity.lastName()).isNull();
        assertThat(identity.emailVerified()).isFalse();
        assertThat(identity.subject()).isNull();
    }
}
