package com.apphouse.modules.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.support.PostgresTestSupport;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "app.initial-admin-email=catalog-admin@test.local")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class ModulesApiIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ModuleRepository moduleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserModuleRoleRepository userModuleRoleRepository;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        deleteTestData();
    }

    @AfterEach
    void tearDown() {
        deleteTestData();
    }

    @Test
    void listModulesWithoutSessionReturns401Uniform() throws Exception {
        mockMvc.perform(get("/api/v1/modules"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/modules"));
    }

    @Test
    void listModulesWithAdminShowsAllModulesIncludingInactiveBusinessSortedByCode()
            throws Exception {
        User admin = approvedUserWithRole(
                "catalog-it-admin-list@example.com", "modules", ModuleRole.ADMIN);
        saveModule("catalog-it-inactive", "Inactive module", false);

        MvcResult result = mockMvc.perform(get("/api/v1/modules").with(user(admin.email())))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        List<String> codes = JsonPath.read(body, "$[*].code");
        assertThat(codes)
                .isSorted()
                .contains("users", "groups", "modules", "access-logs", "catalog-it-inactive");
        List<Boolean> active = JsonPath.read(
                body, "$[?(@.code == 'catalog-it-inactive')].active");
        assertThat(active).containsExactly(false);
    }

    @Test
    void listModulesWithReaderSucceeds() throws Exception {
        User reader = approvedUserWithRole(
                "catalog-it-reader-list@example.com", "modules", ModuleRole.READER);

        mockMvc.perform(get("/api/v1/modules").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void listModulesWithNoAccessRoleReturns404Uniform() throws Exception {
        User actor = approvedUserWithRole(
                "catalog-it-noaccess@example.com", "modules", ModuleRole.NO_ACCESS);

        mockMvc.perform(get("/api/v1/modules").with(user(actor.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Recurso no encontrado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/modules"));
    }

    @Test
    void listModulesWithoutRoleRowReturns404Uniform() throws Exception {
        User actor = saveUser("catalog-it-norole@example.com", UserStatus.APPROVED);

        mockMvc.perform(get("/api/v1/modules").with(user(actor.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void listModulesWithPendingUserReturns401UniformWithoutLeakingStatus() throws Exception {
        User actor = saveUser("catalog-it-pending@example.com", UserStatus.PENDING);

        mockMvc.perform(get("/api/v1/modules").with(user(actor.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(content().string(not(containsString("PENDING"))));
    }

    @Test
    void getModuleWithReaderReturns200() throws Exception {
        User reader = approvedUserWithRole(
                "catalog-it-reader-get@example.com", "modules", ModuleRole.READER);

        mockMvc.perform(get("/api/v1/modules/users").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.code").value("users"))
                .andExpect(jsonPath("$.name").value("Users"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.version").isNumber());
    }

    @Test
    void getModuleMissingReturns404ResourceNotFound() throws Exception {
        User admin = approvedUserWithRole(
                "catalog-it-admin-get@example.com", "modules", ModuleRole.ADMIN);

        mockMvc.perform(get("/api/v1/modules/catalog-it-missing").with(user(admin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Recurso no encontrado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/modules/catalog-it-missing"));
    }

    @Test
    void getModuleWithNoAccessReturns404Uniform() throws Exception {
        User actor = saveUser("catalog-it-get-denied@example.com", UserStatus.APPROVED);

        mockMvc.perform(get("/api/v1/modules/users").with(user(actor.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void updateModuleWithReaderReturns403Uniform() throws Exception {
        User reader = approvedUserWithRole(
                "catalog-it-reader-put@example.com", "modules", ModuleRole.READER);
        saveModule("catalog-it-reader-update", "Reader target", true);

        mockMvc.perform(put("/api/v1/modules/catalog-it-reader-update")
                        .with(user(reader.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Changed", "Desc", true, 0)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.details").isEmpty());

        Module reloaded = moduleRepository.findByCode("catalog-it-reader-update").orElseThrow();
        assertThat(reloaded.name()).isEqualTo("Reader target");
        assertThat(reloaded.version()).isZero();
    }

    @Test
    void updateModuleWithAdminUpdatesFieldsKeepsCodeAndIncrementsVersion() throws Exception {
        User admin = approvedUserWithRole(
                "catalog-it-admin-update@example.com", "modules", ModuleRole.ADMIN);
        Module module = saveModule("catalog-it-update", "Original", true);

        mockMvc.perform(put("/api/v1/modules/catalog-it-update")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"catalog-it-hacked\","
                                + "\"name\":\"Updated name\","
                                + "\"description\":\"Updated description\","
                                + "\"active\":true,\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(module.id()))
                .andExpect(jsonPath("$.code").value("catalog-it-update"))
                .andExpect(jsonPath("$.name").value("Updated name"))
                .andExpect(jsonPath("$.description").value("Updated description"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void updateModuleCanDeactivateAndReactivateBusinessModule() throws Exception {
        User admin = approvedUserWithRole(
                "catalog-it-admin-toggle@example.com", "modules", ModuleRole.ADMIN);
        saveModule("catalog-it-toggle", "Toggle", true);

        mockMvc.perform(put("/api/v1/modules/catalog-it-toggle")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Toggle", "Inactive now", false, 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/modules/catalog-it-toggle")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Toggle", "Active again", true, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("catalog-it-toggle"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.description").value("Active again"));
    }

    @Test
    void updateSystemModuleDeactivationReturns409SystemModuleProtected() throws Exception {
        User admin = approvedUserWithRole(
                "catalog-it-admin-system@example.com", "modules", ModuleRole.ADMIN);
        Module users = moduleRepository.findByCode("users").orElseThrow();

        mockMvc.perform(put("/api/v1/modules/users")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Users", "Attempt", false, users.version())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("SYSTEM_MODULE_PROTECTED"))
                .andExpect(jsonPath("$.message").value(
                        "Los módulos del sistema no se pueden desactivar"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/modules/users"));

        Module reloaded = moduleRepository.findByCode("users").orElseThrow();
        assertThat(reloaded.active()).isTrue();
        assertThat(reloaded.version()).isEqualTo(users.version());
    }

    @Test
    void updateWithStaleVersionReturns409OptimisticLockConflict() throws Exception {
        User admin = approvedUserWithRole(
                "catalog-it-admin-conflict@example.com", "modules", ModuleRole.ADMIN);
        saveModule("catalog-it-conflict", "Original", true);

        mockMvc.perform(put("/api/v1/modules/catalog-it-conflict")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("First", "First change", true, 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/modules/catalog-it-conflict")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Second", "Stale change", true, 0)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"))
                .andExpect(jsonPath("$.message").value(
                        "El recurso fue modificado por otra operación; recarga y vuelve a intentarlo"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/modules/catalog-it-conflict"));

        Module reloaded = moduleRepository.findByCode("catalog-it-conflict").orElseThrow();
        assertThat(reloaded.name()).isEqualTo("First");
        assertThat(reloaded.version()).isEqualTo(1);
    }

    @Test
    void updateModuleValidatesRequestFields() throws Exception {
        User admin = approvedUserWithRole(
                "catalog-it-admin-validation@example.com", "modules", ModuleRole.ADMIN);

        expectValidationError(admin, "{\"name\":\"Ok\",\"description\":\"Desc\","
                + "\"active\":true}", "version", "REQUIRED");
        expectValidationError(admin, "{\"name\":\"Ok\",\"description\":\"Desc\","
                + "\"version\":0}", "active", "REQUIRED");
        expectValidationError(admin, "{\"name\":\" \",\"description\":\"Desc\","
                + "\"active\":true,\"version\":0}", "name", "REQUIRED");
        expectValidationError(admin, updateBody("x".repeat(121), "Desc", true, 0),
                "name", "SIZE");
        expectValidationError(admin, updateBody("Ok", "x".repeat(501), true, 0),
                "description", "SIZE");
        expectValidationError(admin, updateBody("Ok", "Desc", true, -1),
                "version", "SIZE");
    }

    @Test
    void updateModuleWithoutCsrfReturns403CsrfTokenInvalidAndKeepsModule() throws Exception {
        User admin = approvedUserWithRole(
                "catalog-it-admin-csrf@example.com", "modules", ModuleRole.ADMIN);
        saveModule("catalog-it-csrf", "Csrf target", true);

        mockMvc.perform(put("/api/v1/modules/catalog-it-csrf")
                        .with(user(admin.email()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Changed", "Desc", true, 0)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"))
                .andExpect(jsonPath("$.message").value("Token CSRF inválido"));

        Module reloaded = moduleRepository.findByCode("catalog-it-csrf").orElseThrow();
        assertThat(reloaded.name()).isEqualTo("Csrf target");
    }

    @Test
    void updateMissingModuleReturns404ResourceNotFound() throws Exception {
        User admin = approvedUserWithRole(
                "catalog-it-admin-missing@example.com", "modules", ModuleRole.ADMIN);

        mockMvc.perform(put("/api/v1/modules/catalog-it-missing")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Name", "Desc", true, 0)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void createAndDeleteModuleEndpointsAreNotExposed() throws Exception {
        User admin = approvedUserWithRole(
                "catalog-it-admin-methods@example.com", "modules", ModuleRole.ADMIN);

        mockMvc.perform(post("/api/v1/modules")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));

        mockMvc.perform(delete("/api/v1/modules/users")
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void openApiContractDocumentsModuleCatalogOperations() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/modules'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules'].get.responses['403']")
                        .doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/modules'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules'].get.security[0].sessionCookie")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules'].post").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/modules'].delete").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].get.responses['200']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].get.responses['401']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].get.responses['403']")
                        .doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].get.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].put.responses['200']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].put.responses['400']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].put.responses['401']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].put.responses['403']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].put.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].put.responses['409']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/modules/{code}'].put"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.components.schemas.ModuleResponse").exists())
                .andExpect(jsonPath("$.components.schemas.UpdateModuleRequest").exists());
    }

    private void expectValidationError(
            User actor, String body, String field, String fieldCode) throws Exception {
        mockMvc.perform(put("/api/v1/modules/users")
                        .with(user(actor.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Error de validación"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field))
                .andExpect(jsonPath("$.fieldErrors[0].code").value(fieldCode));
    }

    private User approvedUserWithRole(String email, String moduleCode, ModuleRole role) {
        User actor = saveUser(email, UserStatus.APPROVED);
        Module module = moduleRepository.findByCode(moduleCode).orElseThrow();
        userModuleRoleRepository.save(new UserModuleRole(actor.id(), module.id(), role));
        return actor;
    }

    private User saveUser(String email, UserStatus status) {
        return userRepository.save(new User(
                null,
                email,
                "Test",
                "User",
                status,
                null,
                NOW,
                status == UserStatus.APPROVED ? NOW : null,
                null));
    }

    private Module saveModule(String code, String name, boolean active) {
        return moduleRepository.save(new Module(null, code, name, "desc " + code, active));
    }

    private void deleteTestData() {
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'catalog-it-%')");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE module_id IN "
                + "(SELECT id FROM app_module WHERE code LIKE 'catalog-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'catalog-it-%'");
        jdbcTemplate.update("DELETE FROM app_module WHERE code LIKE 'catalog-it-%'");
    }

    private static String updateBody(
            String name, String description, boolean active, int version) {
        return "{\"name\":\"" + name + "\",\"description\":\"" + description
                + "\",\"active\":" + active + ",\"version\":" + version + "}";
    }
}
