package com.apphouse.users.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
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
import java.util.Map;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = "app.initial-admin-email=init-admin-users@test.local")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class UsersAdministrationApiIntegrationTest extends PostgresTestSupport {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserModuleRoleRepository userModuleRoleRepository;

    @Autowired
    private ModuleRepository moduleRepository;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group root;
    private Group scope;
    private Group child;
    private Group grandChild;
    private Group outside;
    private User scopeAdmin;
    private User limitedAdmin;
    private User readerScope;
    private User childReader;
    private User noAccessActor;
    private User noRoleActor;
    private User pendingActor;
    private User noGroupAdmin;
    private User rootAdmin;
    private User rootLimited;
    private User editable;
    private User changeable;
    private User pendingNoGroup;
    private User pendingToApprove;
    private User pendingToReject;
    private User rejectedToReopen;
    private User disabledInScope;
    private User outsideUser;
    private User accessedUser;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("users-it-scope", root.id());
        child = saveGroup("users-it-child", scope.id());
        grandChild = saveGroup("users-it-grandchild", child.id());
        outside = saveGroup("users-it-outside", root.id());

        scopeAdmin = saveUser("users-it-scope-admin@example.com",
                UserStatus.APPROVED, scope.id());
        assignRole(scopeAdmin, "users", ModuleRole.ADMIN);
        assignRole(scopeAdmin, "groups", ModuleRole.ADMIN);
        assignRole(scopeAdmin, "modules", ModuleRole.READER);

        limitedAdmin = saveUser("users-it-limited-admin@example.com",
                UserStatus.APPROVED, scope.id());
        assignRole(limitedAdmin, "users", ModuleRole.ADMIN);
        assignRole(limitedAdmin, "groups", ModuleRole.READER);

        readerScope = saveUser("users-it-reader@example.com",
                UserStatus.APPROVED, scope.id());
        assignRole(readerScope, "users", ModuleRole.READER);
        assignRole(readerScope, "groups", ModuleRole.READER);

        childReader = saveUser("users-it-child-reader@example.com",
                UserStatus.APPROVED, child.id());
        assignRole(childReader, "users", ModuleRole.READER);

        noAccessActor = saveUser("users-it-noaccess@example.com",
                UserStatus.APPROVED, scope.id());
        assignRole(noAccessActor, "users", ModuleRole.NO_ACCESS);

        noRoleActor = saveUser("users-it-norole@example.com",
                UserStatus.APPROVED, scope.id());

        pendingActor = saveUser("users-it-pending-actor@example.com",
                UserStatus.PENDING, scope.id());
        assignRole(pendingActor, "users", ModuleRole.ADMIN);

        noGroupAdmin = saveUser("users-it-nogroup@example.com",
                UserStatus.APPROVED, null);
        assignRole(noGroupAdmin, "users", ModuleRole.ADMIN);

        rootAdmin = saveUser("users-it-root-admin@example.com",
                UserStatus.APPROVED, root.id());
        assignRole(rootAdmin, "users", ModuleRole.ADMIN);
        assignRole(rootAdmin, "groups", ModuleRole.ADMIN);
        assignRole(rootAdmin, "modules", ModuleRole.ADMIN);

        rootLimited = saveUser("users-it-root-limited@example.com",
                UserStatus.APPROVED, root.id());
        assignRole(rootLimited, "users", ModuleRole.ADMIN);
        assignRole(rootLimited, "groups", ModuleRole.READER);

        editable = saveUser("users-it-editable@example.com",
                UserStatus.APPROVED, child.id());
        assignRole(editable, "users", ModuleRole.NO_ACCESS);
        assignRole(editable, "groups", ModuleRole.ADMIN);

        changeable = saveUser("users-it-changeable@example.com",
                UserStatus.APPROVED, child.id());
        assignRole(changeable, "users", ModuleRole.READER);
        assignRole(changeable, "groups", ModuleRole.READER);

        pendingNoGroup = saveUser("users-it-pending@example.com",
                UserStatus.PENDING, null);
        assignRole(pendingNoGroup, "users", ModuleRole.ADMIN);

        pendingToApprove = saveUser("users-it-approve@example.com",
                UserStatus.PENDING, null);

        pendingToReject = saveUser("users-it-reject@example.com",
                UserStatus.PENDING, null);

        rejectedToReopen = saveUser("users-it-reopen@example.com",
                UserStatus.REJECTED, null);
        assignRole(rejectedToReopen, "users", ModuleRole.READER);

        disabledInScope = saveUser("users-it-disabled@example.com",
                UserStatus.DISABLED, child.id());
        assignRole(disabledInScope, "users", ModuleRole.READER);

        outsideUser = saveUser("users-it-outside@example.com",
                UserStatus.APPROVED, outside.id());
        assignRole(outsideUser, "users", ModuleRole.READER);

        accessedUser = saveUser("users-it-accessed@example.com",
                UserStatus.APPROVED, child.id(), Instant.parse("2026-12-23T09:30:00Z"));
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void noSessionReturns401Uniform() throws Exception {
        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/users"));
    }

    @Test
    void listUsersPaginatesFiltersAndEnforcesVisibility() throws Exception {
        MvcResult rootPage = mockMvc.perform(get("/api/v1/users?page=0&size=2")
                        .with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andReturn();
        Integer totalElements = JsonPath.read(
                rootPage.getResponse().getContentAsString(), "$.totalElements");
        Integer totalPages = JsonPath.read(
                rootPage.getResponse().getContentAsString(), "$.totalPages");
        assertThat(totalElements).isPositive();
        assertThat(totalPages).isEqualTo((totalElements + 1) / 2);

        mockMvc.perform(get("/api/v1/users?status=PENDING")
                        .with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].email",
                        hasItem("users-it-pending@example.com")))
                .andExpect(jsonPath("$.content[*].status",
                        org.hamcrest.Matchers.everyItem(
                                org.hamcrest.Matchers.is("PENDING"))));

        MvcResult scopedList = mockMvc.perform(get("/api/v1/users")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andReturn();
        List<String> scopedEmails = JsonPath.read(
                scopedList.getResponse().getContentAsString(), "$.content[*].email");
        assertThat(scopedEmails)
                .contains("users-it-editable@example.com", "users-it-changeable@example.com",
                        "users-it-disabled@example.com")
                .doesNotContain("users-it-root-admin@example.com",
                        "users-it-outside@example.com",
                        "users-it-pending@example.com");

        mockMvc.perform(get("/api/v1/users?groupId=" + child.id())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].email",
                        hasItem("users-it-editable@example.com")))
                .andExpect(jsonPath("$.content[*].groupId", org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(child.id().intValue()))));

        mockMvc.perform(get("/api/v1/users?groupId=" + outside.id())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/users?groupId=" + outside.id())
                        .with(user(rootAdmin.email())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users").with(user(readerScope.email())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users").with(user(noAccessActor.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/users").with(user(noRoleActor.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/users").with(user(noGroupAdmin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/users").with(user(pendingActor.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void listOrdersPendingFirstThenIdAscendingAcrossPagesAndFilters() throws Exception {
        mockMvc.perform(get("/api/v1/users?page=0&size=2").with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email")
                        .value("users-it-pending-actor@example.com"))
                .andExpect(jsonPath("$.content[0].status").value("PENDING"))
                .andExpect(jsonPath("$.content[1].email")
                        .value("users-it-scope-admin@example.com"))
                .andExpect(jsonPath("$.content[1].status").value("APPROVED"));

        mockMvc.perform(get("/api/v1/users?page=1&size=2").with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email")
                        .value("users-it-limited-admin@example.com"))
                .andExpect(jsonPath("$.content[1].email")
                        .value("users-it-reader@example.com"));

        mockMvc.perform(get("/api/v1/users?status=PENDING&page=0&size=2")
                        .with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email")
                        .value("users-it-pending-actor@example.com"))
                .andExpect(jsonPath("$.content[1].email")
                        .value("users-it-pending@example.com"));

        mockMvc.perform(get("/api/v1/users?status=PENDING&page=1&size=2")
                        .with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email")
                        .value("users-it-approve@example.com"))
                .andExpect(jsonPath("$.content[1].email")
                        .value("users-it-reject@example.com"));

        mockMvc.perform(get("/api/v1/users?groupId=" + scope.id() + "&page=0&size=2")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email")
                        .value("users-it-pending-actor@example.com"))
                .andExpect(jsonPath("$.content[1].email")
                        .value("users-it-scope-admin@example.com"));
    }

    @Test
    void exposesLastAccessAtNullOrValueInListAndDetail() throws Exception {
        MvcResult listResult = mockMvc.perform(get("/api/v1/users?groupId=" + child.id())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andReturn();
        String body = listResult.getResponse().getContentAsString();
        List<Map<String, Object>> accessed = JsonPath.read(
                body, "$.content[?(@.email == 'users-it-accessed@example.com')]");
        List<Map<String, Object>> never = JsonPath.read(
                body, "$.content[?(@.email == 'users-it-changeable@example.com')]");
        assertThat(accessed).hasSize(1);
        assertThat(accessed.get(0).get("lastAccessAt")).isEqualTo("2026-12-23T09:30:00Z");
        assertThat(never).hasSize(1);
        assertThat(never.get(0)).containsKey("lastAccessAt");
        assertThat(never.get(0).get("lastAccessAt")).isNull();

        mockMvc.perform(get("/api/v1/users/" + accessedUser.id())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastAccessAt").value("2026-12-23T09:30:00Z"));
        mockMvc.perform(get("/api/v1/users/" + changeable.id())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastAccessAt").doesNotExist());
    }

    @Test
    void pendingCountAndPendingVisibilityAreScopedToRoot() throws Exception {
        mockMvc.perform(get("/api/v1/users/pending-count").with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));
        mockMvc.perform(get("/api/v1/users/pending-count").with(user(childReader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
        mockMvc.perform(get("/api/v1/users/pending-count").with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(4));
        mockMvc.perform(get("/api/v1/users/pending-count").with(user(readerScope.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));

        mockMvc.perform(get("/api/v1/users/" + pendingNoGroup.id())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        MvcResult rootPending = mockMvc.perform(get("/api/v1/users/" + pendingNoGroup.id())
                        .with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(pendingNoGroup.id()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.groupId").doesNotExist())
                .andReturn();
        List<String> roles = JsonPath.read(
                rootPending.getResponse().getContentAsString(),
                "$.modules[*].role");
        assertThat(roles).isNotEmpty().allMatch("NO_ACCESS"::equals);
        List<String> moduleCodes = JsonPath.read(
                rootPending.getResponse().getContentAsString(), "$.modules[*].code");
        assertThat(moduleCodes).contains("users", "groups", "modules");
    }

    @Test
    void getUserDetailShowsModulesAndRolesAndEnforcesVisibility() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/users/" + changeable.id())
                        .with(user(readerScope.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(changeable.id()))
                .andExpect(jsonPath("$.email").value("users-it-changeable@example.com"))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.version").value(0))
                .andReturn();
        String body = result.getResponse().getContentAsString();
        List<String> userRoles = JsonPath.read(
                body, "$.modules[?(@.code == 'users')].role");
        List<String> groupRoles = JsonPath.read(
                body, "$.modules[?(@.code == 'groups')].role");
        List<String> moduleRoles = JsonPath.read(
                body, "$.modules[?(@.code == 'modules')].role");
        assertThat(userRoles).containsExactly("READER");
        assertThat(groupRoles).containsExactly("READER");
        assertThat(moduleRoles).containsExactly("NO_ACCESS");

        mockMvc.perform(get("/api/v1/users/" + outsideUser.id())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/users/999999").with(user(scopeAdmin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/users/" + changeable.id())
                        .with(user(noAccessActor.email())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/users/" + changeable.id())
                        .with(user(pendingActor.email())))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/" + changeable.id())
                        .with(user(childReader.email())))
                .andExpect(status().isOk());
    }

    @Test
    void updateUserPatchesFieldsValidatesAndDetectsStaleVersion() throws Exception {
        mockMvc.perform(patch("/api/v1/users/" + changeable.id())
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Janet\",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Janet"))
                .andExpect(jsonPath("$.lastName").value("User"))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(patch("/api/v1/users/" + changeable.id())
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"Smith\",\"version\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Janet"))
                .andExpect(jsonPath("$.lastName").value("Smith"))
                .andExpect(jsonPath("$.version").value(2));

        mockMvc.perform(patch("/api/v1/users/" + changeable.id())
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Stale\",\"version\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));

        String url = "/api/v1/users/" + editable.id();
        expectValidation(patch(url)
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"NoVersion\"}"), "version", "REQUIRED");
        expectValidation(patch(url)
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"X\",\"version\":-1}"), "version", "SIZE");
        expectValidation(patch(url)
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"  \",\"version\":0}"),
                "firstName", "PATTERN");
        expectValidation(patch(url)
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"" + "x".repeat(121) + "\",\"version\":0}"),
                "firstName", "SIZE");
        expectValidation(patch(url)
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"lastName\":\"" + "x".repeat(201) + "\",\"version\":0}"),
                "lastName", "SIZE");
        expectValidation(patch(url)
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\":0}"), "atLeastOneNamePresent", "INVALID_VALUE");

        mockMvc.perform(patch(url)
                        .with(user(readerScope.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Denied\",\"version\":0}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(patch(url)
                        .with(user(scopeAdmin.email()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"NoCsrf\",\"version\":0}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"))
                .andExpect(jsonPath("$.message").value("Token CSRF inválido"));
        mockMvc.perform(patch("/api/v1/users/" + outsideUser.id())
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Outside\",\"version\":0}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(patch("/api/v1/users/" + pendingNoGroup.id())
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Hidden\",\"version\":0}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateUserRejectsBlankNamesAndAcceptsMultilineNonBlankName() throws Exception {
        String url = "/api/v1/users/" + editable.id();
        expectValidation(patch(url)
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"lastName\":\" \\t \",\"version\":0}"),
                "lastName", "PATTERN");
        expectValidation(patch(url)
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"" + " ".repeat(120) + "\",\"version\":0}"),
                "firstName", "PATTERN");

        mockMvc.perform(patch(url)
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"A\\nB\",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("A\nB"))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void changeGroupMovesVisibleUsersAndRejectsInvalidTransitions() throws Exception {
        mockMvc.perform(put("/api/v1/users/" + changeable.id() + "/group")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + scope.id() + ",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupId").value(scope.id()))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/users/" + changeable.id() + "/group")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + child.id() + ",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));

        mockMvc.perform(put("/api/v1/users/" + editable.id() + "/group")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + outside.id() + ",\"version\":0}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(put("/api/v1/users/" + pendingNoGroup.id() + "/group")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + root.id() + ",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

        mockMvc.perform(put("/api/v1/users/" + disabledInScope.id() + "/group")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + scope.id() + ",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"))
                .andExpect(jsonPath("$.groupId").value(scope.id()));

        expectValidation(put("/api/v1/users/" + changeable.id() + "/group")
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\":1}"), "groupId", "REQUIRED");
        expectValidation(put("/api/v1/users/" + changeable.id() + "/group")
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"groupId\":" + scope.id() + "}"), "version", "REQUIRED");

        mockMvc.perform(put("/api/v1/users/" + changeable.id() + "/group")
                        .with(user(readerScope.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + scope.id() + ",\"version\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void changeModuleRoleAppliesRulesTopeAndProtections() throws Exception {
        mockMvc.perform(put("/api/v1/users/" + editable.id() + "/modules/users/role")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"READER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modules[?(@.code == 'users')].role")
                        .value(org.hamcrest.Matchers.contains("READER")));
        assertThat(roleOf(editable, "users")).isEqualTo(ModuleRole.READER);

        mockMvc.perform(put("/api/v1/users/" + editable.id() + "/modules/users/role")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"NO_ACCESS\"}"))
                .andExpect(status().isOk());
        assertThat(roleOf(editable, "users")).isNull();

        mockMvc.perform(put("/api/v1/users/" + editable.id() + "/modules/modules/role")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ROLE_EXCEEDS_OWN"));

        mockMvc.perform(put("/api/v1/users/" + editable.id() + "/modules/groups/role")
                        .with(user(limitedAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"READER\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ROLE_EXCEEDS_OWN"));

        mockMvc.perform(put("/api/v1/users/" + scopeAdmin.id() + "/modules/users/role")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"READER\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SELF_ROLE_REDUCTION_FORBIDDEN"));

        mockMvc.perform(put("/api/v1/users/" + editable.id() + "/modules/unknown/role")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"READER\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        expectValidation(put("/api/v1/users/" + editable.id() + "/modules/users/role")
                .with(user(scopeAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"), "role", "REQUIRED");

        mockMvc.perform(put("/api/v1/users/" + pendingNoGroup.id() + "/modules/users/role")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"READER\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

        mockMvc.perform(put("/api/v1/users/" + outsideUser.id() + "/modules/users/role")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"READER\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/users/" + editable.id() + "/modules/users/role")
                        .with(user(readerScope.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"READER\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void approveUserAssignsGroupAndRolesAndValidates() throws Exception {
        mockMvc.perform(post("/api/v1/users/" + pendingToApprove.id() + "/approve")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + child.id()
                                + ",\"modules\":{\"users\":\"ADMIN\",\"groups\":\"READER\","
                                + "\"modules\":\"NO_ACCESS\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.groupId").value(child.id()))
                .andExpect(jsonPath("$.approvedAt").exists())
                .andExpect(jsonPath("$.modules[?(@.code == 'users')].role")
                        .value(org.hamcrest.Matchers.contains("ADMIN")))
                .andExpect(jsonPath("$.modules[?(@.code == 'groups')].role")
                        .value(org.hamcrest.Matchers.contains("READER")))
                .andExpect(jsonPath("$.modules[?(@.code == 'modules')].role")
                        .value(org.hamcrest.Matchers.contains("NO_ACCESS")));
        User approved = userRepository.findById(pendingToApprove.id()).orElseThrow();
        assertThat(approved.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(approved.groupId()).isEqualTo(child.id());
        assertThat(approved.approvedAt()).isNotNull();
        assertThat(roleOf(approved, "users")).isEqualTo(ModuleRole.ADMIN);
        assertThat(roleOf(approved, "groups")).isEqualTo(ModuleRole.READER);
        assertThat(roleOf(approved, "modules")).isNull();

        expectValidation(post("/api/v1/users/" + pendingToReject.id() + "/approve")
                .with(user(rootAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"modules\":{}}"), "groupId", "REQUIRED");

        mockMvc.perform(post("/api/v1/users/" + pendingToReject.id() + "/approve")
                        .with(user(rootLimited.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + child.id()
                                + ",\"modules\":{\"groups\":\"ADMIN\"}}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ROLE_EXCEEDS_OWN"));

        mockMvc.perform(post("/api/v1/users/" + pendingToReject.id() + "/approve")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + child.id()
                                + ",\"modules\":{\"unknown\":\"READER\"}}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/users/" + changeable.id() + "/approve")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + child.id() + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

        mockMvc.perform(post("/api/v1/users/" + pendingToReject.id() + "/approve")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + child.id() + "}"))
                .andExpect(status().isNotFound());

        expectValidation(post("/api/v1/users/" + pendingToReject.id() + "/approve")
                .with(user(rootAdmin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"groupId\":" + child.id()
                        + ",\"modules\":{\"users\":null}}"), "modules", "REQUIRED");

        mockMvc.perform(post("/api/v1/users/" + changeable.id() + "/approve")
                        .with(user(readerScope.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + child.id() + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void rejectReopenDisableEnableAndTransitions() throws Exception {
        mockMvc.perform(post("/api/v1/users/" + pendingToReject.id() + "/reject")
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.groupId").doesNotExist())
                .andExpect(jsonPath("$.approvedAt").doesNotExist());
        mockMvc.perform(post("/api/v1/users/" + pendingToReject.id() + "/reject")
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

        mockMvc.perform(post("/api/v1/users/" + rejectedToReopen.id() + "/reopen")
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.groupId").doesNotExist())
                .andExpect(jsonPath("$.approvedAt").doesNotExist());
        assertThat(userModuleRoleRepository.findByUserId(rejectedToReopen.id())).isEmpty();
        mockMvc.perform(post("/api/v1/users/" + rejectedToReopen.id() + "/reopen")
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

        mockMvc.perform(post("/api/v1/users/" + changeable.id() + "/disable")
                        .with(user(scopeAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"))
                .andExpect(jsonPath("$.groupId").value(child.id()))
                .andExpect(jsonPath("$.approvedAt").exists());
        mockMvc.perform(post("/api/v1/users/" + changeable.id() + "/disable")
                        .with(user(scopeAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

        mockMvc.perform(post("/api/v1/users/" + changeable.id() + "/enable")
                        .with(user(scopeAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.groupId").value(child.id()));
        mockMvc.perform(post("/api/v1/users/" + changeable.id() + "/enable")
                        .with(user(scopeAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

        mockMvc.perform(post("/api/v1/users/" + pendingToReject.id() + "/disable")
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

        mockMvc.perform(post("/api/v1/users/" + scopeAdmin.id() + "/disable")
                        .with(user(scopeAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SELF_DISABLE_FORBIDDEN"));

        mockMvc.perform(post("/api/v1/users/" + changeable.id() + "/disable")
                        .with(user(readerScope.email()))
                        .with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(post("/api/v1/users/" + outsideUser.id() + "/disable")
                        .with(user(scopeAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void changesTakeEffectOnNextRequestOfAffectedUser() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").with(user(changeable.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.group.id").value(child.id()));
        mockMvc.perform(get("/api/v1/me/modules").with(user(changeable.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'groups')].role")
                        .value(org.hamcrest.Matchers.contains("READER")));

        mockMvc.perform(put("/api/v1/users/" + changeable.id() + "/group")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + scope.id() + ",\"version\":0}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/users/" + changeable.id() + "/modules/groups/role")
                        .with(user(scopeAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auth/me").with(user(changeable.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.group.id").value(scope.id()))
                .andExpect(jsonPath("$.group.name").value("users-it-scope"));
        mockMvc.perform(get("/api/v1/me/modules").with(user(changeable.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'groups')].role")
                        .value(org.hamcrest.Matchers.contains("ADMIN")));

        mockMvc.perform(post("/api/v1/users/" + changeable.id() + "/disable")
                        .with(user(scopeAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/me").with(user(changeable.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/me/modules").with(user(changeable.email())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/users/" + changeable.id() + "/enable")
                        .with(user(scopeAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/me").with(user(changeable.email())))
                .andExpect(status().isOk());
    }

    @Test
    void validatesParametersAndMapsTypeMismatchToMalformedRequest() throws Exception {
        mockMvc.perform(get("/api/v1/users/not-a-number").with(user(rootAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        mockMvc.perform(get("/api/v1/users?groupId=abc").with(user(rootAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        mockMvc.perform(get("/api/v1/users?page=-1").with(user(rootAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        org.hamcrest.Matchers.hasItem(containsString("page"))))
                .andExpect(jsonPath("$.fieldErrors[*].code",
                        org.hamcrest.Matchers.hasItem("SIZE")));
        mockMvc.perform(get("/api/v1/users?size=0").with(user(rootAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/users?size=101").with(user(rootAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/users?status=UNKNOWN").with(user(rootAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        org.hamcrest.Matchers.hasItem(containsString("status"))))
                .andExpect(jsonPath("$.fieldErrors[*].code",
                        org.hamcrest.Matchers.hasItem("PATTERN")));
    }

    @Test
    void openApiContractDocumentsAllUserAdministrationOperations() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/users'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users'].get.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users'].get.responses['403']")
                        .doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/users'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users'].get.security[0].sessionCookie")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/pending-count'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/pending-count'].get"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/pending-count'].get"
                        + ".responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/pending-count'].get"
                        + ".responses['403']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/users/pending-count'].get"
                        + ".responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/pending-count'].get"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}'].get"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}'].get"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}'].patch"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}'].patch"
                        + ".responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}'].patch"
                        + ".responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}'].patch"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/group'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/group'].put"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/group'].put"
                        + ".responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/group'].put"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/users/{id}/modules/{moduleCode}/role'].put").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/users/{id}/modules/{moduleCode}/role'].put"
                                + ".responses['200']").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/users/{id}/modules/{moduleCode}/role'].put"
                                + ".responses['403']").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/users/{id}/modules/{moduleCode}/role'].put"
                                + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/approve'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/approve'].post"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/approve'].post"
                        + ".responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/approve'].post"
                        + ".responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/approve'].post"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/reject'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/reject'].post"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/reject'].post"
                        + ".responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/reject'].post"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/reopen'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/reopen'].post"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/reopen'].post"
                        + ".responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/reopen'].post"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/disable'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/disable'].post"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/disable'].post"
                        + ".responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/disable'].post"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/enable'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/enable'].post"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/enable'].post"
                        + ".responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/{id}/enable'].post"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.components.schemas.UserResponse").exists())
                .andExpect(jsonPath("$.components.schemas.UserResponse.properties.lastAccessAt")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.UserDetailResponse").exists())
                .andExpect(jsonPath(
                        "$.components.schemas.UserDetailResponse.properties.lastAccessAt")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.UserPageResponse").exists())
                .andExpect(jsonPath("$.components.schemas.UserModuleResponse").exists())
                .andExpect(jsonPath("$.components.schemas.PendingCountResponse").exists())
                .andExpect(jsonPath("$.components.schemas.UpdateUserRequest").exists())
                .andExpect(jsonPath("$.components.schemas.UpdateUserGroupRequest").exists())
                .andExpect(jsonPath("$.components.schemas.UpdateUserModuleRoleRequest").exists())
                .andExpect(jsonPath("$.components.schemas.ApproveUserRequest").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse").exists());
    }

    private void expectValidation(
            MockHttpServletRequestBuilder request, String fieldFragment, String fieldCode)
            throws Exception {
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andReturn();
        String body = result.getResponse().getContentAsString();
        List<String> fields = JsonPath.read(body, "$.fieldErrors[*].field");
        List<String> codes = JsonPath.read(body, "$.fieldErrors[*].code");
        boolean found = false;
        for (int i = 0; i < fields.size(); i++) {
            if (fields.get(i).contains(fieldFragment)
                    && (fieldCode == null || fieldCode.equals(codes.get(i)))) {
                found = true;
            }
        }
        assertThat(found)
                .as("Se esperaba fieldError que contenga '%s' con código %s; fields=%s codes=%s",
                        fieldFragment, fieldCode, fields, codes)
                .isTrue();
    }

    private void assignRole(User user, String moduleCode, ModuleRole role) {
        Module module = moduleRepository.findByCode(moduleCode).orElseThrow();
        userModuleRoleRepository.save(new UserModuleRole(user.id(), module.id(), role));
    }

    private ModuleRole roleOf(User user, String moduleCode) {
        Module module = moduleRepository.findByCode(moduleCode).orElseThrow();
        return userModuleRoleRepository.findByUserId(user.id()).stream()
                .filter(role -> role.moduleId().equals(module.id()))
                .map(UserModuleRole::role)
                .findFirst()
                .orElse(null);
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(
                new Group(null, name, "desc " + name, parentId, NOW));
    }

    private User saveUser(String email, UserStatus status, Long groupId) {
        return saveUser(email, status, groupId, null);
    }

    private User saveUser(String email, UserStatus status, Long groupId, Instant lastAccessAt) {
        return userRepository.save(new User(
                null,
                email,
                "Test",
                "User",
                status,
                groupId,
                NOW,
                status == UserStatus.APPROVED || status == UserStatus.DISABLED ? NOW : null,
                lastAccessAt));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'users-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'users-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'users-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
