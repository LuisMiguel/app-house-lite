export const ACCESS_LOG_TYPES = [
  'LOGIN_OK',
  'LOGIN_DENIED_PENDING',
  'LOGIN_DENIED_REJECTED',
  'LOGIN_DENIED_DISABLED',
  'LOGIN_DENIED_DOMAIN',
  'LOGIN_DENIED_EMAIL_NOT_VERIFIED',
  'LOGIN_FAILED',
  'LOGOUT',
] as const;

export type AccessLogType = (typeof ACCESS_LOG_TYPES)[number];

export const AUDIT_ACTIONS = [
  'USER_APPROVED',
  'USER_REJECTED',
  'USER_REOPENED',
  'USER_DISABLED',
  'USER_ENABLED',
  'USER_UPDATED',
  'USER_GROUP_CHANGED',
  'USER_ROLE_CHANGED',
  'GROUP_CREATED',
  'GROUP_UPDATED',
  'GROUP_MOVED',
  'GROUP_DELETED',
  'MODULE_UPDATED',
  'MAIL_ACCOUNT_CREATED',
  'MAIL_ACCOUNT_UPDATED',
  'MAIL_ACCOUNT_CONNECTED',
  'MAIL_ACCOUNT_ERROR',
  'MAIL_ACCOUNT_DELETED',
  'MAIL_FILTER_CREATED',
  'MAIL_FILTER_UPDATED',
  'MAIL_FILTER_ACTIVATED',
  'MAIL_FILTER_DEACTIVATED',
  'MAIL_FILTER_DELETED',
  'MAIL_FILTER_RUN_MANUAL',
  'MAIL_FILTER_REPROCESSED',
  'MAIL_ATTACHMENT_DOWNLOADED',
] as const;

export type AuditAction = (typeof AUDIT_ACTIONS)[number];

export const AUDIT_ENTITY_TYPES = [
  'USER',
  'GROUP',
  'MODULE',
  'MAIL_ACCOUNT',
  'MAIL_FILTER',
  'MAIL_ATTACHMENT',
] as const;

export type AuditEntityType = (typeof AUDIT_ENTITY_TYPES)[number];

export const AUDIT_ACTION_CODE_PATTERN = /^[A-Z][A-Z0-9_]{0,63}$/;

function isKnownValue<T extends string>(values: readonly T[], value: unknown): value is T {
  return typeof value === 'string' && (values as readonly string[]).includes(value);
}

export function isAccessLogType(value: unknown): value is AccessLogType {
  return isKnownValue(ACCESS_LOG_TYPES, value);
}

export function isAuditAction(value: unknown): value is AuditAction {
  return isKnownValue(AUDIT_ACTIONS, value);
}

export function isAuditEntityType(value: unknown): value is AuditEntityType {
  return isKnownValue(AUDIT_ENTITY_TYPES, value);
}

export function isValidAuditActionCode(value: unknown): value is string {
  return typeof value === 'string' && AUDIT_ACTION_CODE_PATTERN.test(value);
}

export function accessTypeKey(value: unknown): string | null {
  return isAccessLogType(value) ? `logs.accessTypes.${value}` : null;
}

export function auditActionKey(value: unknown): string | null {
  return isAuditAction(value) ? `logs.actions.${value}` : null;
}

export function entityTypeKey(value: unknown): string | null {
  return isAuditEntityType(value) ? `logs.entityTypes.${value}` : null;
}
