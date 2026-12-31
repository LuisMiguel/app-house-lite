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
import java.sql.Timestamp;
import java.time.Instant;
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
    private static final String V17_SQL = readScript(
            "db/migration/V17__add_invoices_module.sql");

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

    @Test
    void v11AddsErrorReasonAndStatusDownloadedAtIndexToMailAttachment() throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "11");
            try (Connection connection = connect(schema)) {
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM flyway_schema_history "
                                + "WHERE version = '11' AND success = TRUE"))
                        .isEqualTo(1);
                assertThat(columnDataType(connection, "mail_attachment", "error_reason"))
                        .isEqualTo("character varying");
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM information_schema.columns "
                                + "WHERE table_schema = current_schema() "
                                + "AND table_name = 'mail_attachment' "
                                + "AND column_name = 'error_reason' "
                                + "AND is_nullable = 'YES' "
                                + "AND character_maximum_length = 500"))
                        .isEqualTo(1);
                assertThat(indexes(connection, "mail_attachment")).contains(
                        "ix_mail_attachment_message_id",
                        "ix_mail_attachment_status_downloaded_at");
                assertThat(indexDefinition(connection,
                        "ix_mail_attachment_status_downloaded_at"))
                        .containsIgnoringCase("status")
                        .containsIgnoringCase("downloaded_at");

                long groupId = insertGroup(connection, "hist022-v11-group");
                long accountId = insertMailAccount(connection, "hist022-v11-account", groupId);
                long messageId = insertMailMessage(connection, accountId, "hist022-v11-gmail");
                execute(connection,
                        "INSERT INTO mail_attachment "
                                + "(message_id, part_id, size_bytes, status) VALUES ("
                                + messageId + ", '1.2', 0, 'NOT_DOWNLOADED')");
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM mail_attachment "
                                + "WHERE message_id = " + messageId
                                + " AND part_id = '1.2' AND error_reason IS NULL"))
                        .isEqualTo(1);
                execute(connection,
                        "INSERT INTO mail_attachment "
                                + "(message_id, part_id, size_bytes, status, error_reason) VALUES ("
                                + messageId + ", '1.3', 10, 'ERROR', 'SIZE_LIMIT_EXCEEDED')");
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM mail_attachment "
                                + "WHERE message_id = " + messageId
                                + " AND part_id = '1.3' AND status = 'ERROR' "
                                + "AND error_reason = 'SIZE_LIMIT_EXCEEDED'"))
                        .isEqualTo(1);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO mail_attachment "
                                + "(message_id, part_id, size_bytes, status) VALUES ("
                                + messageId + ", '1.4', -1, 'NOT_DOWNLOADED')"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO mail_attachment "
                                + "(message_id, part_id, size_bytes, status) VALUES ("
                                + messageId + ", '1.5', 0, 'UNKNOWN')"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO mail_attachment "
                                + "(message_id, part_id, size_bytes, status, error_reason) VALUES ("
                                + messageId + ", '1.6', 0, 'ERROR', '"
                                + "x".repeat(501) + "')"))
                        .isInstanceOf(SQLException.class);
            }
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void v12CreatesMailFilterRunAndExecutionTablesWithConstraintsIndexesAndPartialUnique()
            throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "12");
            try (Connection connection = connect(schema)) {
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM flyway_schema_history "
                                + "WHERE version = '12' AND success = TRUE"))
                        .isEqualTo(1);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM information_schema.tables "
                                + "WHERE table_schema = current_schema() "
                                + "AND table_name IN ('mail_filter_run', 'mail_filter_execution')"))
                        .isEqualTo(2);
                assertThat(columnDataType(connection, "mail_filter_run", "started_at"))
                        .isEqualTo("timestamp with time zone");
                assertThat(columnDataType(connection, "mail_filter_execution", "processed_at"))
                        .isEqualTo("timestamp with time zone");

                assertThat(indexes(connection, "mail_filter_run")).contains(
                        "ix_mail_filter_run_filter_started",
                        "ux_mail_filter_run_filter_running");
                assertThat(indexDefinition(connection, "ux_mail_filter_run_filter_running"))
                        .containsIgnoringCase("unique")
                        .containsIgnoringCase("finished_at is null");
                assertThat(indexDefinition(connection, "ix_mail_filter_run_filter_started"))
                        .containsIgnoringCase("started_at desc")
                        .containsIgnoringCase("id desc");

                assertThat(indexes(connection, "mail_filter_execution")).contains(
                        "ix_mail_filter_execution_filter_status",
                        "ix_mail_filter_execution_filter_due",
                        "ix_mail_filter_execution_message");
                assertThat(indexDefinition(connection, "ix_mail_filter_execution_filter_due"))
                        .containsIgnoringCase("pending")
                        .containsIgnoringCase("error");

                assertThat(primaryKeyColumns(connection, "mail_filter_execution"))
                        .containsExactly("filter_id", "message_id");
                assertThat(deleteRule(connection, "fk_mail_filter_run_filter"))
                        .isEqualTo("RESTRICT");
                assertThat(deleteRule(connection, "fk_mail_filter_execution_filter"))
                        .isEqualTo("RESTRICT");
                assertThat(deleteRule(connection, "fk_mail_filter_execution_message"))
                        .isEqualTo("RESTRICT");

                long groupId = insertGroup(connection, "hist023-v12-group");
                long accountId = insertMailAccount(connection, "hist023-v12-account", groupId);
                long filterId = insertMailFilter(connection, accountId, "Hist023 filter",
                        "{}", "EXAMPLE_A", 5);
                long secondFilterId = insertMailFilter(connection, accountId, "Hist023 filter 2",
                        "{}", "EXAMPLE_A", 5);
                long messageId = insertMailMessage(connection, accountId, "hist023-v12-gmail");
                Instant finished = Instant.parse("2026-12-26T10:05:00Z");

                long scheduledRun = insertMailFilterRun(connection, filterId, "SCHEDULED",
                        null, 0, 0, null, null);
                assertThat(scheduledRun).isPositive();
                assertThatThrownBy(() -> insertMailFilterRun(connection, filterId, "SCHEDULED",
                        null, 0, 0, null, null))
                        .isInstanceOf(SQLException.class);
                assertThat(insertMailFilterRun(connection, secondFilterId, "MANUAL",
                        7L, 0, 0, null, null)).isPositive();

                execute(connection, "UPDATE mail_filter_run "
                        + "SET finished_at = CURRENT_TIMESTAMP, result = 'SUCCESS' "
                        + "WHERE id = " + scheduledRun);
                assertThat(insertMailFilterRun(connection, filterId, "SCHEDULED",
                        null, 0, 0, null, null)).isPositive();

                assertThatThrownBy(() -> insertMailFilterRun(connection, filterId, "MANUAL",
                        null, 0, 0, finished, "SUCCESS"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterRun(connection, filterId, "SCHEDULED",
                        7L, 0, 0, finished, "SUCCESS"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterRun(connection, filterId, "OTHER",
                        null, 0, 0, finished, "SUCCESS"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterRun(connection, filterId, "SCHEDULED",
                        null, -1, 0, finished, "SUCCESS"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterRun(connection, filterId, "SCHEDULED",
                        null, 1, 2, finished, "SUCCESS"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterRun(connection, filterId, "SCHEDULED",
                        null, 0, 0, finished, "UNKNOWN"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterRun(connection, filterId, "SCHEDULED",
                        null, 0, 0, finished, null))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterRun(connection, filterId, "SCHEDULED",
                        null, 0, 0, null, "SUCCESS"))
                        .isInstanceOf(SQLException.class);

                execute(connection, "INSERT INTO mail_filter_execution "
                        + "(filter_id, message_id, status, attempts) VALUES ("
                        + filterId + ", " + messageId + ", 'PENDING', 0)");
                assertThatThrownBy(() -> execute(connection, "INSERT INTO mail_filter_execution "
                        + "(filter_id, message_id, status, attempts) VALUES ("
                        + filterId + ", " + messageId + ", 'PENDING', 0)"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterExecution(connection, secondFilterId,
                        messageId, "UNKNOWN", 0, null))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterExecution(connection, secondFilterId,
                        messageId, "PENDING", -1, null))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterExecution(connection, secondFilterId,
                        messageId, "PROCESSED", 1, null))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertMailFilterExecution(connection, secondFilterId,
                        messageId, "PENDING", 0, finished))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection, "INSERT INTO mail_filter_execution "
                        + "(filter_id, message_id, status, attempts, last_error) VALUES ("
                        + secondFilterId + ", " + messageId + ", 'ERROR', 1, '"
                        + "e".repeat(501) + "')"))
                        .isInstanceOf(SQLException.class);
                assertThat(insertMailFilterExecution(connection, secondFilterId, messageId,
                        "PROCESSED", 1, finished)).isEqualTo(1);

                assertThatThrownBy(() -> execute(connection,
                        "DELETE FROM mail_message WHERE id = " + messageId))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "DELETE FROM mail_filter WHERE id = " + filterId))
                        .isInstanceOf(SQLException.class);
            }
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void v14AddsNullableAttachmentsReconciledAtToMailSyncState() throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "14");
            try (Connection connection = connect(schema)) {
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM flyway_schema_history "
                                + "WHERE version = '14' AND success = TRUE"))
                        .isEqualTo(1);
                assertThat(columnDataType(connection, "mail_sync_state",
                        "attachments_reconciled_at"))
                        .isEqualTo("timestamp with time zone");
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM information_schema.columns "
                                + "WHERE table_schema = current_schema() "
                                + "AND table_name = 'mail_sync_state' "
                                + "AND column_name = 'attachments_reconciled_at' "
                                + "AND is_nullable = 'YES' "
                                + "AND column_default IS NULL"))
                        .isEqualTo(1);

                long groupId = insertGroup(connection, "hist039-v14-group");
                long accountId = insertMailAccount(connection, "hist039-v14-account", groupId);
                execute(connection,
                        "INSERT INTO mail_sync_state "
                                + "(account_id, last_sync_at, result, new_messages_count) "
                                + "VALUES (" + accountId
                                + ", CURRENT_TIMESTAMP, 'SUCCESS', 0)");
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM mail_sync_state WHERE account_id = " + accountId
                                + " AND attachments_reconciled_at IS NULL"))
                        .isEqualTo(1);
                execute(connection,
                        "UPDATE mail_sync_state SET attachments_reconciled_at = CURRENT_TIMESTAMP "
                                + "WHERE account_id = " + accountId);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM mail_sync_state WHERE account_id = " + accountId
                                + " AND attachments_reconciled_at IS NOT NULL"))
                        .isEqualTo(1);
            }
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void v15AddsNullableProcessorPasswordEncryptedToMailFilter() throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "15");
            try (Connection connection = connect(schema)) {
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM flyway_schema_history "
                                + "WHERE version = '15' AND success = TRUE"))
                        .isEqualTo(1);
                assertThat(columnDataType(connection, "mail_filter",
                        "processor_password_encrypted"))
                        .isEqualTo("text");
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM information_schema.columns "
                                + "WHERE table_schema = current_schema() "
                                + "AND table_name = 'mail_filter' "
                                + "AND column_name = 'processor_password_encrypted' "
                                + "AND is_nullable = 'YES'"))
                        .isEqualTo(1);

                long groupId = insertGroup(connection, "hist040-v15-group");
                long accountId = insertMailAccount(connection, "hist040-v15-account", groupId);
                long filterId = insertMailFilter(connection, accountId, "Hist040 filter",
                        "{}", "IBERDROLA_ELECTRICITY_BILL", 5);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM mail_filter WHERE id = " + filterId
                                + " AND processor_password_encrypted IS NULL"))
                        .isEqualTo(1);
                execute(connection,
                        "UPDATE mail_filter SET processor_password_encrypted = 'cipher-text' "
                                + "WHERE id = " + filterId);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM mail_filter WHERE id = " + filterId
                                + " AND processor_password_encrypted = 'cipher-text'"))
                        .isEqualTo(1);
            }
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void v16CreatesInvoiceAndInvoiceLineTablesWithConstraintsIndexesAndForeignKeys()
            throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "16");
            try (Connection connection = connect(schema)) {
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM flyway_schema_history "
                                + "WHERE version = '16' AND success = TRUE"))
                        .isEqualTo(1);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM information_schema.tables "
                                + "WHERE table_schema = current_schema() "
                                + "AND table_name IN ('invoice', 'invoice_line')"))
                        .isEqualTo(2);
                assertThat(columnDataType(connection, "invoice", "total_amount"))
                        .isEqualTo("numeric");
                assertThat(columnDataType(connection, "invoice", "issue_date"))
                        .isEqualTo("date");
                assertThat(columnDataType(connection, "invoice_line", "period_end_date"))
                        .isEqualTo("date");

                assertThat(indexes(connection, "invoice")).contains(
                        "ux_invoice_owner_supplier_number",
                        "ix_invoice_owner_issue_date");
                assertThat(indexDefinition(connection, "ux_invoice_owner_supplier_number"))
                        .containsIgnoringCase("unique")
                        .containsIgnoringCase("owner_group_id")
                        .containsIgnoringCase("supplier_code")
                        .containsIgnoringCase("invoice_number");
                assertThat(indexDefinition(connection, "ix_invoice_owner_issue_date"))
                        .containsIgnoringCase("owner_group_id")
                        .containsIgnoringCase("issue_date desc");
                assertThat(indexes(connection, "invoice_line")).contains(
                        "ix_invoice_line_invoice_order");
                assertThat(indexDefinition(connection, "ix_invoice_line_invoice_order"))
                        .containsIgnoringCase("invoice_id")
                        .containsIgnoringCase("sort_order")
                        .containsIgnoringCase("id");

                assertThat(deleteRule(connection, "fk_invoice_owner_group"))
                        .isEqualTo("RESTRICT");
                assertThat(deleteRule(connection, "fk_invoice_source_message"))
                        .isEqualTo("RESTRICT");
                assertThat(deleteRule(connection, "fk_invoice_source_attachment"))
                        .isEqualTo("RESTRICT");
                assertThat(deleteRule(connection, "fk_invoice_source_filter"))
                        .isEqualTo("RESTRICT");
                assertThat(deleteRule(connection, "fk_invoice_line_invoice"))
                        .isEqualTo("CASCADE");

                long groupId = insertGroup(connection, "hist040-v16-group");
                long otherGroupId = insertGroup(connection, "hist040-v16-other-group");
                long accountId = insertMailAccount(connection, "hist040-v16-account", groupId);
                long filterId = insertMailFilter(connection, accountId, "Hist040 filter",
                        "{}", "IBERDROLA_ELECTRICITY_BILL", 5);
                long messageId = insertMailMessage(connection, accountId, "hist040-v16-gmail");
                long attachmentId = insertMailAttachment(connection, messageId, "1.2");

                long invoiceId = insertInvoice(connection, groupId, "F-2026-0001",
                        "2026-12-01", "100.00", "EUR", messageId, attachmentId, filterId);
                assertThat(invoiceId).isPositive();
                assertThatThrownBy(() -> insertInvoice(connection, groupId, "F-2026-0001",
                        "2026-12-01", "100.00", "EUR", messageId, attachmentId, filterId))
                        .isInstanceOf(SQLException.class);
                assertThat(insertInvoice(connection, otherGroupId, "F-2026-0001",
                        "2026-12-01", "100.00", "EUR", messageId, attachmentId, filterId))
                        .isPositive();
                assertThat(insertInvoice(connection, groupId, "F-2026-0002",
                        "2026-12-02", "0.00", "USD", messageId, attachmentId, filterId))
                        .isPositive();

                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice (owner_group_id, supplier_code, invoice_type, "
                                + "invoice_number, issue_date, total_amount, currency, "
                                + "source_message_id, source_attachment_id, source_filter_id) "
                                + "VALUES (" + groupId + ", 'OTHER', 'ELECTRICITY', 'BAD-1', "
                                + "DATE '2026-12-01', 10.00, 'EUR', " + messageId + ", "
                                + attachmentId + ", " + filterId + ")"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice (owner_group_id, supplier_code, invoice_type, "
                                + "invoice_number, issue_date, total_amount, currency, "
                                + "source_message_id, source_attachment_id, source_filter_id) "
                                + "VALUES (" + groupId + ", 'IBERDROLA', 'GAS', 'BAD-2', "
                                + "DATE '2026-12-01', 10.00, 'EUR', " + messageId + ", "
                                + attachmentId + ", " + filterId + ")"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice (owner_group_id, supplier_code, invoice_type, "
                                + "invoice_number, billed_days, issue_date, total_amount, "
                                + "currency, source_message_id, source_attachment_id, "
                                + "source_filter_id) VALUES (" + groupId + ", 'IBERDROLA', "
                                + "'ELECTRICITY', 'BAD-3', -1, DATE '2026-12-01', 10.00, "
                                + "'EUR', " + messageId + ", " + attachmentId + ", "
                                + filterId + ")"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice (owner_group_id, supplier_code, invoice_type, "
                                + "invoice_number, billing_period_start, billing_period_end, "
                                + "issue_date, total_amount, currency, source_message_id, "
                                + "source_attachment_id, source_filter_id) VALUES (" + groupId
                                + ", 'IBERDROLA', 'ELECTRICITY', 'BAD-4', DATE '2026-12-10', "
                                + "DATE '2026-12-01', DATE '2026-12-01', 10.00, 'EUR', "
                                + messageId + ", " + attachmentId + ", " + filterId + ")"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice (owner_group_id, supplier_code, invoice_type, "
                                + "invoice_number, issue_date, total_amount, currency, "
                                + "source_message_id, source_attachment_id, source_filter_id) "
                                + "VALUES (" + groupId + ", 'IBERDROLA', 'ELECTRICITY', "
                                + "'BAD-5', DATE '2026-12-01', 10.00, 'eur', " + messageId
                                + ", " + attachmentId + ", " + filterId + ")"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice (owner_group_id, supplier_code, invoice_type, "
                                + "invoice_number, issue_date, total_amount, currency, "
                                + "source_message_id, source_attachment_id, source_filter_id) "
                                + "VALUES (999999, 'IBERDROLA', 'ELECTRICITY', 'BAD-6', "
                                + "DATE '2026-12-01', 10.00, 'EUR', " + messageId + ", "
                                + attachmentId + ", " + filterId + ")"))
                        .isInstanceOf(SQLException.class);

                long lineId = insertInvoiceLine(connection, invoiceId, "ENERGY_CONSUMPTION",
                        "Energía consumida", 0, "50.00");
                assertThat(lineId).isPositive();
                assertThatThrownBy(() -> insertInvoiceLine(connection, invoiceId, "UNKNOWN",
                        "Concepto", 1, "10.00"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> insertInvoiceLine(connection, invoiceId, "SUBTOTAL",
                        "Concepto", -1, "10.00"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice_line (invoice_id, line_type, concept, amount, "
                                + "discount_percent, sort_order) VALUES (" + invoiceId + ", "
                                + "'VAT', 'IVA', 21.00, 101, 2)"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice_line (invoice_id, line_type, concept, amount, "
                                + "discount_percent, sort_order) VALUES (" + invoiceId + ", "
                                + "'VAT', 'IVA', 21.00, -1, 2)"))
                        .isInstanceOf(SQLException.class);

                execute(connection, "DELETE FROM invoice WHERE id = " + invoiceId);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM invoice_line WHERE invoice_id = " + invoiceId))
                        .isZero();
                assertThatThrownBy(() -> execute(connection,
                        "DELETE FROM mail_message WHERE id = " + messageId))
                        .isInstanceOf(SQLException.class);
            }
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void v18AddsAqualiaModelChecksAndWaterDetailPreservingIberdrolaData() throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "16");
            long groupId;
            long messageId;
            long attachmentId;
            long filterId;
            long existingInvoiceId;
            try (Connection connection = connect(schema)) {
                groupId = insertGroup(connection, "hist041-v18-group");
                long accountId = insertMailAccount(connection, "hist041-v18-account", groupId);
                filterId = insertMailFilter(connection, accountId, "Hist041 filter", "{}",
                        "AQUALIA_WATER_BILL", 5);
                messageId = insertMailMessage(connection, accountId, "hist041-v18-gmail");
                attachmentId = insertMailAttachment(connection, messageId, "1.2");
                existingInvoiceId = insertInvoice(connection, groupId, "F-IB-18",
                        "2026-12-01", "100.00", "EUR", messageId, attachmentId, filterId);
                insertInvoiceLine(connection, existingInvoiceId, "VAT", "IVA", 0, "21.00");
            }

            migrate(schema, "18");
            try (Connection connection = connect(schema)) {
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM flyway_schema_history "
                                + "WHERE version = '18' AND success = TRUE"))
                        .isEqualTo(1);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM invoice WHERE id = " + existingInvoiceId
                                + " AND supplier_code = 'IBERDROLA' "
                                + "AND invoice_type = 'ELECTRICITY'"))
                        .isEqualTo(1);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM invoice_line WHERE invoice_id = "
                                + existingInvoiceId + " AND line_type = 'VAT'"))
                        .isEqualTo(1);

                assertThat(columnDataType(connection, "invoice", "issuer_name"))
                        .isEqualTo("character varying");
                assertThat(columnDataType(connection, "invoice", "issuer_tax_id"))
                        .isEqualTo("character varying");
                assertThat(columnDataType(connection, "invoice", "document_number"))
                        .isEqualTo("character varying");
                assertThat(columnDataType(connection, "invoice", "payment_total_amount"))
                        .isEqualTo("numeric");
                assertThat(columnDataType(connection, "invoice_line", "limit_quantity"))
                        .isEqualTo("numeric");
                assertThat(columnDataType(connection, "invoice_line", "tax_base_amount"))
                        .isEqualTo("numeric");
                assertThat(columnDataType(connection, "invoice_line", "vat_rate"))
                        .isEqualTo("numeric");
                assertThat(columnDataType(connection, "invoice_line", "vat_amount"))
                        .isEqualTo("numeric");
                assertThat(columnDataType(connection, "invoice_line", "total_amount"))
                        .isEqualTo("numeric");
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM information_schema.columns "
                                + "WHERE table_schema = current_schema() "
                                + "AND table_name = 'water_invoice_detail'"))
                        .isEqualTo(19);
                assertThat(primaryKeyColumns(connection, "water_invoice_detail"))
                        .containsExactly("invoice_id");
                assertThat(deleteRule(connection, "fk_water_invoice_detail_invoice"))
                        .isEqualTo("CASCADE");
                assertThat(columnDataType(
                        connection, "water_invoice_detail", "previous_reading_date"))
                        .isEqualTo("date");
                assertThat(columnDataType(
                        connection, "water_invoice_detail", "average_daily_amount"))
                        .isEqualTo("numeric");

                long waterId = insertAqualiaInvoice(connection, groupId, "WATER", "AGUA-V18",
                        "00000000P0000001", messageId, attachmentId, filterId);
                long wasteId = insertAqualiaInvoice(connection, groupId, "WASTE", "BASURA-V18",
                        "00000000P0000001", messageId, attachmentId, filterId);
                assertThat(waterId).isPositive();
                assertThat(wasteId).isPositive();

                for (String lineType : List.of(
                        "WATER_CONSUMPTION", "METER_CANON", "SUPPLY_CONNECTION",
                        "WATER_SUBTOTAL", "WATER_VAT", "WATER_TOTAL", "WASTE_COLLECTION",
                        "WASTE_TOTAL", "TOTAL_TO_PAY")) {
                    assertThat(insertInvoiceLine(connection, waterId, lineType, "Concepto", 0,
                            "10.00")).isPositive();
                }
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice_line (invoice_id, line_type, concept, amount, "
                                + "vat_rate, sort_order) VALUES (" + waterId + ", 'WATER_VAT', "
                                + "'IVA', 10.00, 101, 1)"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice_line (invoice_id, line_type, concept, amount, "
                                + "vat_rate, sort_order) VALUES (" + waterId + ", 'WATER_VAT', "
                                + "'IVA', 10.00, -1, 1)"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice_line (invoice_id, line_type, concept, amount, "
                                + "sort_order) VALUES (" + waterId + ", 'UNKNOWN', "
                                + "'Concepto', 10.00, 1)"))
                        .isInstanceOf(SQLException.class);

                execute(connection,
                        "INSERT INTO water_invoice_detail (invoice_id, billing_period_label, "
                                + "meter_number, caliber, max_flow_m3h, meter_type, "
                                + "previous_reading, previous_reading_date, current_reading, "
                                + "current_reading_date, consumption_m3, reading_type, "
                                + "billed_days, tariff, category, main_activity, users, "
                                + "average_daily_consumption_m3, average_daily_amount) VALUES ("
                                + waterId + ", '263 JULIO / SEPTIEMBRE 2026', 'H22VA000001', "
                                + "'13', 2.5, 'INDIVIDUAL NORMAL', 10, DATE '2026-05-18', 20, "
                                + "DATE '2026-08-13', 10, 'REAL', 87, 'DOMESTICA', 'UNICA', "
                                + "'DOMESTICA', 1, 0.32, 0.78)");
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM water_invoice_detail WHERE invoice_id = "
                                + waterId)).isEqualTo(1);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO water_invoice_detail (invoice_id) VALUES (" + waterId + ")"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO water_invoice_detail (invoice_id, billed_days) VALUES ("
                                + wasteId + ", -1)"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO water_invoice_detail (invoice_id, users) VALUES ("
                                + wasteId + ", -1)"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO water_invoice_detail (invoice_id) VALUES (999999)"))
                        .isInstanceOf(SQLException.class);

                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice (owner_group_id, supplier_code, invoice_type, "
                                + "invoice_number, issue_date, total_amount, currency, "
                                + "source_message_id, source_attachment_id, source_filter_id) "
                                + "VALUES (" + groupId + ", 'OTHER', 'WATER', 'BAD-V18-1', "
                                + "DATE '2026-12-01', 10.00, 'EUR', " + messageId + ", "
                                + attachmentId + ", " + filterId + ")"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> execute(connection,
                        "INSERT INTO invoice (owner_group_id, supplier_code, invoice_type, "
                                + "invoice_number, issue_date, total_amount, currency, "
                                + "source_message_id, source_attachment_id, source_filter_id) "
                                + "VALUES (" + groupId + ", 'AQUALIA', 'GAS', 'BAD-V18-2', "
                                + "DATE '2026-12-01', 10.00, 'EUR', " + messageId + ", "
                                + attachmentId + ", " + filterId + ")"))
                        .isInstanceOf(SQLException.class);

                execute(connection, "DELETE FROM invoice WHERE id = " + waterId);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM water_invoice_detail WHERE invoice_id = "
                                + waterId)).isZero();
            }
        } finally {
            dropSchema(schema);
        }
    }

    @Test
    void v17RegistersInvoicesModuleAndGrantsAdminToCurrentApprovedAdminsIdempotently()
            throws Exception {
        String schema = newSchema();
        try {
            migrate(schema, "16");
            long approvedAdmin;
            long approvedAdminWithReader;
            long approvedReader;
            long pendingAdmin;
            long rejectedAdmin;
            long disabledAdmin;
            long approvedWithoutRole;
            try (Connection connection = connect(schema)) {
                long usersId = moduleId(connection, "users");
                approvedAdmin = insertUser(connection, "inv-approved-admin@example.com",
                        "APPROVED");
                insertRole(connection, approvedAdmin, usersId, "ADMIN");
                approvedAdminWithReader = insertUser(connection,
                        "inv-approved-admin-reader@example.com", "APPROVED");
                insertRole(connection, approvedAdminWithReader, usersId, "ADMIN");
                approvedReader = insertUser(connection, "inv-approved-reader@example.com",
                        "APPROVED");
                insertRole(connection, approvedReader, usersId, "READER");
                pendingAdmin = insertUser(connection, "inv-pending-admin@example.com",
                        "PENDING");
                insertRole(connection, pendingAdmin, usersId, "ADMIN");
                rejectedAdmin = insertUser(connection, "inv-rejected-admin@example.com",
                        "REJECTED");
                insertRole(connection, rejectedAdmin, usersId, "ADMIN");
                disabledAdmin = insertUser(connection, "inv-disabled-admin@example.com",
                        "DISABLED");
                insertRole(connection, disabledAdmin, usersId, "ADMIN");
                approvedWithoutRole = insertUser(connection,
                        "inv-approved-no-role@example.com", "APPROVED");
            }

            migrate(schema, "17");
            try (Connection connection = connect(schema)) {
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM flyway_schema_history "
                                + "WHERE version = '17' AND success = TRUE"))
                        .isEqualTo(1);
                long invoicesId = moduleId(connection, "invoices");
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM app_module WHERE id = " + invoicesId
                                + " AND code = 'invoices' AND name = 'Invoices' "
                                + "AND description = 'Módulo de consulta de facturas' "
                                + "AND active = TRUE"))
                        .isEqualTo(1);

                assertRole(connection, approvedAdmin, invoicesId, "ADMIN");
                assertRole(connection, approvedAdminWithReader, invoicesId, "ADMIN");
                assertRole(connection, approvedReader, invoicesId, null);
                assertRole(connection, pendingAdmin, invoicesId, null);
                assertRole(connection, rejectedAdmin, invoicesId, null);
                assertRole(connection, disabledAdmin, invoicesId, null);
                assertRole(connection, approvedWithoutRole, invoicesId, null);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM user_module_role WHERE module_id = " + invoicesId))
                        .isEqualTo(2);

                execute(connection, "UPDATE user_module_role SET role = 'READER' "
                        + "WHERE user_id = " + approvedAdminWithReader
                        + " AND module_id = " + invoicesId);
                execute(connection, V17_SQL);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM app_module WHERE code = 'invoices'"))
                        .isEqualTo(1);
                assertRole(connection, approvedAdmin, invoicesId, "ADMIN");
                assertRole(connection, approvedAdminWithReader, invoicesId, "READER");
                assertRole(connection, approvedReader, invoicesId, null);
                assertThat(count(connection,
                        "SELECT COUNT(*) FROM user_module_role WHERE module_id = " + invoicesId))
                        .isEqualTo(2);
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

    private static long insertMailMessage(
            Connection connection, long accountId, String gmailMessageId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO mail_message "
                        + "(account_id, gmail_message_id, received_at, read_at, has_attachments) "
                        + "VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, TRUE) "
                        + "RETURNING id")) {
            statement.setLong(1, accountId);
            statement.setString(2, gmailMessageId);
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

    private static long insertMailFilterRun(
            Connection connection,
            long filterId,
            String triggerType,
            Long actorId,
            int processedCount,
            int errorCount,
            Instant finishedAt,
            String result) throws SQLException {
        String sql = "INSERT INTO mail_filter_run "
                + "(filter_id, started_at, finished_at, trigger_type, actor_id, "
                + "processed_count, error_count, result) "
                + "VALUES (?, CURRENT_TIMESTAMP, ?, ?, ?, ?, ?, ?) RETURNING id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, filterId);
            if (finishedAt == null) {
                statement.setNull(2, java.sql.Types.TIMESTAMP);
            } else {
                statement.setTimestamp(2, Timestamp.from(finishedAt));
            }
            statement.setString(3, triggerType);
            if (actorId == null) {
                statement.setNull(4, java.sql.Types.BIGINT);
            } else {
                statement.setLong(4, actorId);
            }
            statement.setInt(5, processedCount);
            statement.setInt(6, errorCount);
            if (result == null) {
                statement.setNull(7, java.sql.Types.VARCHAR);
            } else {
                statement.setString(7, result);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private static int insertMailFilterExecution(
            Connection connection,
            long filterId,
            long messageId,
            String status,
            int attempts,
            Instant processedAt) throws SQLException {
        String sql = "INSERT INTO mail_filter_execution "
                + "(filter_id, message_id, status, attempts, processed_at) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, filterId);
            statement.setLong(2, messageId);
            statement.setString(3, status);
            statement.setInt(4, attempts);
            if (processedAt == null) {
                statement.setNull(5, java.sql.Types.TIMESTAMP);
            } else {
                statement.setTimestamp(5, Timestamp.from(processedAt));
            }
            return statement.executeUpdate();
        }
    }

    private static long insertMailAttachment(
            Connection connection, long messageId, String partId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO mail_attachment "
                        + "(message_id, part_id, filename, mime_type, size_bytes, status) "
                        + "VALUES (?, ?, 'invoice.pdf', 'application/pdf', 10, 'DOWNLOADED') "
                        + "RETURNING id")) {
            statement.setLong(1, messageId);
            statement.setString(2, partId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private static long insertInvoice(
            Connection connection,
            long ownerGroupId,
            String invoiceNumber,
            String issueDate,
            String totalAmount,
            String currency,
            long messageId,
            long attachmentId,
            long filterId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO invoice (owner_group_id, supplier_code, invoice_type, "
                        + "invoice_number, issue_date, total_amount, currency, "
                        + "source_message_id, source_attachment_id, source_filter_id) "
                        + "VALUES (?, 'IBERDROLA', 'ELECTRICITY', ?, CAST(? AS DATE), "
                        + "CAST(? AS NUMERIC), ?, ?, ?, ?) RETURNING id")) {
            statement.setLong(1, ownerGroupId);
            statement.setString(2, invoiceNumber);
            statement.setString(3, issueDate);
            statement.setString(4, totalAmount);
            statement.setString(5, currency);
            statement.setLong(6, messageId);
            statement.setLong(7, attachmentId);
            statement.setLong(8, filterId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private static long insertAqualiaInvoice(
            Connection connection,
            long ownerGroupId,
            String invoiceType,
            String invoiceNumber,
            String documentNumber,
            long messageId,
            long attachmentId,
            long filterId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO invoice (owner_group_id, supplier_code, invoice_type, "
                        + "invoice_number, document_number, issuer_name, issuer_tax_id, "
                        + "issue_date, total_amount, payment_total_amount, currency, "
                        + "source_message_id, source_attachment_id, source_filter_id) "
                        + "VALUES (?, 'AQUALIA', ?, ?, ?, 'FCC Aqualia, S.A.', 'A00000001', "
                        + "CAST(? AS DATE), CAST(? AS NUMERIC), CAST(? AS NUMERIC), ?, ?, ?, ?) "
                        + "RETURNING id")) {
            statement.setLong(1, ownerGroupId);
            statement.setString(2, invoiceType);
            statement.setString(3, invoiceNumber);
            statement.setString(4, documentNumber);
            statement.setString(5, "2026-09-18");
            statement.setString(6, "WATER".equals(invoiceType) ? "24.40" : "44.00");
            statement.setString(7, "68.40");
            statement.setString(8, "EUR");
            statement.setLong(9, messageId);
            statement.setLong(10, attachmentId);
            statement.setLong(11, filterId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private static long insertInvoiceLine(
            Connection connection,
            long invoiceId,
            String lineType,
            String concept,
            int sortOrder,
            String amount) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO invoice_line "
                        + "(invoice_id, line_type, concept, amount, sort_order) "
                        + "VALUES (?, ?, ?, CAST(? AS NUMERIC), ?) RETURNING id")) {
            statement.setLong(1, invoiceId);
            statement.setString(2, lineType);
            statement.setString(3, concept);
            statement.setString(4, amount);
            statement.setInt(5, sortOrder);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private static List<String> primaryKeyColumns(Connection connection, String table)
            throws SQLException {
        List<String> columns = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT kcu.column_name "
                        + "FROM information_schema.table_constraints tc "
                        + "JOIN information_schema.key_column_usage kcu "
                        + "ON tc.constraint_name = kcu.constraint_name "
                        + "AND tc.table_schema = kcu.table_schema "
                        + "WHERE tc.table_schema = current_schema() AND tc.table_name = ? "
                        + "AND tc.constraint_type = 'PRIMARY KEY' "
                        + "ORDER BY kcu.ordinal_position")) {
            statement.setString(1, table);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    columns.add(resultSet.getString(1));
                }
            }
        }
        return columns;
    }

    private static String deleteRule(Connection connection, String constraintName)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT delete_rule FROM information_schema.referential_constraints "
                        + "WHERE constraint_schema = current_schema() AND constraint_name = ?")) {
            statement.setString(1, constraintName);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new IllegalStateException(
                            "Constraint not found: " + constraintName);
                }
                return resultSet.getString(1);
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
