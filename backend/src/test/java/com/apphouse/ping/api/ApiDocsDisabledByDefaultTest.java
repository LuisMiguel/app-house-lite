package com.apphouse.ping.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import com.apphouse.support.PostgresTestSupport;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Verifica que el contrato OpenAPI no se expone en el perfil por defecto (SEC-007).
 */
@SpringBootTest(properties = {
        "app.initial-admin-email=admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
@AutoConfigureMockMvc
class ApiDocsDisabledByDefaultTest extends PostgresTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void apiDocsIsNotExposedByDefault() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isNotFound());
    }
}
