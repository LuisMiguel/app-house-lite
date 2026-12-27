package com.apphouse.groups.api;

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

@SpringBootTest(properties = "app.initial-admin-email=groups-admin@test.local")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class GroupsApiIntegrationTest extends PostgresTestSupport {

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
    private User admin;
    private User reader;
    private User noAccess;
    private User noRole;
    private User pending;
    private User noGroupAdmin;
    private User outsideAdmin;
    private User rootAdmin;
    private User usersReader;
    private User usersAdmin;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("groups-it-scope", root.id());
        child = saveGroup("groups-it-child", scope.id());
        grandChild = saveGroup("groups-it-grandchild", child.id());
        outside = saveGroup("groups-it-outside", root.id());

        admin = saveUserWithRole(
                "groups-it-admin@example.com", UserStatus.APPROVED, scope.id(), ModuleRole.ADMIN);
        reader = saveUserWithRole(
                "groups-it-reader@example.com", UserStatus.APPROVED, scope.id(), ModuleRole.READER);
        noAccess = saveUserWithRole(
                "groups-it-noaccess@example.com", UserStatus.APPROVED, scope.id(),
                ModuleRole.NO_ACCESS);
        noRole = saveUser("groups-it-norole@example.com", UserStatus.APPROVED, scope.id());
        pending = saveUserWithRole(
                "groups-it-pending@example.com", UserStatus.PENDING, scope.id(), ModuleRole.ADMIN);
        noGroupAdmin = saveUserWithRole(
                "groups-it-nogroup@example.com", UserStatus.APPROVED, null, ModuleRole.ADMIN);
        outsideAdmin = saveUserWithRole(
                "groups-it-outside-admin@example.com", UserStatus.APPROVED, outside.id(),
                ModuleRole.ADMIN);
        rootAdmin = saveUserWithRole(
                "groups-it-root-admin@example.com", UserStatus.APPROVED, root.id(),
                ModuleRole.ADMIN);
        usersReader = saveUserWithModuleRole(
                "groups-it-users-reader@example.com", UserStatus.APPROVED, scope.id(),
                "users", ModuleRole.READER);
        usersAdmin = saveUserWithModuleRole(
                "groups-it-users-admin@example.com", UserStatus.APPROVED, scope.id(),
                "users", ModuleRole.ADMIN);
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void listWithoutSessionReturns401Uniform() throws Exception {
        mockMvc.perform(get("/api/v1/groups"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/groups"));
    }

    @Test
    void createGroupWithAdminReturns201AndPersistsGroup() throws Exception {
        mockMvc.perform(post("/api/v1/groups")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-created\",\"description\":\"desc\","
                                + "\"parentId\":" + scope.id() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("groups-it-created"))
                .andExpect(jsonPath("$.description").value("desc"))
                .andExpect(jsonPath("$.parentId").value(scope.id()))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.version").value(0));

        assertThat(groupRepository.findSubtreeIncludingSelf(scope.id()))
                .extracting(Group::name)
                .contains("groups-it-created");
    }

    @Test
    void createGroupRejectsDuplicateNameAndOutsideOrMissingParent() throws Exception {
        saveGroup("groups-it-duplicate", scope.id());

        mockMvc.perform(post("/api/v1/groups")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-duplicate\",\"parentId\":"
                                + scope.id() + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GROUP_NAME_DUPLICATED"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.path").value("/api/v1/groups"));

        mockMvc.perform(post("/api/v1/groups")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-outside-child\",\"parentId\":"
                                + outside.id() + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/groups")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-missing-parent\",\"parentId\":999999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void createGroupValidatesRequestBody() throws Exception {
        expectCreateValidation("{\"description\":\"x\",\"parentId\":" + scope.id() + "}",
                "name", "REQUIRED");
        expectCreateValidation("{\"name\":\" \",\"parentId\":" + scope.id() + "}",
                "name", "REQUIRED");
        expectCreateValidation("{\"name\":\"" + "x".repeat(121) + "\",\"parentId\":"
                + scope.id() + "}", "name", "SIZE");
        expectCreateValidation("{\"name\":\"Valid\",\"description\":\"" + "x".repeat(501)
                + "\",\"parentId\":" + scope.id() + "}", "description", "SIZE");
        expectCreateValidation("{\"name\":\"Valid\"}", "parentId", "REQUIRED");
    }

    @Test
    void createGroupEnforcesRoleAndSubtreeVisibility() throws Exception {
        expectCreateStatus(reader.email(), 403, "FORBIDDEN");
        expectCreateStatus(pending.email(), 401, "UNAUTHENTICATED");
        expectCreateStatus(noAccess.email(), 404, "RESOURCE_NOT_FOUND");
        expectCreateStatus(noRole.email(), 404, "RESOURCE_NOT_FOUND");
        expectCreateStatus(noGroupAdmin.email(), 404, "RESOURCE_NOT_FOUND");
    }

    @Test
    void createGroupWithoutCsrfReturns403CsrfTokenInvalidAndDoesNotPersist() throws Exception {
        mockMvc.perform(post("/api/v1/groups")
                        .with(user(admin.email()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-no-csrf\",\"parentId\":"
                                + scope.id() + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"))
                .andExpect(jsonPath("$.message").value("Token CSRF inválido"));

        assertThat(groupRepository.findSubtreeIncludingSelf(scope.id()))
                .extracting(Group::name)
                .doesNotContain("groups-it-no-csrf");
    }

    @Test
    void listGroupsReturnsVisibleSubtreeFlatSortedById() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/groups").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        List<String> names = JsonPath.read(
                result.getResponse().getContentAsString(), "$[*].name");
        assertThat(names).containsExactly(
                "groups-it-scope", "groups-it-child", "groups-it-grandchild");

        mockMvc.perform(get("/api/v1/groups").with(user(admin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void listGroupsScopesReaderToOwnSubtree() throws Exception {
        mockMvc.perform(get("/api/v1/groups").with(user(outsideAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("groups-it-outside"))
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/v1/groups").with(user(noAccess.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/groups").with(user(noRole.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/groups").with(user(noGroupAdmin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/groups").with(user(pending.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void treeReturnsNestedSubtreeWithoutOutsideGroups() throws Exception {
        mockMvc.perform(get("/api/v1/groups/tree").with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("groups-it-scope"))
                .andExpect(jsonPath("$[0].parentId").value(root.id()))
                .andExpect(jsonPath("$[0].children[0].name").value("groups-it-child"))
                .andExpect(jsonPath("$[0].children[0].children[0].name")
                        .value("groups-it-grandchild"))
                .andExpect(jsonPath("$[0].children[0].children[0].children").isEmpty())
                .andExpect(content().string(not(containsString("groups-it-outside"))));
    }

    @Test
    void treeAllowsUsersModuleReadersAndAdminsScopedToOwnSubtree() throws Exception {
        for (User actor : List.of(usersReader, usersAdmin)) {
            mockMvc.perform(get("/api/v1/groups/tree").with(user(actor.email())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].name").value("groups-it-scope"))
                    .andExpect(jsonPath("$[0].children[0].name").value("groups-it-child"))
                    .andExpect(jsonPath("$[0].children[0].children[0].name")
                            .value("groups-it-grandchild"))
                    .andExpect(content().string(not(containsString("groups-it-outside"))));
        }

        mockMvc.perform(get("/api/v1/groups/tree").with(user(noRole.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/groups/tree").with(user(noAccess.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/groups/tree").with(user(pending.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void usersModuleRoleDoesNotGrantGroupListOrMutations() throws Exception {
        mockMvc.perform(get("/api/v1/groups").with(user(usersAdmin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/groups")
                        .with(user(usersAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-users-denied\",\"parentId\":"
                                + scope.id() + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(put("/api/v1/groups/" + child.id())
                        .with(user(usersAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-users-renamed\",\"description\":\"x\","
                                + "\"version\":0}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(delete("/api/v1/groups/" + grandChild.id())
                        .with(user(usersAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(put("/api/v1/groups/" + grandChild.id() + "/parent")
                        .with(user(usersAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + scope.id() + ",\"version\":0}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        assertThat(groupRepository.findSubtreeIncludingSelf(scope.id()))
                .extracting(Group::name)
                .containsExactlyInAnyOrder(
                        "groups-it-scope", "groups-it-child", "groups-it-grandchild");
    }

    @Test
    void getGroupReturnsVisibleAndHidesOutsideOrMissingGroups() throws Exception {
        mockMvc.perform(get("/api/v1/groups/" + child.id()).with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(child.id()))
                .andExpect(jsonPath("$.name").value("groups-it-child"))
                .andExpect(jsonPath("$.description").value("desc groups-it-child"))
                .andExpect(jsonPath("$.parentId").value(scope.id()))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.version").value(0));

        mockMvc.perform(get("/api/v1/groups/" + outside.id()).with(user(admin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/groups/999999").with(user(admin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/groups/" + child.id()).with(user(noRole.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/groups/" + child.id()).with(user(pending.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void updateGroupRenamesKeepsSameNameAllowedAndIncrementsVersion() throws Exception {
        mockMvc.perform(put("/api/v1/groups/" + child.id())
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-child-renamed\",\"description\":\"updated\","
                                + "\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(child.id()))
                .andExpect(jsonPath("$.name").value("groups-it-child-renamed"))
                .andExpect(jsonPath("$.description").value("updated"))
                .andExpect(jsonPath("$.parentId").value(scope.id()))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/groups/" + child.id())
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-child-renamed\",\"description\":\"same name\","
                                + "\"version\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("same name"))
                .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void updateGroupRejectsDuplicateNameAtSibling() throws Exception {
        saveGroup("groups-it-sibling", scope.id());

        mockMvc.perform(put("/api/v1/groups/" + child.id())
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-sibling\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GROUP_NAME_DUPLICATED"));
    }

    @Test
    void updateGroupWithStaleVersionReturns409OptimisticLockConflict() throws Exception {
        mockMvc.perform(put("/api/v1/groups/" + child.id())
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-child-v1\",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/groups/" + child.id())
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-child-v2\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));
    }

    @Test
    void updateGroupValidatesRequestAndEnforcesRoleAndVisibility() throws Exception {
        expectUpdateValidation("{\"name\":\"Valid\",\"description\":\"Desc\"}",
                "version", "REQUIRED");
        expectUpdateValidation("{\"name\":\"Valid\",\"version\":-1}",
                "version", "SIZE");
        expectUpdateValidation("{\"name\":\" \",\"version\":0}",
                "name", "REQUIRED");
        expectUpdateValidation("{\"name\":\"" + "x".repeat(121) + "\",\"version\":0}",
                "name", "SIZE");
        expectUpdateValidation("{\"name\":\"Valid\",\"description\":\"" + "x".repeat(501)
                + "\",\"version\":0}", "description", "SIZE");

        mockMvc.perform(put("/api/v1/groups/" + child.id())
                        .with(user(reader.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-reader-change\",\"version\":0}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(put("/api/v1/groups/" + outside.id())
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-outside-change\",\"version\":0}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void deleteGroupRemovesEmptyLeafAndProtectsRootChildrenAndUsers() throws Exception {
        Group removable = saveGroup("groups-it-removable", scope.id());

        mockMvc.perform(delete("/api/v1/groups/" + removable.id())
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(groupRepository.findById(removable.id())).isEmpty();

        mockMvc.perform(delete("/api/v1/groups/" + root.id())
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GROUP_ROOT_PROTECTED"));

        mockMvc.perform(delete("/api/v1/groups/" + child.id())
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GROUP_HAS_CHILDREN"));

        Group withUser = saveGroup("groups-it-with-user", scope.id());
        saveUser("groups-it-member-of-delete@example.com", UserStatus.APPROVED, withUser.id());

        mockMvc.perform(delete("/api/v1/groups/" + withUser.id())
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GROUP_HAS_USERS"));

        mockMvc.perform(delete("/api/v1/groups/" + outside.id())
                        .with(user(admin.email()))
                        .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(delete("/api/v1/groups/" + grandChild.id())
                        .with(user(reader.email()))
                        .with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void moveGroupChangesParentAndAllowsSameParentWithNewVersion() throws Exception {
        Group movable = saveGroup("groups-it-movable", scope.id());

        mockMvc.perform(put("/api/v1/groups/" + movable.id() + "/parent")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + child.id() + ",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(movable.id()))
                .andExpect(jsonPath("$.parentId").value(child.id()))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/groups/" + movable.id() + "/parent")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + child.id() + ",\"version\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentId").value(child.id()))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void moveGroupRejectsRootCyclesOutOfScopeMissingDestinationAndDuplicate() throws Exception {
        mockMvc.perform(put("/api/v1/groups/" + root.id() + "/parent")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + scope.id() + ",\"version\":"
                                + root.version() + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GROUP_ROOT_PROTECTED"));

        mockMvc.perform(put("/api/v1/groups/" + scope.id() + "/parent")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + scope.id() + ",\"version\":"
                                + scope.version() + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GROUP_CYCLE"));

        mockMvc.perform(put("/api/v1/groups/" + scope.id() + "/parent")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + child.id() + ",\"version\":"
                                + scope.version() + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GROUP_CYCLE"));

        mockMvc.perform(put("/api/v1/groups/" + child.id() + "/parent")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":999999,\"version\":" + child.version() + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(put("/api/v1/groups/" + child.id() + "/parent")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + outside.id() + ",\"version\":"
                                + child.version() + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GROUP_MOVE_OUT_OF_SCOPE"));

        Group source = saveGroup("groups-it-move-duplicate", scope.id());
        saveGroup("groups-it-move-duplicate", child.id());

        mockMvc.perform(put("/api/v1/groups/" + source.id() + "/parent")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + child.id() + ",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GROUP_NAME_DUPLICATED"));
    }

    @Test
    void moveGroupWithStaleVersionValidatesAndEnforcesRoleAndVisibility() throws Exception {
        Group movable = saveGroup("groups-it-move-stale", scope.id());
        mockMvc.perform(put("/api/v1/groups/" + movable.id() + "/parent")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + child.id() + ",\"version\":0}"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/groups/" + movable.id() + "/parent")
                        .with(user(admin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + child.id() + ",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));

        expectMoveValidation("{\"version\":0}", "parentId", "REQUIRED");
        expectMoveValidation("{\"parentId\":" + scope.id() + "}", "version", "REQUIRED");
        expectMoveValidation("{\"parentId\":" + scope.id() + ",\"version\":-1}",
                "version", "SIZE");

        mockMvc.perform(put("/api/v1/groups/" + movable.id() + "/parent")
                        .with(user(reader.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + child.id() + ",\"version\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void listGroupUsersPaginatesDefaultsAndValidatesParameters() throws Exception {
        Group usersGroup = saveGroup("groups-it-users-group", scope.id());
        User memberOne = saveUser(
                "groups-it-member-1@example.com", UserStatus.APPROVED, usersGroup.id());
        User memberTwo = saveUser(
                "groups-it-member-2@example.com", UserStatus.PENDING, usersGroup.id());
        User memberThree = saveUser(
                "groups-it-member-3@example.com", UserStatus.APPROVED, usersGroup.id());

        mockMvc.perform(get("/api/v1/groups/" + usersGroup.id() + "/users")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].id").value(memberOne.id()))
                .andExpect(jsonPath("$.content[0].email")
                        .value("groups-it-member-1@example.com"))
                .andExpect(jsonPath("$.content[0].firstName").value("Test"))
                .andExpect(jsonPath("$.content[0].lastName").value("User"))
                .andExpect(jsonPath("$.content[0].status").value("APPROVED"));

        mockMvc.perform(get("/api/v1/groups/" + usersGroup.id() + "/users?page=0&size=2")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(memberOne.id()))
                .andExpect(jsonPath("$.content[1].id").value(memberTwo.id()));

        mockMvc.perform(get("/api/v1/groups/" + usersGroup.id() + "/users?page=1&size=2")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(memberThree.id()));

        mockMvc.perform(get("/api/v1/groups/" + usersGroup.id() + "/users?page=5&size=2")
                        .with(user(reader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/v1/groups/" + usersGroup.id() + "/users?page=-1")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field", containsString("page")))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("SIZE"));

        mockMvc.perform(get("/api/v1/groups/" + usersGroup.id() + "/users?size=0")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field", containsString("size")));

        mockMvc.perform(get("/api/v1/groups/" + usersGroup.id() + "/users?size=101")
                        .with(user(reader.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field", containsString("size")));

        mockMvc.perform(get("/api/v1/groups/" + outside.id() + "/users")
                        .with(user(admin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/groups/999999/users").with(user(admin.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/groups/" + usersGroup.id() + "/users")
                        .with(user(pending.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/groups/" + usersGroup.id() + "/users")
                        .with(user(noRole.email())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void openApiContractDocumentsGroupManagementOperations() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].post.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].post.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].post.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].post.security[0].sessionCookie")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].get.responses['403']")
                        .doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups'].get.security[0].sessionCookie")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/tree'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/tree'].get.responses['200']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/tree'].get.responses['401']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/tree'].get.responses['403']")
                        .doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/groups/tree'].get.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/tree'].get"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].get.responses['200']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].get.responses['401']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].get.responses['403']")
                        .doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].get.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].get"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].put.responses['200']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].put.responses['400']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].put.responses['401']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].put.responses['403']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].put.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].put.responses['409']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].put"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].delete.responses['204']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].delete.responses['401']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].delete.responses['403']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].delete.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].delete.responses['409']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}'].delete"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/parent'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/parent'].put"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/parent'].put"
                        + ".responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/parent'].put"
                        + ".responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/parent'].put"
                        + ".responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/parent'].put"
                        + ".responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/parent'].put"
                        + ".responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/parent'].put"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/users'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/users'].get"
                        + ".responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/users'].get"
                        + ".responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/users'].get"
                        + ".responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/users'].get"
                        + ".responses['403']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/users'].get"
                        + ".responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/groups/{id}/users'].get"
                        + ".security[0].sessionCookie").exists())
                .andExpect(jsonPath("$.components.schemas.GroupResponse").exists())
                .andExpect(jsonPath("$.components.schemas.GroupTreeNodeResponse").exists())
                .andExpect(jsonPath("$.components.schemas.GroupUserPageResponse").exists())
                .andExpect(jsonPath("$.components.schemas.GroupUserResponse").exists())
                .andExpect(jsonPath("$.components.schemas.CreateGroupRequest").exists())
                .andExpect(jsonPath("$.components.schemas.UpdateGroupRequest").exists())
                .andExpect(jsonPath("$.components.schemas.MoveGroupRequest").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse").exists());
    }

    private void expectValidation(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            String field, String fieldCode) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Error de validación"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field))
                .andExpect(jsonPath("$.fieldErrors[0].code").value(fieldCode));
    }

    private void expectCreateValidation(String body, String field, String fieldCode)
            throws Exception {
        expectValidation(post("/api/v1/groups")
                .with(user(admin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body), field, fieldCode);
    }

    private void expectUpdateValidation(String body, String field, String fieldCode)
            throws Exception {
        expectValidation(put("/api/v1/groups/" + child.id())
                .with(user(admin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body), field, fieldCode);
    }

    private void expectMoveValidation(String body, String field, String fieldCode)
            throws Exception {
        expectValidation(put("/api/v1/groups/" + child.id() + "/parent")
                .with(user(admin.email()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body), field, fieldCode);
    }

    private void expectCreateStatus(String email, int expectedStatus, String expectedCode)
            throws Exception {
        mockMvc.perform(post("/api/v1/groups")
                        .with(user(email))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"groups-it-denied-create\",\"parentId\":"
                                + scope.id() + "}"))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.code").value(expectedCode));
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(
                new Group(null, name, "desc " + name, parentId, NOW));
    }

    private User saveUserWithRole(
            String email, UserStatus status, Long groupId, ModuleRole role) {
        return saveUserWithModuleRole(email, status, groupId, "groups", role);
    }

    private User saveUserWithModuleRole(
            String email, UserStatus status, Long groupId, String moduleCode, ModuleRole role) {
        User user = saveUser(email, status, groupId);
        Module module = moduleRepository.findByCode(moduleCode).orElseThrow();
        userModuleRoleRepository.save(
                new UserModuleRole(user.id(), module.id(), role));
        return user;
    }

    private User saveUser(String email, UserStatus status, Long groupId) {
        return userRepository.save(new User(
                null,
                email,
                "Test",
                "User",
                status,
                groupId,
                NOW,
                status == UserStatus.APPROVED ? NOW : null,
                null));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'groups-it-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'groups-it-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'groups-it-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
