import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';
import {
  canAuthorizeMailAccount,
  editStatusOptions,
  hasPreviousConnection,
  mailAccountEditVersionKey,
  mailLastErrorHintKey,
  mailLastErrorKey,
  mailStatusKey,
  mailStatusTone,
  normalizeMailAccount,
  normalizeMailAccounts,
  normalizeMailAccountStatus,
  parseMailCallback,
  type MailAccount,
  type QueryParamReader,
} from './mail-account';

function params(entries: Record<string, string>): QueryParamReader {
  return { get: (name: string) => entries[name] ?? null };
}

function rawAccount(overrides: Partial<MailAccountResponse> = {}): MailAccountResponse {
  return {
    id: 5,
    name: 'Support',
    email: 'support@example.com',
    description: 'Support mailbox',
    groupId: 2,
    status: 'CONNECTED',
    connectedAt: '2026-05-01T10:00:00Z',
    createdAt: '2026-04-01T10:00:00Z',
    version: 3,
    ...overrides,
  };
}

function account(overrides: Partial<MailAccount> = {}): MailAccount {
  return {
    id: 5,
    name: 'Support',
    email: 'support@example.com',
    description: 'Support mailbox',
    groupId: 2,
    status: 'CONNECTED',
    connectedAt: '2026-05-01T10:00:00Z',
    lastErrorAt: null,
    lastErrorMessage: null,
    createdAt: '2026-04-01T10:00:00Z',
    version: 3,
    ...overrides,
  };
}

describe('mail-account utilities', () => {
  it('normalizes a complete MailAccountResponse', () => {
    expect(
      normalizeMailAccount(
        rawAccount({
          description: '  Support mailbox  ',
          lastErrorAt: '2026-06-01T10:00:00Z',
          lastErrorMessage: 'MAIL_ACCOUNT_EMAIL_DUPLICATED',
        }),
      ),
    ).toEqual({
      id: 5,
      name: 'Support',
      email: 'support@example.com',
      description: 'Support mailbox',
      groupId: 2,
      status: 'CONNECTED',
      connectedAt: '2026-05-01T10:00:00Z',
      lastErrorAt: '2026-06-01T10:00:00Z',
      lastErrorMessage: 'MAIL_ACCOUNT_EMAIL_DUPLICATED',
      createdAt: '2026-04-01T10:00:00Z',
      version: 3,
    });
  });

  it('degrades optional and invalid fields while keeping a valid id', () => {
    expect(
      normalizeMailAccount({
        id: 7,
        name: '  ',
        email: '',
        description: '   ',
        groupId: 0,
        status: 'FUTURE_STATUS' as MailAccountResponse['status'],
        connectedAt: null as unknown as string,
        lastErrorAt: '   ',
        lastErrorMessage: 42 as unknown as string,
        createdAt: undefined,
        version: -1,
      }),
    ).toEqual({
      id: 7,
      name: '',
      email: null,
      description: null,
      groupId: null,
      status: 'UNKNOWN',
      connectedAt: null,
      lastErrorAt: null,
      lastErrorMessage: null,
      createdAt: null,
      version: null,
    });
  });

  it('discards accounts without a valid positive integer id', () => {
    expect(normalizeMailAccount(null)).toBeNull();
    expect(normalizeMailAccount(undefined)).toBeNull();
    expect(normalizeMailAccount(rawAccount({ id: undefined }))).toBeNull();
    expect(normalizeMailAccount(rawAccount({ id: 0 }))).toBeNull();
    expect(normalizeMailAccount(rawAccount({ id: 1.5 }))).toBeNull();
  });

  it('normalizes lists ignoring null or invalid entries', () => {
    expect(
      normalizeMailAccounts([
        rawAccount({ id: 1 }),
        null,
        rawAccount({ id: 0 }),
        rawAccount({ id: 2 }),
        undefined,
      ]),
    ).toEqual([normalizeMailAccount(rawAccount({ id: 1 })), normalizeMailAccount(rawAccount({ id: 2 }))]);
    expect(normalizeMailAccounts(undefined)).toEqual([]);
    expect(normalizeMailAccounts(null)).toEqual([]);
  });

  it('normalizes known and unknown statuses and maps labels and tones', () => {
    expect(normalizeMailAccountStatus('PENDING_AUTH')).toBe('PENDING_AUTH');
    expect(normalizeMailAccountStatus('CONNECTED')).toBe('CONNECTED');
    expect(normalizeMailAccountStatus('ERROR')).toBe('ERROR');
    expect(normalizeMailAccountStatus('DISABLED')).toBe('DISABLED');
    expect(normalizeMailAccountStatus(undefined)).toBe('UNKNOWN');
    expect(normalizeMailAccountStatus('OTHER')).toBe('UNKNOWN');

    expect(mailStatusKey('PENDING_AUTH')).toBe('mailbox.status.PENDING_AUTH');
    expect(mailStatusKey('OTHER')).toBe('mailbox.status.UNKNOWN');
    expect(mailStatusTone('PENDING_AUTH')).toBe('neutral');
    expect(mailStatusTone('CONNECTED')).toBe('success');
    expect(mailStatusTone('ERROR')).toBe('error');
    expect(mailStatusTone('DISABLED')).toBe('muted');
    expect(mailStatusTone('OTHER')).toBe('neutral');
  });

  it('maps known last error reasons to translation keys and unknown ones to a generic key', () => {
    expect(mailLastErrorKey('MAIL_ACCOUNT_EMAIL_DUPLICATED')).toBe(
      'mailbox.lastError.MAIL_ACCOUNT_EMAIL_DUPLICATED',
    );
    expect(mailLastErrorKey(' MAIL_ACCOUNT_EMAIL_MISMATCH ')).toBe(
      'mailbox.lastError.MAIL_ACCOUNT_EMAIL_MISMATCH',
    );
    expect(mailLastErrorKey('MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED')).toBe(
      'mailbox.lastError.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED',
    );
    expect(mailLastErrorKey('MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR')).toBe(
      'mailbox.lastError.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR',
    );
    expect(mailLastErrorKey('FUTURE_UNKNOWN_REASON')).toBe('mailbox.lastError.UNKNOWN');
    expect(mailLastErrorKey(null)).toBe('mailbox.lastError.UNKNOWN');
    expect(mailLastErrorKey('   ')).toBe('mailbox.lastError.UNKNOWN');
  });

  it('provides extra explanations only for duplicated and mismatched emails', () => {
    expect(mailLastErrorHintKey('MAIL_ACCOUNT_EMAIL_DUPLICATED')).toBe(
      'mailbox.lastErrorHint.MAIL_ACCOUNT_EMAIL_DUPLICATED',
    );
    expect(mailLastErrorHintKey('MAIL_ACCOUNT_EMAIL_MISMATCH')).toBe(
      'mailbox.lastErrorHint.MAIL_ACCOUNT_EMAIL_MISMATCH',
    );
    expect(mailLastErrorHintKey('MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED')).toBeNull();
    expect(mailLastErrorHintKey(null)).toBeNull();
  });

  it('computes previous connection from connectedAt and the allowed edit status options', () => {
    expect(hasPreviousConnection(account())).toBe(true);
    expect(hasPreviousConnection(account({ email: null, connectedAt: '2026-01-01T00:00:00Z' }))).toBe(
      true,
    );
    expect(hasPreviousConnection(account({ email: 'support@example.com', connectedAt: null }))).toBe(
      false,
    );
    expect(hasPreviousConnection(account({ email: null, connectedAt: null }))).toBe(false);

    expect(editStatusOptions(account({ status: 'DISABLED' }))).toEqual(['DISABLED', 'CONNECTED']);
    expect(
      editStatusOptions(account({ status: 'DISABLED', email: 'support@example.com', connectedAt: null })),
    ).toEqual(['DISABLED', 'PENDING_AUTH']);
    expect(
      editStatusOptions(account({ status: 'DISABLED', email: null, connectedAt: null })),
    ).toEqual(['DISABLED', 'PENDING_AUTH']);
    expect(editStatusOptions(account({ status: 'PENDING_AUTH' }))).toEqual([
      'PENDING_AUTH',
      'DISABLED',
    ]);
    expect(editStatusOptions(account({ status: 'CONNECTED' }))).toEqual([
      'CONNECTED',
      'DISABLED',
    ]);
    expect(editStatusOptions(account({ status: 'ERROR' }))).toEqual(['ERROR', 'DISABLED']);
    expect(editStatusOptions(account({ status: 'UNKNOWN' }))).toEqual(['DISABLED']);
  });

  it('decides which statuses can authorize and builds the edit version key', () => {
    expect(canAuthorizeMailAccount('PENDING_AUTH')).toBe(true);
    expect(canAuthorizeMailAccount('CONNECTED')).toBe(true);
    expect(canAuthorizeMailAccount('ERROR')).toBe(true);
    expect(canAuthorizeMailAccount('DISABLED')).toBe(false);
    expect(canAuthorizeMailAccount('UNKNOWN')).toBe(false);
    expect(mailAccountEditVersionKey(5)).toBe('mail-account:5');
  });

  it('parses the callback result and positive account id strictly', () => {
    expect(parseMailCallback(params({ result: 'CONNECTED', account: '12' }))).toEqual({
      result: 'CONNECTED',
      accountId: 12,
    });
    expect(parseMailCallback(params({ result: 'DENIED', account: '7' }))).toEqual({
      result: 'DENIED',
      accountId: 7,
    });
    expect(parseMailCallback(params({ result: 'ERROR', account: '3' }))).toEqual({
      result: 'ERROR',
      accountId: 3,
    });
  });

  it('ignores unknown callback values and invalid account ids', () => {
    expect(parseMailCallback(params({ result: 'UNKNOWN', account: '0' }))).toEqual({
      result: null,
      accountId: null,
    });
    expect(parseMailCallback(params({ result: 'connected', account: '01' }))).toEqual({
      result: null,
      accountId: null,
    });
    expect(parseMailCallback(params({ account: '-5' }))).toEqual({
      result: null,
      accountId: null,
    });
    expect(parseMailCallback(params({ account: 'abc' }))).toEqual({
      result: null,
      accountId: null,
    });
    expect(parseMailCallback(params({ account: ' 5 ' }))).toEqual({
      result: null,
      accountId: null,
    });
    expect(parseMailCallback(params({}))).toEqual({ result: null, accountId: null });
  });
});
