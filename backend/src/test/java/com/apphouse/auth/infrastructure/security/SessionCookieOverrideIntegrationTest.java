package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.support.PostgresTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

@SpringBootTest(properties = {
        "app.initial-admin-email=cookie-override-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "APP_SESSION_COOKIE_SECURE=false",
        "APP_SESSION_TIMEOUT=15m"
})
class SessionCookieOverrideIntegrationTest extends PostgresTestSupport {

    @Autowired
    private Environment environment;

    @Test
    void explicitSessionCookieSecureAndTimeoutOverridesWinOverDefaults() {
        assertThat(environment.getProperty("server.servlet.session.cookie.secure"))
                .isEqualTo("false");
        assertThat(environment.getProperty("server.servlet.session.timeout"))
                .isEqualTo("15m");
    }
}
