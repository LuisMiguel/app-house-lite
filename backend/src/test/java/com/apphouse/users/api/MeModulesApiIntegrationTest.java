package com.apphouse.users.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import java.time.Instant;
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

@SpringBootTest(properties = "app.initial-admin-email=catalog-admin@test.local")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class MeModulesApiIntegrationTest extends PostgresTestSupport {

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
    void withoutSessionReturns401Uniform() throws Exception {
        mockMvc.perform(get("/api/v1/me/modules"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/me/modules"));
    }

    @Test
    void returnsOnlyActiveModulesWithReaderOrAdminRoleAndRoleField() throws Exception {
        User actor = saveUser("catalog-it-me@example.com", UserStatus.APPROVED);
        Module alpha = saveModule("catalog-it-alpha", "Alpha", true);
        saveModule("catalog-it-beta", "Beta", false);

        assignRole(actor, "users", ModuleRole.READER);
        assignRole(actor, "groups", ModuleRole.ADMIN);
        assignRole(actor, "modules", ModuleRole.NO_ACCESS);
        userModuleRoleRepository.save(new UserModuleRole(actor.id(), alpha.id(), ModuleRole.ADMIN));
        assignRole(actor, "catalog-it-beta", ModuleRole.READER);

        mockMvc.perform(get("/api/v1/me/modules").with(user(actor.email())))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].code").value("catalog-it-alpha"))
                .andExpect(jsonPath("$[0].role").value("ADMIN"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].name").value("Alpha"))
                .andExpect(jsonPath("$[0].description").value("desc catalog-it-alpha"))
                .andExpect(jsonPath("$[0].version").isNumber())
                .andExpect(jsonPath("$[1].code").value("groups"))
                .andExpect(jsonPath("$[1].role").value("ADMIN"))
                .andExpect(jsonPath("$[2].code").value("users"))
                .andExpect(jsonPath("$[2].role").value("READER"))
                .andExpect(content().string(not(containsString("catalog-it-beta"))))
                .andExpect(content().string(not(containsString("modules"))));
    }

    @Test
    void exposesMailboxAndMailFiltersAccordingToRoleAndActiveState() throws Exception {
        User actor = saveUser("catalog-it-me-mail@example.com", UserStatus.APPROVED);
        User hidden = saveUser("catalog-it-me-mail-hidden@example.com", UserStatus.APPROVED);
        assignRole(actor, "mailbox", ModuleRole.ADMIN);
        assignRole(actor, "mail-filters", ModuleRole.READER);
        assignRole(hidden, "mailbox", ModuleRole.NO_ACCESS);

        mockMvc.perform(get("/api/v1/me/modules").with(user(actor.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].code").value("mail-filters"))
                .andExpect(jsonPath("$[0].role").value("READER"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[1].code").value("mailbox"))
                .andExpect(jsonPath("$[1].role").value("ADMIN"))
                .andExpect(jsonPath("$[1].active").value(true));

        mockMvc.perform(get("/api/v1/me/modules").with(user(hidden.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0))
                .andExpect(content().string(not(containsString("mailbox"))));
    }

    @Test
    void deactivatedBusinessModuleReturns200AndIsHiddenFromMeModules() throws Exception {
        User actor = saveUser("catalog-it-me-deactivate@example.com", UserStatus.APPROVED);
        assignRole(actor, "modules", ModuleRole.ADMIN);
        assignRole(actor, "mailbox", ModuleRole.ADMIN);
        Module mailbox = moduleRepository.findByCode("mailbox").orElseThrow();

        try {
            mockMvc.perform(put("/api/v1/modules/mailbox")
                            .with(user(actor.email()))
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateBody("Mailbox", "Deactivated business module", false,
                                    mailbox.version())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("mailbox"))
                    .andExpect(jsonPath("$.active").value(false));

            mockMvc.perform(get("/api/v1/me/modules").with(user(actor.email())))
                    .andExpect(status().isOk())
                    .andExpect(content().string(not(containsString("mailbox"))));
        } finally {
            Module current = moduleRepository.findByCode("mailbox").orElseThrow();
            moduleRepository.save(current.withDetails(
                    current.name(), current.description(), true, current.version()));
        }
    }

    @Test
    void inactiveModuleWithAdminRoleIsHidden() throws Exception {
        User actor = saveUser("catalog-it-me-inactive@example.com", UserStatus.APPROVED);
        saveModule("catalog-it-hidden", "Hidden", false);
        assignRole(actor, "catalog-it-hidden", ModuleRole.ADMIN);

        mockMvc.perform(get("/api/v1/me/modules").with(user(actor.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0))
                .andExpect(content().string(not(containsString("catalog-it-hidden"))));
    }

    @Test
    void userWithOnlyNoAccessReturnsEmptyList() throws Exception {
        User actor = saveUser("catalog-it-me-noaccess@example.com", UserStatus.APPROVED);
        assignRole(actor, "users", ModuleRole.NO_ACCESS);

        mockMvc.perform(get("/api/v1/me/modules").with(user(actor.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void userWithoutRoleRowsReturnsEmptyList() throws Exception {
        User actor = saveUser("catalog-it-me-noroles@example.com", UserStatus.APPROVED);

        mockMvc.perform(get("/api/v1/me/modules").with(user(actor.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void notApprovedUserReturns401UniformWithoutLeakingStatus() throws Exception {
        User actor = saveUser("catalog-it-me-pending@example.com", UserStatus.PENDING);

        mockMvc.perform(get("/api/v1/me/modules").with(user(actor.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/me/modules"))
                .andExpect(content().string(not(containsString("PENDING"))));
    }

    @Test
    void unknownUserReturns401Uniform() throws Exception {
        mockMvc.perform(get("/api/v1/me/modules")
                        .with(user("catalog-it-unknown@example.com")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void openApiContractDocumentsMeModulesEndpoint() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/me/modules'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/modules'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/modules'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/modules'].get.responses['403']")
                        .doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/me/modules'].get.security[0].sessionCookie")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.MeModuleResponse").exists());
    }

    private void assignRole(User actor, String moduleCode, ModuleRole role) {
        Module module = moduleRepository.findByCode(moduleCode).orElseThrow();
        userModuleRoleRepository.save(new UserModuleRole(actor.id(), module.id(), role));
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

    private static String updateBody(String name, String description, boolean active, int version) {
        return "{\"name\":\"" + name + "\",\"description\":\"" + description
                + "\",\"active\":" + active + ",\"version\":" + version + "}";
    }
}
