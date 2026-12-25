package com.apphouse.ping.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "app.initial-admin-email=admin@test.local")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class PingApiIntegrationTest extends PostgresTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void cleanTestData() {
        new JdbcTemplate(dataSource).update(
                "DELETE FROM app_user WHERE email LIKE 'ping-it-%'");
    }

    @Test
    void pingReturns200WithExactJson() throws Exception {
        mockMvc.perform(get("/api/v1/ping"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"status\":\"ok\"}", true));
    }

    @Test
    void apiDocsContainsPingRouteAndMetadata() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/ping']").exists())
                .andExpect(jsonPath("$.info.title").value("app-house API"))
                .andExpect(jsonPath("$.info.version").value("v1"));
    }

    @Test
    void actuatorHealthIsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void unknownRouteReturns404ResourceNotFound() throws Exception {
        Instant now = Instant.now();
        User actor = userRepository.save(new User(
                null, "ping-it-user@example.com", "Ping", "User",
                UserStatus.APPROVED, null, now, now, null));

        mockMvc.perform(get("/api/v1/inexistente").with(user(actor.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void errorEndpointReturnsCentralizedResponse() throws Exception {
        mockMvc.perform(get("/error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Error interno"));
    }

    @Test
    void unsupportedMethodReturns405MethodNotAllowed() throws Exception {
        mockMvc.perform(post("/api/v1/ping").with(user("tester")).with(csrf()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }
}
