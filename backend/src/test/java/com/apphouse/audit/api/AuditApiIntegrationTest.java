package com.apphouse.audit.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.apphouse.audit.domain.model.AccessLogEntry;
import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.model.AuditLogEntry;
import com.apphouse.audit.domain.model.AuditLogPage;
import com.apphouse.audit.domain.model.AuditLogQuery;
import com.apphouse.audit.domain.port.out.AccessLogRepository;
import com.apphouse.audit.domain.port.out.AuditLogRepository;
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
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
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

@SpringBootTest(properties = "app.initial-admin-email=audit-init-admin@test.local")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class AuditApiIntegrationTest extends PostgresTestSupport {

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
    private AccessLogRepository accessLogRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private Group root;
    private Group scope;
    private Group child;
    private Group grandChild;
    private Group outside;
    private User scopeAdmin;
    private User scopeReader;
    private User outsideAdmin;
    private User rootAdmin;
    private User noAccess;
    private User noRole;
    private User pending;
    private User noGroupAdmin;
    private User userScope;
    private User userChild;
    private User userGrandChild;
    private User userOutside;
    private User userNoGroup;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanTestData();
        root = groupRepository.findRoot().orElseThrow();
        scope = saveGroup("auditapi-scope", root.id());
        child = saveGroup("auditapi-child", scope.id());
        grandChild = saveGroup("auditapi-grandchild", child.id());
        outside = saveGroup("auditapi-outside", root.id());

        scopeAdmin = saveUser("auditapi-scope-admin@example.com", UserStatus.APPROVED,
                scope.id());
        assignRole(scopeAdmin, "access-logs", ModuleRole.ADMIN);
        assignRole(scopeAdmin, "users", ModuleRole.ADMIN);
        assignRole(scopeAdmin, "groups", ModuleRole.ADMIN);
        assignRole(scopeAdmin, "modules", ModuleRole.ADMIN);

        scopeReader = saveUser("auditapi-scope-reader@example.com", UserStatus.APPROVED,
                scope.id());
        assignRole(scopeReader, "access-logs", ModuleRole.READER);

        outsideAdmin = saveUser("auditapi-outside-admin@example.com", UserStatus.APPROVED,
                outside.id());
        assignRole(outsideAdmin, "access-logs", ModuleRole.ADMIN);

        rootAdmin = saveUser("auditapi-root-admin@example.com", UserStatus.APPROVED, root.id());
        assignRole(rootAdmin, "access-logs", ModuleRole.ADMIN);
        assignRole(rootAdmin, "users", ModuleRole.ADMIN);
        assignRole(rootAdmin, "groups", ModuleRole.ADMIN);
        assignRole(rootAdmin, "modules", ModuleRole.ADMIN);

        noAccess = saveUser("auditapi-no-access@example.com", UserStatus.APPROVED, scope.id());
        assignRole(noAccess, "access-logs", ModuleRole.NO_ACCESS);

        noRole = saveUser("auditapi-no-role@example.com", UserStatus.APPROVED, scope.id());

        pending = saveUser("auditapi-pending@example.com", UserStatus.PENDING, scope.id());
        assignRole(pending, "access-logs", ModuleRole.ADMIN);

        noGroupAdmin = saveUser("auditapi-no-group@example.com", UserStatus.APPROVED, null);
        assignRole(noGroupAdmin, "access-logs", ModuleRole.ADMIN);

        userScope = saveUser("auditapi-user-scope@example.com", UserStatus.APPROVED, scope.id());
        userChild = saveUser("auditapi-user-child@example.com", UserStatus.APPROVED, child.id());
        userGrandChild = saveUser("auditapi-user-grandchild@example.com", UserStatus.APPROVED,
                grandChild.id());
        userOutside = saveUser("auditapi-user-outside@example.com", UserStatus.APPROVED,
                outside.id());
        userNoGroup = saveUser("auditapi-user-no-group@example.com", UserStatus.APPROVED, null);
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void bothEndpointsReturn401WithoutSession() throws Exception {
        mockMvc.perform(get("/api/v1/access-logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.path").value("/api/v1/access-logs"));

        mockMvc.perform(get("/api/v1/audit-logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.path").value("/api/v1/audit-logs"));
    }

    @Test
    void accessLogsEnforceRolesAndSubtreeVisibilityIncludingRootOnlyRows() throws Exception {
        saveAccess(userScope, AccessLogType.LOGIN_OK, NOW.plusSeconds(1), "203.0.113.1", "UA/1");
        saveAccess(userChild, AccessLogType.LOGIN_OK, NOW.plusSeconds(2), "203.0.113.2", "UA/2");
        saveAccess(userGrandChild, AccessLogType.LOGIN_OK, NOW.plusSeconds(3),
                "203.0.113.3", "UA/3");
        saveAccess(userOutside, AccessLogType.LOGIN_OK, NOW.plusSeconds(4),
                "203.0.113.4", "UA/4");
        saveAccess(userNoGroup, AccessLogType.LOGIN_OK, NOW.plusSeconds(5),
                "203.0.113.5", "UA/5");
        accessLogRepository.save(new AccessLogEntry(
                null, null, "auditapi-unknown@example.com", AccessLogType.LOGIN_DENIED_DOMAIN,
                NOW.plusSeconds(6), "203.0.113.6", "UA/6"));

        MvcResult scoped = mockMvc.perform(
                        get("/api/v1/access-logs").with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andReturn();
        List<String> scopedEmails = JsonPath.read(
                scoped.getResponse().getContentAsString(), "$.content[*].email");
        assertThat(scopedEmails)
                .containsExactly(userGrandChild.email(), userChild.email(), userScope.email());

        mockMvc.perform(get("/api/v1/access-logs").with(user(scopeReader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(get("/api/v1/access-logs").with(user(outsideAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(userOutside.email()));

        mockMvc.perform(get("/api/v1/access-logs").with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(6));

        mockMvc.perform(get("/api/v1/access-logs")
                        .param("userId", String.valueOf(userScope.id()))
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").isNumber())
                .andExpect(jsonPath("$.content[0].userId").value(userScope.id()))
                .andExpect(jsonPath("$.content[0].email").value(userScope.email()))
                .andExpect(jsonPath("$.content[0].type").value("LOGIN_OK"))
                .andExpect(jsonPath("$.content[0].occurredAt").exists())
                .andExpect(jsonPath("$.content[0].ip").value("203.0.113.1"))
                .andExpect(jsonPath("$.content[0].userAgent").value("UA/1"));

        expectNotFound("/api/v1/access-logs", noAccess.email());
        expectNotFound("/api/v1/access-logs", noRole.email());
        expectNotFound("/api/v1/access-logs", noGroupAdmin.email());

        mockMvc.perform(get("/api/v1/access-logs").with(user(pending.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void auditLogsEnforceRolesAndSubtreeVisibilityIncludingNullGroupRows() throws Exception {
        AuditLogEntry scoped = saveAudit(scopeAdmin.id(), AuditActions.GROUP_CREATED, scope.id(),
                NOW.plusSeconds(1));
        saveAudit(scopeAdmin.id(), AuditActions.GROUP_UPDATED, child.id(), NOW.plusSeconds(2));
        saveAudit(scopeAdmin.id(), AuditActions.GROUP_MOVED, grandChild.id(), NOW.plusSeconds(3));
        saveAudit(outsideAdmin.id(), AuditActions.GROUP_DELETED, outside.id(), NOW.plusSeconds(4));
        saveAudit(rootAdmin.id(), AuditActions.MODULE_UPDATED, null, NOW.plusSeconds(5));

        mockMvc.perform(get("/api/v1/audit-logs").with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].action").value(AuditActions.GROUP_MOVED));

        mockMvc.perform(get("/api/v1/audit-logs").with(user(scopeReader.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(get("/api/v1/audit-logs").with(user(outsideAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].action").value(AuditActions.GROUP_DELETED));

        mockMvc.perform(get("/api/v1/audit-logs").with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5));

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("action", AuditActions.GROUP_CREATED)
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(scoped.id()))
                .andExpect(jsonPath("$.content[0].actorId").value(scopeAdmin.id()))
                .andExpect(jsonPath("$.content[0].entityType").value(AuditEntityTypes.GROUP))
                .andExpect(jsonPath("$.content[0].entityId").value(scopeAdmin.id()))
                .andExpect(jsonPath("$.content[0].groupId").value(scope.id()))
                .andExpect(jsonPath("$.content[0].occurredAt").exists());

        expectNotFound("/api/v1/audit-logs", noAccess.email());
        expectNotFound("/api/v1/audit-logs", noRole.email());
        expectNotFound("/api/v1/audit-logs", noGroupAdmin.email());

        mockMvc.perform(get("/api/v1/audit-logs").with(user(pending.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void inactiveAccessLogsModuleMakesBothEndpointsReturn404() throws Exception {
        Module module = moduleRepository.findByCode("access-logs").orElseThrow();
        int originalVersion = module.version();
        moduleRepository.save(module.withDetails(
                module.name(), module.description(), false, module.version()));
        try {
            expectNotFound("/api/v1/access-logs", scopeAdmin.email());
            expectNotFound("/api/v1/audit-logs", scopeAdmin.email());
        } finally {
            jdbcTemplate.update(
                    "UPDATE app_module SET active = TRUE, version = ? WHERE code = ?",
                    originalVersion, "access-logs");
        }
    }

    @Test
    void accessLogsSupportFiltersOrderingPaginationAndValidations() throws Exception {
        AccessLogEntry e1 = saveAccess(userScope, AccessLogType.LOGIN_OK, NOW,
                "203.0.113.1", "UA/1");
        AccessLogEntry e2 = saveAccess(userChild, AccessLogType.LOGOUT, NOW.plusSeconds(10),
                "203.0.113.2", "UA/2");
        AccessLogEntry e3 = saveAccess(userChild, AccessLogType.LOGIN_OK, NOW.plusSeconds(10),
                "203.0.113.3", "UA/3");
        AccessLogEntry e4 = saveAccess(userScope, AccessLogType.LOGIN_FAILED, NOW.plusSeconds(20),
                "203.0.113.4", "UA/4");
        saveAccess(userOutside, AccessLogType.LOGIN_OK, NOW.plusSeconds(30),
                "203.0.113.5", "UA/5");

        mockMvc.perform(get("/api/v1/access-logs").with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].id").value(e4.id()))
                .andExpect(jsonPath("$.content[1].id").value(e3.id()))
                .andExpect(jsonPath("$.content[2].id").value(e2.id()))
                .andExpect(jsonPath("$.content[3].id").value(e1.id()));

        mockMvc.perform(get("/api/v1/access-logs")
                        .param("userId", String.valueOf(userChild.id()))
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(e3.id()))
                .andExpect(jsonPath("$.content[1].id").value(e2.id()));

        mockMvc.perform(get("/api/v1/access-logs")
                        .param("type", "LOGIN_OK")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(e3.id()))
                .andExpect(jsonPath("$.content[1].id").value(e1.id()));

        mockMvc.perform(get("/api/v1/access-logs")
                        .param("from", NOW.plusSeconds(10).toString())
                        .param("to", NOW.plusSeconds(10).toString())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(e3.id()))
                .andExpect(jsonPath("$.content[1].id").value(e2.id()));

        mockMvc.perform(get("/api/v1/access-logs")
                        .param("page", "0")
                        .param("size", "2")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].id").value(e4.id()))
                .andExpect(jsonPath("$.content[1].id").value(e3.id()));

        mockMvc.perform(get("/api/v1/access-logs")
                        .param("page", "1")
                        .param("size", "2")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.content[0].id").value(e2.id()))
                .andExpect(jsonPath("$.content[1].id").value(e1.id()));

        mockMvc.perform(get("/api/v1/access-logs")
                        .param("type", "UNKNOWN")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].field")
                        .value(org.hamcrest.Matchers.everyItem(
                                org.hamcrest.Matchers.containsString("type"))));

        mockMvc.perform(get("/api/v1/access-logs")
                        .param("from", NOW.plusSeconds(20).toString())
                        .param("to", NOW.toString())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        expectValidation("/api/v1/access-logs", "page", "-1", scopeAdmin.email());
        expectValidation("/api/v1/access-logs", "size", "0", scopeAdmin.email());
        expectValidation("/api/v1/access-logs", "size", "101", scopeAdmin.email());

        mockMvc.perform(get("/api/v1/access-logs")
                        .param("from", "not-a-date")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void auditLogsSupportFiltersOrderingPaginationAndValidations() throws Exception {
        AuditLogEntry a1 = saveAudit(rootAdmin.id(), AuditActions.USER_UPDATED, scope.id(), NOW);
        AuditLogEntry a2 = saveAudit(scopeAdmin.id(), AuditActions.GROUP_UPDATED, child.id(),
                NOW.plusSeconds(10));
        AuditLogEntry a3 = saveAudit(scopeAdmin.id(), AuditActions.USER_UPDATED, scope.id(),
                NOW.plusSeconds(10));
        AuditLogEntry a4 = saveAudit(rootAdmin.id(), AuditActions.GROUP_CREATED, grandChild.id(),
                NOW.plusSeconds(20));
        saveAudit(rootAdmin.id(), AuditActions.MODULE_UPDATED, outside.id(), NOW.plusSeconds(30));

        mockMvc.perform(get("/api/v1/audit-logs").with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].id").value(a4.id()))
                .andExpect(jsonPath("$.content[1].id").value(a3.id()))
                .andExpect(jsonPath("$.content[2].id").value(a2.id()))
                .andExpect(jsonPath("$.content[3].id").value(a1.id()));

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("userId", String.valueOf(scopeAdmin.id()))
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(a3.id()))
                .andExpect(jsonPath("$.content[1].id").value(a2.id()));

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("action", AuditActions.USER_UPDATED)
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(a3.id()))
                .andExpect(jsonPath("$.content[1].id").value(a1.id()));

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("from", NOW.plusSeconds(10).toString())
                        .param("to", NOW.plusSeconds(10).toString())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(a3.id()))
                .andExpect(jsonPath("$.content[1].id").value(a2.id()));

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("page", "0")
                        .param("size", "2")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].id").value(a4.id()))
                .andExpect(jsonPath("$.content[1].id").value(a3.id()));

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("page", "1")
                        .param("size", "2")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.content[0].id").value(a2.id()))
                .andExpect(jsonPath("$.content[1].id").value(a1.id()));

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("action", "lowercase_action")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field")
                        .value(org.hamcrest.Matchers.containsString("action")));

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("from", NOW.plusSeconds(20).toString())
                        .param("to", NOW.toString())
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        expectValidation("/api/v1/audit-logs", "page", "-1", scopeAdmin.email());
        expectValidation("/api/v1/audit-logs", "size", "0", scopeAdmin.email());
        expectValidation("/api/v1/audit-logs", "size", "101", scopeAdmin.email());

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("from", "not-a-date")
                        .with(user(scopeAdmin.email())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void logoutRecordsLogoutAccessEvent() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                        .with(user(scopeReader.email()))
                        .with(csrf())
                        .header("User-Agent", "AuditApiLogout/1.0")
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.20");
                            return request;
                        }))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/access-logs")
                        .param("type", "LOGOUT")
                        .with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(scopeReader.email()))
                .andExpect(jsonPath("$.content[0].userId").value(scopeReader.id()))
                .andExpect(jsonPath("$.content[0].type").value("LOGOUT"))
                .andExpect(jsonPath("$.content[0].ip").value("198.51.100.20"))
                .andExpect(jsonPath("$.content[0].userAgent").value("AuditApiLogout/1.0"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void administrativeActionsAreRecordedInAuditLogWithActorAndValues() throws Exception {
        User pendingApprove = saveUser("auditapi-target-approve@example.com",
                UserStatus.PENDING, null);
        User pendingReject = saveUser("auditapi-target-reject@example.com",
                UserStatus.PENDING, null);
        User rejectedReopen = saveUser("auditapi-target-reopen@example.com",
                UserStatus.REJECTED, null);
        User toToggle = saveUser("auditapi-target-toggle@example.com",
                UserStatus.APPROVED, scope.id());
        User toEdit = saveUser("auditapi-target-edit@example.com",
                UserStatus.APPROVED, scope.id());
        User toMove = saveUser("auditapi-target-move@example.com",
                UserStatus.APPROVED, scope.id());
        User toRole = saveUser("auditapi-target-role@example.com",
                UserStatus.APPROVED, scope.id());
        Group toDelete = saveGroup("auditapi-delete", scope.id());
        Module customModule = moduleRepository.save(new Module(
                null, "auditapi-module", "Audit API module", "desc", true));

        mockMvc.perform(post("/api/v1/users/" + pendingApprove.id() + "/approve")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + child.id()
                                + ",\"modules\":{\"users\":\"READER\"}}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/users/" + pendingReject.id() + "/reject")
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/users/" + rejectedReopen.id() + "/reopen")
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/users/" + toToggle.id() + "/disable")
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/users/" + toToggle.id() + "/enable")
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/users/" + toEdit.id())
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Edited\",\"version\":0}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/users/" + toMove.id() + "/group")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":" + child.id() + ",\"version\":0}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/users/" + toRole.id() + "/modules/users/role")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"READER\"}"))
                .andExpect(status().isOk());

        MvcResult createdGroup = mockMvc.perform(post("/api/v1/groups")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"auditapi-created\",\"description\":\"created\","
                                + "\"parentId\":" + scope.id() + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long createdGroupId = ((Number) JsonPath.read(
                createdGroup.getResponse().getContentAsString(), "$.id")).longValue();
        mockMvc.perform(put("/api/v1/groups/" + createdGroupId)
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"auditapi-updated\",\"description\":\"updated\","
                                + "\"version\":0}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/groups/" + createdGroupId + "/parent")
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + child.id() + ",\"version\":1}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/groups/" + toDelete.id())
                        .with(user(rootAdmin.email()))
                        .with(csrf()))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/api/v1/modules/" + customModule.code())
                        .with(user(rootAdmin.email()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated module\",\"description\":\"updated\","
                                + "\"active\":true,\"version\":0}"))
                .andExpect(status().isOk());

        Set<Long> scopeIds = groupRepository.findSubtreeIncludingSelf(root.id()).stream()
                .map(Group::id)
                .collect(Collectors.toSet());
        AuditLogPage page = auditLogRepository.findVisible(
                new AuditLogQuery(null, null, null, null), scopeIds, true, 0, 100);
        assertThat(page.totalElements()).isEqualTo(13);
        Map<String, AuditLogEntry> byAction = page.content().stream()
                .collect(Collectors.toMap(
                        AuditLogEntry::action, Function.identity(), (first, second) -> second));
        assertThat(byAction.keySet()).containsExactlyInAnyOrder(
                AuditActions.USER_APPROVED,
                AuditActions.USER_REJECTED,
                AuditActions.USER_REOPENED,
                AuditActions.USER_DISABLED,
                AuditActions.USER_ENABLED,
                AuditActions.USER_UPDATED,
                AuditActions.USER_GROUP_CHANGED,
                AuditActions.USER_ROLE_CHANGED,
                AuditActions.GROUP_CREATED,
                AuditActions.GROUP_UPDATED,
                AuditActions.GROUP_MOVED,
                AuditActions.GROUP_DELETED,
                AuditActions.MODULE_UPDATED);
        assertThat(page.content())
                .allSatisfy(entry -> assertThat(entry.actorId()).isEqualTo(rootAdmin.id()));

        AuditLogEntry approved = byAction.get(AuditActions.USER_APPROVED);
        assertThat(approved.entityType()).isEqualTo(AuditEntityTypes.USER);
        assertThat(approved.entityId()).isEqualTo(pendingApprove.id());
        assertThat(approved.groupId()).isEqualTo(child.id());
        assertThat(approved.previousValue()).containsEntry("status", "PENDING");
        assertThat(approved.newValue())
                .containsEntry("status", "APPROVED")
                .containsKey("groupId")
                .containsKey("roles");
        assertThat(((Number) approved.newValue().get("groupId")).longValue())
                .isEqualTo(child.id());
        Map<String, Object> approvedRoles =
                (Map<String, Object>) approved.newValue().get("roles");
        assertThat(approvedRoles).containsEntry("users", "READER");

        assertThat(byAction.get(AuditActions.USER_REJECTED).groupId()).isNull();
        assertThat(byAction.get(AuditActions.USER_REOPENED).groupId()).isNull();
        assertThat(byAction.get(AuditActions.USER_DISABLED).groupId()).isEqualTo(scope.id());
        assertThat(byAction.get(AuditActions.USER_ENABLED).groupId()).isEqualTo(scope.id());

        AuditLogEntry updated = byAction.get(AuditActions.USER_UPDATED);
        assertThat(updated.previousValue()).containsEntry("firstName", "Audit");
        assertThat(updated.newValue()).containsEntry("firstName", "Edited");

        AuditLogEntry moved = byAction.get(AuditActions.USER_GROUP_CHANGED);
        assertThat(moved.groupId()).isEqualTo(child.id());
        assertThat(((Number) moved.previousValue().get("groupId")).longValue())
                .isEqualTo(scope.id());
        assertThat(((Number) moved.newValue().get("groupId")).longValue())
                .isEqualTo(child.id());

        AuditLogEntry role = byAction.get(AuditActions.USER_ROLE_CHANGED);
        assertThat(role.previousValue()).containsEntry("role", "NO_ACCESS");
        assertThat(role.newValue())
                .containsEntry("moduleCode", "users")
                .containsEntry("role", "READER");

        AuditLogEntry created = byAction.get(AuditActions.GROUP_CREATED);
        assertThat(created.entityType()).isEqualTo(AuditEntityTypes.GROUP);
        assertThat(created.entityId()).isEqualTo(createdGroupId);
        assertThat(created.groupId()).isEqualTo(scope.id());
        assertThat(created.previousValue()).isNull();
        assertThat(created.newValue())
                .containsEntry("name", "auditapi-created")
                .containsEntry("description", "created")
                .containsKey("parentId");

        AuditLogEntry updatedGroup = byAction.get(AuditActions.GROUP_UPDATED);
        assertThat(updatedGroup.previousValue()).containsEntry("name", "auditapi-created");
        assertThat(updatedGroup.newValue()).containsEntry("name", "auditapi-updated");

        AuditLogEntry movedGroup = byAction.get(AuditActions.GROUP_MOVED);
        assertThat(movedGroup.groupId()).isEqualTo(child.id());
        assertThat(((Number) movedGroup.previousValue().get("parentId")).longValue())
                .isEqualTo(scope.id());
        assertThat(((Number) movedGroup.newValue().get("parentId")).longValue())
                .isEqualTo(child.id());

        AuditLogEntry deletedGroup = byAction.get(AuditActions.GROUP_DELETED);
        assertThat(deletedGroup.entityId()).isEqualTo(toDelete.id());
        assertThat(deletedGroup.groupId()).isEqualTo(scope.id());
        assertThat(deletedGroup.previousValue()).containsEntry("name", "auditapi-delete");
        assertThat(deletedGroup.newValue()).isNull();

        AuditLogEntry updatedModule = byAction.get(AuditActions.MODULE_UPDATED);
        assertThat(updatedModule.entityType()).isEqualTo(AuditEntityTypes.MODULE);
        assertThat(updatedModule.entityId()).isEqualTo(customModule.id());
        assertThat(updatedModule.groupId()).isNull();
        assertThat(updatedModule.previousValue()).containsEntry("name", "Audit API module");
        assertThat(updatedModule.newValue()).containsEntry("name", "Updated module");

        mockMvc.perform(get("/api/v1/audit-logs").with(user(rootAdmin.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(13));
    }

    @Test
    void openApiInLocalProfileDocumentsAuditEndpointsParametersAndSchemas() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.security[0].sessionCookie")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.parameters"
                        + "[?(@.name == 'userId')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.parameters"
                        + "[?(@.name == 'type')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.parameters"
                        + "[?(@.name == 'from')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.parameters"
                        + "[?(@.name == 'to')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.parameters"
                        + "[?(@.name == 'page')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/access-logs'].get.parameters"
                        + "[?(@.name == 'size')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.security[0].sessionCookie")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.parameters"
                        + "[?(@.name == 'userId')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.parameters"
                        + "[?(@.name == 'action')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.parameters"
                        + "[?(@.name == 'from')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.parameters"
                        + "[?(@.name == 'to')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.parameters"
                        + "[?(@.name == 'page')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/audit-logs'].get.parameters"
                        + "[?(@.name == 'size')]").isNotEmpty())
                .andExpect(jsonPath("$.components.schemas.AccessLogResponse").exists())
                .andExpect(jsonPath("$.components.schemas.AccessLogPageResponse").exists())
                .andExpect(jsonPath("$.components.schemas.AuditLogResponse").exists())
                .andExpect(jsonPath("$.components.schemas.AuditLogPageResponse").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse").exists());
    }

    private void expectNotFound(String path, String email) throws Exception {
        mockMvc.perform(get(path).with(user(email)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Recurso no encontrado"))
                .andExpect(jsonPath("$.path").value(path));
    }

    private void expectValidation(String path, String param, String value, String email)
            throws Exception {
        mockMvc.perform(get(path).param(param, value).with(user(email)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field")
                        .value(org.hamcrest.Matchers.containsString(param)));
    }

    private AccessLogEntry saveAccess(User user, AccessLogType type, Instant at, String ip,
            String userAgent) {
        return accessLogRepository.save(new AccessLogEntry(
                null, user == null ? null : user.id(), user == null ? null : user.email(),
                type, at, ip, userAgent));
    }

    private AuditLogEntry saveAudit(Long actorId, String action, Long groupId, Instant at) {
        return auditLogRepository.save(new AuditEvent(
                actorId,
                action,
                AuditEntityTypes.GROUP,
                actorId,
                groupId,
                null,
                null,
                at));
    }

    private Group saveGroup(String name, Long parentId) {
        return groupRepository.save(new Group(null, name, "desc " + name, parentId, NOW));
    }

    private User saveUser(String email, UserStatus status, Long groupId) {
        return userRepository.save(new User(
                null,
                email,
                "Audit",
                "Api",
                status,
                groupId,
                NOW,
                status == UserStatus.APPROVED ? NOW : null,
                null));
    }

    private void assignRole(User user, String moduleCode, ModuleRole role) {
        Module module = moduleRepository.findByCode(moduleCode).orElseThrow();
        userModuleRoleRepository.save(new UserModuleRole(user.id(), module.id(), role));
    }

    private void cleanTestData() {
        jdbcTemplate.update("DELETE FROM audit_log");
        jdbcTemplate.update("DELETE FROM access_log");
        jdbcTemplate.update("DELETE FROM user_module_role WHERE user_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE 'auditapi-%')");
        jdbcTemplate.update("DELETE FROM app_user WHERE email LIKE 'auditapi-%'");
        jdbcTemplate.update("DELETE FROM app_module WHERE code LIKE 'auditapi-%'");
        int deleted;
        do {
            deleted = jdbcTemplate.update("DELETE FROM app_group WHERE name LIKE 'auditapi-%' "
                    + "AND NOT EXISTS (SELECT 1 FROM app_group child "
                    + "WHERE child.parent_id = app_group.id)");
        } while (deleted > 0);
    }
}
