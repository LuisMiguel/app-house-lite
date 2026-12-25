package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.support.PostgresTestSupport;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.initial-admin-email=cookie-default-admin@test.local",
                "app.auth.frontend-url=http://localhost:4200"
        })
class SessionCookieDefaultIntegrationTest extends PostgresTestSupport {

    @Value("${local.server.port}")
    private int port;

    @Test
    void nonLocalSessionCookieIsHttpOnlySameSiteLaxAndSecureByDefaultWithoutMaxAge()
            throws Exception {
        List<String> cookies = authorizationSetCookies();
        String sessionCookie = sessionCookie(cookies);

        assertThat(sessionCookie)
                .containsIgnoringCase("HttpOnly")
                .containsIgnoringCase("SameSite=Lax")
                .containsIgnoringCase("Secure")
                .doesNotContainIgnoringCase("Max-Age")
                .doesNotContainIgnoringCase("Expires");
    }

    @Autowired
    private Environment environment;

    @Test
    void nonLocalProfileDefaultsSessionCookieSecureAndTimeout30m() {
        assertThat(environment.getProperty("server.servlet.session.cookie.secure"))
                .isEqualTo("true");
        assertThat(environment.getProperty("server.servlet.session.timeout"))
                .isEqualTo("30m");
    }

    private List<String> authorizationSetCookies() throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/oauth2/authorization/google"))
                .GET()
                .build();
        HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
        assertThat(response.statusCode()).isEqualTo(302);
        return response.headers().allValues("set-cookie");
    }

    private static String sessionCookie(List<String> cookies) {
        return cookies.stream()
                .filter(cookie -> cookie.startsWith("JSESSIONID="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No JSESSIONID cookie in " + cookies));
    }
}
