import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';

export const MAIL_ACCOUNT_STATUSES = [
  'PENDING_AUTH',
  'CONNECTED',
  'ERROR',
  'DISABLED',
] as const;

export type MailAccountStatus = (typeof MAIL_ACCOUNT_STATUSES)[number];
export type NormalizedMailAccountStatus = MailAccountStatus | 'UNKNOWN';

export const MAIL_ACCOUNT_ERROR_REASONS = [
  'MAIL_ACCOUNT_EMAIL_DUPLICATED',
  'MAIL_ACCOUNT_EMAIL_MISMATCH',
  'MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED',
  'MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR',
] as const;

export type MailAccountErrorReason = (typeof MAIL_ACCOUNT_ERROR_REASONS)[number];

export type MailStatusTone = 'neutral' | 'success' | 'error' | 'muted';

export interface MailAccount {
  readonly id: number;
  readonly name: string;
  readonly email: string | null;
  readonly description: string | null;
  readonly groupId: number | null;
  readonly status: NormalizedMailAccountStatus;
  readonly connectedAt: string | null;
  readonly lastErrorAt: string | null;
  readonly lastErrorMessage: string | null;
  readonly createdAt: string | null;
  readonly version: number | null;
}

export type MailCallbackResult = 'CONNECTED' | 'DENIED' | 'ERROR';

export interface MailCallback {
  readonly result: MailCallbackResult | null;
  readonly accountId: number | null;
}

export interface QueryParamReader {
  get(name: string): string | null;
}

const POSITIVE_INTEGER_PATTERN = /^[1-9]\d*$/;

function isPositiveInteger(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 1;
}

function isNonNegativeInteger(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

function normalizeString(value: unknown): string | null {
  if (typeof value !== 'string') {
    return null;
  }
  const trimmed = value.trim();
  return trimmed.length > 0 ? trimmed : null;
}

export function normalizeMailAccountStatus(value: unknown): NormalizedMailAccountStatus {
  return typeof value === 'string' &&
    (MAIL_ACCOUNT_STATUSES as readonly string[]).includes(value)
    ? (value as MailAccountStatus)
    : 'UNKNOWN';
}

export function normalizeMailAccount(
  raw: MailAccountResponse | null | undefined,
): MailAccount | null {
  if (raw === null || raw === undefined) {
    return null;
  }
  const id = raw.id;
  if (!isPositiveInteger(id)) {
    return null;
  }
  return {
    id,
    name: normalizeString(raw.name) ?? '',
    email: normalizeString(raw.email),
    description: normalizeString(raw.description),
    groupId: isPositiveInteger(raw.groupId) ? raw.groupId : null,
    status: normalizeMailAccountStatus(raw.status),
    connectedAt: normalizeString(raw.connectedAt),
    lastErrorAt: normalizeString(raw.lastErrorAt),
    lastErrorMessage: normalizeString(raw.lastErrorMessage),
    createdAt: normalizeString(raw.createdAt),
    version: isNonNegativeInteger(raw.version) ? raw.version : null,
  };
}

export function normalizeMailAccounts(
  rawAccounts: readonly (MailAccountResponse | null | undefined)[] | null | undefined,
): MailAccount[] {
  if (!rawAccounts) {
    return [];
  }
  const accounts: MailAccount[] = [];
  for (const raw of rawAccounts) {
    const account = normalizeMailAccount(raw);
    if (account !== null) {
      accounts.push(account);
    }
  }
  return accounts;
}

export function mailStatusKey(status: unknown): string {
  return `mailbox.status.${normalizeMailAccountStatus(status)}`;
}

export function mailStatusTone(status: unknown): MailStatusTone {
  switch (normalizeMailAccountStatus(status)) {
    case 'CONNECTED':
      return 'success';
    case 'ERROR':
      return 'error';
    case 'DISABLED':
      return 'muted';
    default:
      return 'neutral';
  }
}

export function isMailAccountErrorReason(value: string): value is MailAccountErrorReason {
  return (MAIL_ACCOUNT_ERROR_REASONS as readonly string[]).includes(value);
}

export function mailLastErrorKey(message: string | null | undefined): string {
  const normalized = normalizeString(message);
  if (normalized !== null && isMailAccountErrorReason(normalized)) {
    return `mailbox.lastError.${normalized}`;
  }
  return 'mailbox.lastError.UNKNOWN';
}

export function mailLastErrorHintKey(message: string | null | undefined): string | null {
  const normalized = normalizeString(message);
  if (
    normalized === 'MAIL_ACCOUNT_EMAIL_DUPLICATED' ||
    normalized === 'MAIL_ACCOUNT_EMAIL_MISMATCH'
  ) {
    return `mailbox.lastErrorHint.${normalized}`;
  }
  return null;
}

export function hasPreviousConnection(
  account: Pick<MailAccount, 'connectedAt'>,
): boolean {
  return account.connectedAt !== null;
}

export function editStatusOptions(
  account: Pick<MailAccount, 'status' | 'connectedAt'>,
): readonly MailAccountStatus[] {
  if (account.status === 'DISABLED') {
    return hasPreviousConnection(account)
      ? ['DISABLED', 'CONNECTED']
      : ['DISABLED', 'PENDING_AUTH'];
  }
  if (account.status === 'UNKNOWN') {
    return ['DISABLED'];
  }
  return [account.status, 'DISABLED'];
}

export function canAuthorizeMailAccount(status: NormalizedMailAccountStatus): boolean {
  return status === 'PENDING_AUTH' || status === 'CONNECTED' || status === 'ERROR';
}

export function mailAccountEditVersionKey(id: number): string {
  return `mail-account:${id}`;
}

function parsePositiveInteger(value: string | null): number | null {
  if (value === null || !POSITIVE_INTEGER_PATTERN.test(value)) {
    return null;
  }
  const parsed = Number(value);
  return Number.isSafeInteger(parsed) && parsed >= 1 ? parsed : null;
}

export function parseMailCallback(params: QueryParamReader): MailCallback {
  const rawResult = params.get('result');
  const result: MailCallbackResult | null =
    rawResult === 'CONNECTED' || rawResult === 'DENIED' || rawResult === 'ERROR'
      ? rawResult
      : null;
  return {
    result,
    accountId: parsePositiveInteger(params.get('account')),
  };
}
