package com.apphouse.audit.domain.model;

/**
 * Catálogo inicial de códigos estables de acción de auditoría. El puerto {@code AuditLogRecorder}
 * acepta cualquier {@code String} que cumpla {@link #ACTION_PATTERN}, de modo que historias futuras
 * añadan sus códigos sin migrar el esquema.
 */
public interface AuditActions {

    String ACTION_PATTERN = "^[A-Z][A-Z0-9_]{0,63}$";

    String USER_APPROVED = "USER_APPROVED";
    String USER_REJECTED = "USER_REJECTED";
    String USER_REOPENED = "USER_REOPENED";
    String USER_DISABLED = "USER_DISABLED";
    String USER_ENABLED = "USER_ENABLED";
    String USER_UPDATED = "USER_UPDATED";
    String USER_GROUP_CHANGED = "USER_GROUP_CHANGED";
    String USER_ROLE_CHANGED = "USER_ROLE_CHANGED";
    String GROUP_CREATED = "GROUP_CREATED";
    String GROUP_UPDATED = "GROUP_UPDATED";
    String GROUP_MOVED = "GROUP_MOVED";
    String GROUP_DELETED = "GROUP_DELETED";
    String MODULE_UPDATED = "MODULE_UPDATED";
    String MAIL_ACCOUNT_CREATED = "MAIL_ACCOUNT_CREATED";
    String MAIL_ACCOUNT_UPDATED = "MAIL_ACCOUNT_UPDATED";
    String MAIL_ACCOUNT_CONNECTED = "MAIL_ACCOUNT_CONNECTED";
    String MAIL_ACCOUNT_ERROR = "MAIL_ACCOUNT_ERROR";
    String MAIL_ACCOUNT_DELETED = "MAIL_ACCOUNT_DELETED";
    String MAIL_FILTER_CREATED = "MAIL_FILTER_CREATED";
    String MAIL_FILTER_UPDATED = "MAIL_FILTER_UPDATED";
    String MAIL_FILTER_ACTIVATED = "MAIL_FILTER_ACTIVATED";
    String MAIL_FILTER_DEACTIVATED = "MAIL_FILTER_DEACTIVATED";
    String MAIL_FILTER_DELETED = "MAIL_FILTER_DELETED";
    String MAIL_ATTACHMENT_DOWNLOADED = "MAIL_ATTACHMENT_DOWNLOADED";
}
