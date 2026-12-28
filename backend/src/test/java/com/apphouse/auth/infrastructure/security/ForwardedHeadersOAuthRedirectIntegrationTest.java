package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.support.PostgresTestSupport;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.initial-admin-email=forwarded-headers-admin@test.local",
                "app.auth.frontend-url=http://localhost:4200"
        })
class ForwardedHeadersOAuthRedirectIntegrationTest extends PostgresTestSupport {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private Environment environment;

    @Test
    void startupUsesWebServerForwardedHeaderStrategy() {
        assertThat(environment.getProperty("server.request.header.forwarded.strategy"))
                .isEqualTo("web-server");
    }

    @Test
    void oauthRedirectUsesPublicOriginFromForwardedHeaders() throws Exception {
        HttpResponse<Void> response = authorize(Map.of(
                "X-Forwarded-Proto", "https",
                "X-Forwarded-Host", "app.example.test",
                "X-Forwarded-Port", "443"));

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("location")).hasValueSatisfying(location -> {
            assertThat(location).startsWith("https://accounts.google.com/");
            assertThat(location)
                    .contains("redirect_uri=https://app.example.test/login/oauth2/code/google");
        });
    }

    @Test
    void oauthRedirectKeepsNonDefaultForwardedPort() throws Exception {
        HttpResponse<Void> response = authorize(Map.of(
                "X-Forwarded-Proto", "https",
                "X-Forwarded-Host", "app.example.test",
                "X-Forwarded-Port", "8443"));

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("location")).hasValueSatisfying(location ->
                assertThat(location)
                        .contains("redirect_uri=https://app.example.test:8443/login/oauth2/code/google"));
    }

    @Test
    void oauthRedirectFallsBackToLocalOriginWithoutForwardedHeaders() throws Exception {
        HttpResponse<Void> response = authorize(Map.of());

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("location")).hasValueSatisfying(location ->
                assertThat(location)
                        .contains("redirect_uri=http://localhost:" + port + "/login/oauth2/code/google"));
    }

    private HttpResponse<Void> authorize(Map<String, String> headers) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/oauth2/authorization/google"))
                .GET();
        headers.forEach(builder::header);
        return client.send(builder.build(), HttpResponse.BodyHandlers.discarding());
    }
}
