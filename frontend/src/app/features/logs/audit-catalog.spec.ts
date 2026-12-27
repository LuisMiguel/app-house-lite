import {
  ACCESS_LOG_TYPES,
  AUDIT_ACTIONS,
  AUDIT_ENTITY_TYPES,
  accessTypeKey,
  auditActionKey,
  entityTypeKey,
  isAccessLogType,
  isAuditAction,
  isAuditEntityType,
  isValidAuditActionCode,
} from './audit-catalog';

describe('audit-catalog', () => {
  it('exposes the documented catalog sizes without duplicates', () => {
    expect(ACCESS_LOG_TYPES).toHaveLength(8);
    expect(AUDIT_ACTIONS).toHaveLength(26);
    expect(AUDIT_ENTITY_TYPES).toHaveLength(6);
    expect(new Set(ACCESS_LOG_TYPES).size).toBe(8);
    expect(new Set(AUDIT_ACTIONS).size).toBe(26);
    expect(new Set(AUDIT_ENTITY_TYPES).size).toBe(6);
    expect(AUDIT_ACTIONS.every((action) => isValidAuditActionCode(action))).toBe(true);
  });

  it('recognizes known codes and rejects unknown or non-string values', () => {
    expect(isAccessLogType('LOGIN_OK')).toBe(true);
    expect(isAccessLogType('LOGIN_DENIED_EMAIL_NOT_VERIFIED')).toBe(true);
    expect(isAccessLogType('UNKNOWN')).toBe(false);
    expect(isAccessLogType(null)).toBe(false);
    expect(isAccessLogType(7)).toBe(false);

    expect(isAuditAction('USER_APPROVED')).toBe(true);
    expect(isAuditAction('MAIL_ATTACHMENT_DOWNLOADED')).toBe(true);
    expect(isAuditAction('CUSTOM_ACTION')).toBe(false);
    expect(isAuditAction(undefined)).toBe(false);

    expect(isAuditEntityType('MAIL_FILTER')).toBe(true);
    expect(isAuditEntityType('UNKNOWN')).toBe(false);
    expect(isAuditEntityType(42)).toBe(false);
  });

  it('builds translation keys for known codes and null for unknown codes', () => {
    expect(accessTypeKey('LOGIN_OK')).toBe('logs.accessTypes.LOGIN_OK');
    expect(accessTypeKey('LOGOUT')).toBe('logs.accessTypes.LOGOUT');
    expect(accessTypeKey('OTHER')).toBeNull();
    expect(accessTypeKey(undefined)).toBeNull();

    expect(auditActionKey('MAIL_FILTER_REPROCESSED')).toBe(
      'logs.actions.MAIL_FILTER_REPROCESSED',
    );
    expect(auditActionKey('CUSTOM_ACTION')).toBeNull();
    expect(auditActionKey(null)).toBeNull();

    expect(entityTypeKey('USER')).toBe('logs.entityTypes.USER');
    expect(entityTypeKey('MAIL_ATTACHMENT')).toBe('logs.entityTypes.MAIL_ATTACHMENT');
    expect(entityTypeKey('OTHER')).toBeNull();
    expect(entityTypeKey(1)).toBeNull();
  });

  it('validates action codes with the backend pattern', () => {
    expect(isValidAuditActionCode('A')).toBe(true);
    expect(isValidAuditActionCode('A'.repeat(64))).toBe(true);
    expect(isValidAuditActionCode('A'.repeat(65))).toBe(false);
    expect(isValidAuditActionCode('USER_APPROVED')).toBe(true);
    expect(isValidAuditActionCode('user_approved')).toBe(false);
    expect(isValidAuditActionCode('1USER')).toBe(false);
    expect(isValidAuditActionCode('USER-DISABLED')).toBe(false);
    expect(isValidAuditActionCode('')).toBe(false);
    expect(isValidAuditActionCode(null)).toBe(false);
    expect(isValidAuditActionCode(12)).toBe(false);
  });
});
