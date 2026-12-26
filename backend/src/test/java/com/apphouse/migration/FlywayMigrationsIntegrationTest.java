package com.apphouse.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.support.PostgresTestSupport;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

/**
 * Verifica las migraciones V5 (módulos de negocio), V6 (concesión idempotente de ADMIN) y V7
 * (tabla shedlock) sobre un esquema dedicado de PostgreSQL efímero con Flyway programático.
 */
class FlywayMigrationsIntegrationTest extends PostgresTestSupport {

    private static final String V5_SQL = readScript(
            "db/migration/V5__add_mailbox_and_mail_filters_modules.sql");
    private static final String V6_SQL = readScript(
            "db/migration/V6__grant_admin_roles_for_new_modules.sql");

    @Test
    void v5RegistersMailboxAndMailFiltersAsActiveBusinessModulesIdempotently() throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "4");
            try (Connection connection = connect(schema)) {
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM app_module "
                                + "WHERE code IN ('mailbox', 'mail-filters')"))
                        .isZero();
            }

            migrate(schema, "5");
            try (Connection connection = connect(schema)) {
                List<ModuleRow> rows = modules(connection);
                assertThat(rows).containsExactly(
                        new ModuleRow("mail-filters", "Mail filters",
                                "Módulo de filtros de correo", true),
                        new ModuleRow("mailbox", "Mailbox",
                                "Módulo de gestión de la cuenta de correo", true));

                execute(connection, V5_SQL);
                assertThat(modules(connection)).isEqualTo(rows);
                assertThat(count(connection, "SELECT COUNT(*) FROM app_module")).isEqualTo(6);
            }
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void v6GrantsAdminToApprovedUsersAdminOfUsersPreservesExistingRolesAndIsIdempotent()
            throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "5");
            long approvedAdmin;
            long approvedReader;
            long pendingAdmin;
            long rejectedAdmin;
            long disabledAdmin;
            long approvedWithoutAdminRole;
            long mailboxId;
            long mailFiltersId;
            long usersId;
            try (Connection connection = connect(schema)) {
                usersId = moduleId(connection, "users");
                mailboxId = moduleId(connection, "mailbox");
                mailFiltersId = moduleId(connection, "mail-filters");

                approvedAdmin = insertUser(connection, "approved-admin@example.com", "APPROVED");
                insertRole(connection, approvedAdmin, usersId, "ADMIN");
                insertRole(connection, approvedAdmin, mailboxId, "READER");

                approvedReader = insertUser(connection, "approved-reader@example.com", "APPROVED");
                insertRole(connection, approvedReader, usersId, "READER");

                pendingAdmin = insertUser(connection, "pending-admin@example.com", "PENDING");
                insertRole(connection, pendingAdmin, usersId, "ADMIN");

                rejectedAdmin = insertUser(connection, "rejected-admin@example.com", "REJECTED");
                insertRole(connection, rejectedAdmin, usersId, "ADMIN");

                disabledAdmin = insertUser(connection, "disabled-admin@example.com", "DISABLED");
                insertRole(connection, disabledAdmin, usersId, "ADMIN");

                approvedWithoutAdminRole =
                        insertUser(connection, "approved-no-role@example.com", "APPROVED");
            }

            migrate(schema, "6");
            try (Connection connection = connect(schema)) {
                assertRole(connection, approvedAdmin, mailboxId, "READER");
                assertRole(connection, approvedAdmin, mailFiltersId, "ADMIN");
                assertRole(connection, approvedReader, mailboxId, null);
                assertRole(connection, approvedReader, mailFiltersId, null);
                assertRole(connection, pendingAdmin, mailboxId, null);
                assertRole(connection, pendingAdmin, mailFiltersId, null);
                assertRole(connection, rejectedAdmin, mailboxId, null);
                assertRole(connection, rejectedAdmin, mailFiltersId, null);
                assertRole(connection, disabledAdmin, mailboxId, null);
                assertRole(connection, disabledAdmin, mailFiltersId, null);
                assertRole(connection, approvedWithoutAdminRole, mailboxId, null);
                assertRole(connection, approvedWithoutAdminRole, mailFiltersId, null);
                assertThat(newModuleRoleCount(connection, mailboxId, mailFiltersId)).isEqualTo(2);

                execute(connection, V6_SQL);

                assertRole(connection, approvedAdmin, mailboxId, "READER");
                assertRole(connection, approvedAdmin, mailFiltersId, "ADMIN");
                assertRole(connection, approvedReader, mailboxId, null);
                assertRole(connection, approvedReader, mailFiltersId, null);
                assertRole(connection, pendingAdmin, mailboxId, null);
                assertRole(connection, pendingAdmin, mailFiltersId, null);
                assertRole(connection, rejectedAdmin, mailboxId, null);
                assertRole(connection, rejectedAdmin, mailFiltersId, null);
                assertRole(connection, disabledAdmin, mailboxId, null);
                assertRole(connection, disabledAdmin, mailFiltersId, null);
                assertRole(connection, approvedWithoutAdminRole, mailboxId, null);
                assertRole(connection, approvedWithoutAdminRole, mailFiltersId, null);
                assertThat(newModuleRoleCount(connection, mailboxId, mailFiltersId)).isEqualTo(2);
            }
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void v7CreatesShedlockTableWithExpectedColumnsAndPrimaryKey() throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "7");
            try (Connection connection = connect(schema)) {
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM flyway_schema_history "
                                + "WHERE version = '7' AND success = TRUE"))
                        .isEqualTo(1);

                List<ColumnRow> columns = new ArrayList<>();
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT column_name, data_type, character_maximum_length, is_nullable "
                                + "FROM information_schema.columns "
                                + "WHERE table_schema = ? AND table_name = 'shedlock' "
                                + "ORDER BY ordinal_position")) {
                    statement.setString(1, schema);
                    try (ResultSet resultSet = statement.executeQuery()) {
                        while (resultSet.next()) {
                            columns.add(new ColumnRow(
                                    resultSet.getString("column_name"),
                                    resultSet.getString("data_type"),
                                    (Integer) resultSet.getObject("character_maximum_length"),
                                    resultSet.getString("is_nullable")));
                        }
                    }
                }

                assertThat(columns).containsExactly(
                        new ColumnRow("name", "character varying", 64, "NO"),
                        new ColumnRow("lock_until", "timestamp without time zone", null, "NO"),
                        new ColumnRow("locked_at", "timestamp without time zone", null, "NO"),
                        new ColumnRow("locked_by", "character varying", 255, "NO"));

                List<String> primaryKeyColumns = new ArrayList<>();
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT kcu.column_name "
                                + "FROM information_schema.table_constraints tc "
                                + "JOIN information_schema.key_column_usage kcu "
                                + "ON tc.constraint_name = kcu.constraint_name "
                                + "AND tc.table_schema = kcu.table_schema "
                                + "WHERE tc.table_schema = ? AND tc.table_name = 'shedlock' "
                                + "AND tc.constraint_type = 'PRIMARY KEY'")) {
                    statement.setString(1, schema);
                    try (ResultSet resultSet = statement.executeQuery()) {
                        while (resultSet.next()) {
                            primaryKeyColumns.add(resultSet.getString("column_name"));
                        }
                    }
                }
                assertThat(primaryKeyColumns).containsExactly("name");
            }
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void v10CreatesMailFilterTableWithJsonbChecksPartialUniqueIndexesAndForeignKey()
            throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "10");
            try (Connection connection = connect(schema)) {
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM flyway_schema_history "
                                + "WHERE version = '10' AND success = TRUE"))
                        .isEqualTo(1);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM information_schema.tables "
                                + "WHERE table_schema = current_schema() "
                                + "AND table_name = 'mail_filter'"))
                        .isEqualTo(1);
                assertThat(columnDataType(connection, "mail_filter", "criteria"))
                        .isEqualTo("jsonb");
                assertThat(columnDataType(connection, "mail_filter", "created_at"))
                        .isEqualTo("timestamp with time zone");

                assertThat(indexes(connection, "mail_filter")).contains(
                        "ux_mail_filter_account_name",
                        "ix_mail_filter_account_id",
                        "ix_mail_filter_account_active");
                assertThat(indexDefinition(connection, "ux_mail_filter_account_name"))
                        .containsIgnoringCase("unique")
                        .containsIgnoringCase("lower")
                        .containsIgnoringCase("deleted = false");
                assertThat(indexDefinition(connection, "ix_mail_filter_account_active"))
                        .containsIgnoringCase("active")
                        .containsIgnoringCase("deleted = false");

                long groupId = insertGroup(connection, "hist021-v10-group");
                long accountA = insertMailAccount(connection, "hist021-v10-acc-a", groupId);
                long accountB = insertMailAccount(connection, "hist021-v10-acc-b", groupId);

                long firstId = insertMailFilter(connection, accountA, "Factura Luz",
                        "{\"sender\":{\"mode\":\"CONTAINS\",\"value\":\"@iberdrola.es\"}}",
                        "EXAMPLE_LIGHT_INVOICE", 5);
                assertThat(firstId).isPositive();
                assertThatThrownBy(() -> insertMailFilter(connection, accountA, "factura luz",
                        "{}", "EXAMPLE_LIGHT_INVOICE", 5))
                        .isInstanceOf(SQLException.class);
                assertThat(insertMailFilter(connection, accountB, "FACTURA LUZ",
                        "{}", "EXAMPLE_LIGHT_INVOICE", 5)).isPositive();
                assertThat(insertMailFilter(connection, accountA, "Factura Agua",
                        "{\"sender\":{\"mode\":\"CONTAINS\",\"value\":\"@iberdrola.es\"}}",
                        "EXAMPLE_WATER_INVOICE", 1)).isPositive();

                execute(connection,
                        "UPDATE mail_filter SET deleted = TRUE WHERE id = " + firstId);
                assertThat(insertMailFilter(connection, accountA, "factura luz",
                        "{}", "EXAMPLE_LIGHT_INVOICE", 5)).isPositive();

                assertThatThrownBy(() -> insertMailFilter(connection, accountA,
                        "bad-periodicity", "{}", "EXAMPLE_LIGHT_INVOICE", 0))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilter(connection, accountA,
                        "bad-code-lower", "{}", "bad", 5))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilter(connection, accountA,
                        "bad-code-digit", "{}", "1ABC", 5))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilter(connection, accountA,
                        "bad-code-long", "{}", "A".repeat(65), 5))
                        .isInstanceOf(SQLException.class);
                assertThat(insertMailFilter(connection, accountA,
                        "valid-code", "{}", "A", 1)).isPositive();
                assertThatThrownBy(() -> insertMailFilter(connection, 999999L,
                        "orphan", "{}", "EXAMPLE_LIGHT_INVOICE", 5))
                        .isInstanceOf(SQLException.class);
            }
        } finally {
            dropSchema(schema);
        }
    }

    private static void migrate(String schema, String target) {
        Flyway.configure()
                .dataSource(postgres().getJdbcUrl(), postgres().getUsername(),
                        postgres().getPassword())
                .locations("classpath:db/migration")
                .schemas(schema)
                .defaultSchema(schema)
                .createSchemas(true)
                .target(target)
                .load()
                .migrate();
    }

    private static Connection connect(String schema) throws SQLException {
        Connection connection = DriverManager.getConnection(
                postgres().getJdbcUrl(), postgres().getUsername(), postgres().getPassword());
        connection.setAutoCommit(true);
        execute(connection, "SET search_path TO " + schema);
        return connection;
    }

    private static String newSchema() {
        return "hist018_" + UUID.randomUUID().toString().replace("-", "");
    }

    private static void dropSchema(String schema) {
        try (Connection connection = DriverManager.getConnection(
                        postgres().getJdbcUrl(), postgres().getUsername(),
                        postgres().getPassword());
                Statement statement = connection.createStatement()) {
            statement.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        } catch (SQLException ex) {
            throw new IllegalStateException("Could not drop test schema " + schema, ex);
        }
    }

    private static void assertRole(
            Connection connection, long userId, long moduleId, String expectedRole)
            throws SQLException {
        assertThat(findRole(connection, userId, moduleId)).isEqualTo(expectedRole);
    }

    private static String findRole(Connection connection, long userId, long moduleId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT role FROM user_module_role WHERE user_id = ? AND module_id = ?")) {
            statement.setLong(1, userId);
            statement.setLong(2, moduleId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getString(1) : null;
            }
        }
    }

    private static int newModuleRoleCount(
            Connection connection, long mailboxId, long mailFiltersId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM user_module_role WHERE module_id IN (?, ?)")) {
            statement.setLong(1, mailboxId);
            statement.setLong(2, mailFiltersId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private static long moduleId(Connection connection, String code) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM app_module WHERE code = ?")) {
            statement.setString(1, code);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new IllegalStateException("Module not found: " + code);
                }
                return resultSet.getLong(1);
            }
        }
    }

    private static List<ModuleRow> modules(Connection connection) throws SQLException {
        List<ModuleRow> rows = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery(
                        "SELECT code, name, description, active FROM app_module "
                                + "WHERE code IN ('mailbox', 'mail-filters') ORDER BY code")) {
            while (resultSet.next()) {
                rows.add(new ModuleRow(
                        resultSet.getString("code"),
                        resultSet.getString("name"),
                        resultSet.getString("description"),
                        resultSet.getBoolean("active")));
            }
        }
        return rows;
    }

    private static long insertUser(Connection connection, String email, String status)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO app_user (email, first_name, last_name, status) "
                        + "VALUES (?, 'Test', 'User', ?) RETURNING id")) {
            statement.setString(1, email);
            statement.setString(2, status);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private static void insertRole(
            Connection connection, long userId, long moduleId, String role) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO user_module_role (user_id, module_id, role) VALUES (?, ?, ?)")) {
            statement.setLong(1, userId);
            statement.setLong(2, moduleId);
            statement.setString(3, role);
            statement.executeUpdate();
        }
    }

    private static String columnDataType(
            Connection connection, String table, String column) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT data_type FROM information_schema.columns "
                        + "WHERE table_schema = current_schema() "
                        + "AND table_name = ? AND column_name = ?")) {
            statement.setString(1, table);
            statement.setString(2, column);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new IllegalStateException("Column not found: " + table + "." + column);
                }
                return resultSet.getString(1);
            }
        }
    }

    private static List<String> indexes(Connection connection, String table)
            throws SQLException {
        List<String> names = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT indexname FROM pg_indexes "
                        + "WHERE schemaname = current_schema() AND tablename = ?")) {
            statement.setString(1, table);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    names.add(resultSet.getString(1));
                }
            }
        }
        return names;
    }

    private static String indexDefinition(Connection connection, String indexName)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT indexdef FROM pg_indexes "
                        + "WHERE schemaname = current_schema() AND indexname = ?")) {
            statement.setString(1, indexName);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new IllegalStateException("Index not found: " + indexName);
                }
                return resultSet.getString(1);
            }
        }
    }

    private static long insertGroup(Connection connection, String name) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO app_group (name, description, parent_id) "
                        + "SELECT ?, ?, id FROM app_group WHERE parent_id IS NULL "
                        + "RETURNING id")) {
            statement.setString(1, name);
            statement.setString(2, "desc " + name);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private static long insertMailAccount(
            Connection connection, String name, long groupId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO mail_account (name, group_id, status) "
                        + "VALUES (?, ?, 'PENDING_AUTH') RETURNING id")) {
            statement.setString(1, name);
            statement.setLong(2, groupId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private static long insertMailFilter(
            Connection connection,
            long accountId,
            String name,
            String criteriaJson,
            String processorCode,
            int periodicityMinutes) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO mail_filter "
                        + "(account_id, name, criteria, processor_code, periodicity_minutes) "
                        + "VALUES (?, ?, CAST(? AS jsonb), ?, ?) RETURNING id")) {
            statement.setLong(1, accountId);
            statement.setString(2, name);
            statement.setString(3, criteriaJson);
            statement.setString(4, processorCode);
            statement.setInt(5, periodicityMinutes);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private static long count(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getLong(1);
        }
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static String readScript(String path) {
        try (InputStream input =
                FlywayMigrationsIntegrationTest.class.getClassLoader().getResourceAsStream(path)) {
            return new String(Objects.requireNonNull(input).readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private record ModuleRow(String code, String name, String description, boolean active) {
    }

    private record ColumnRow(String name, String type, Integer maxLength, String nullable) {
    }
}
