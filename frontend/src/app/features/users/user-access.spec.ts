import {
  allowedActions,
  moduleRoleKey,
  normalizeModuleRole,
  normalizeUserStatus,
  roleOptionsFor,
  roleOptionsForUser,
  userStatusKey,
} from './user-access';

describe('user-access', () => {
  it('normalizes statuses and roles with safe fallbacks', () => {
    expect(normalizeUserStatus('PENDING')).toBe('PENDING');
    expect(normalizeUserStatus('APPROVED')).toBe('APPROVED');
    expect(normalizeUserStatus('REJECTED')).toBe('REJECTED');
    expect(normalizeUserStatus('DISABLED')).toBe('DISABLED');
    expect(normalizeUserStatus('OTHER')).toBe('UNKNOWN');
    expect(normalizeUserStatus(undefined)).toBe('UNKNOWN');
    expect(normalizeUserStatus(42)).toBe('UNKNOWN');

    expect(normalizeModuleRole('NO_ACCESS')).toBe('NO_ACCESS');
    expect(normalizeModuleRole('READER')).toBe('READER');
    expect(normalizeModuleRole('ADMIN')).toBe('ADMIN');
    expect(normalizeModuleRole('SUPERUSER')).toBe('NO_ACCESS');
    expect(normalizeModuleRole(null)).toBe('NO_ACCESS');
  });

  it('builds i18n keys for statuses and roles', () => {
    expect(userStatusKey('PENDING')).toBe('users.statuses.PENDING');
    expect(userStatusKey('ACCEPTED')).toBe('users.statuses.UNKNOWN');
    expect(moduleRoleKey('ADMIN')).toBe('users.roles.ADMIN');
    expect(moduleRoleKey(undefined)).toBe('users.roles.NO_ACCESS');
  });

  it('enables only roles up to the own role', () => {
    expect(roleOptionsFor('NO_ACCESS')).toEqual([
      { value: 'NO_ACCESS', disabled: false, labelKey: 'users.roles.NO_ACCESS' },
      { value: 'READER', disabled: true, labelKey: 'users.roles.READER' },
      { value: 'ADMIN', disabled: true, labelKey: 'users.roles.ADMIN' },
    ]);
    expect(roleOptionsFor('READER')).toEqual([
      { value: 'NO_ACCESS', disabled: false, labelKey: 'users.roles.NO_ACCESS' },
      { value: 'READER', disabled: false, labelKey: 'users.roles.READER' },
      { value: 'ADMIN', disabled: true, labelKey: 'users.roles.ADMIN' },
    ]);
    expect(roleOptionsFor('ADMIN')).toEqual([
      { value: 'NO_ACCESS', disabled: false, labelKey: 'users.roles.NO_ACCESS' },
      { value: 'READER', disabled: false, labelKey: 'users.roles.READER' },
      { value: 'ADMIN', disabled: false, labelKey: 'users.roles.ADMIN' },
    ]);
  });

  it('treats a missing own role as NO_ACCESS', () => {
    expect(roleOptionsFor(undefined)).toEqual(roleOptionsFor('NO_ACCESS'));
    expect(roleOptionsFor('UNKNOWN')).toEqual(roleOptionsFor('NO_ACCESS'));
  });

  it('prevents reducing your own role in users while allowing other modules', () => {
    expect(roleOptionsForUser('users', 'ADMIN', true)).toEqual([
      { value: 'NO_ACCESS', disabled: true, labelKey: 'users.roles.NO_ACCESS' },
      { value: 'READER', disabled: true, labelKey: 'users.roles.READER' },
      { value: 'ADMIN', disabled: false, labelKey: 'users.roles.ADMIN' },
    ]);
    expect(roleOptionsForUser('groups', 'ADMIN', true)).toEqual(
      roleOptionsFor('ADMIN'),
    );
    expect(roleOptionsForUser('users', 'ADMIN', false)).toEqual(roleOptionsFor('ADMIN'));
    expect(roleOptionsForUser('users', 'READER', true).every((option) => option.disabled)).toBe(
      true,
    );
  });

  it('derives allowed actions from the status and self flag', () => {
    expect(allowedActions('PENDING', false)).toEqual({
      approve: true,
      reject: true,
      reopen: false,
      disable: false,
      enable: false,
    });
    expect(allowedActions('REJECTED', false)).toEqual({
      approve: false,
      reject: false,
      reopen: true,
      disable: false,
      enable: false,
    });
    expect(allowedActions('APPROVED', false)).toEqual({
      approve: false,
      reject: false,
      reopen: false,
      disable: true,
      enable: false,
    });
    expect(allowedActions('APPROVED', true)).toEqual({
      approve: false,
      reject: false,
      reopen: false,
      disable: false,
      enable: false,
    });
    expect(allowedActions('DISABLED', false)).toEqual({
      approve: false,
      reject: false,
      reopen: false,
      disable: false,
      enable: true,
    });
    expect(allowedActions('UNKNOWN', false)).toEqual({
      approve: false,
      reject: false,
      reopen: false,
      disable: false,
      enable: false,
    });
    expect(allowedActions(undefined, true).disable).toBe(false);
  });
});
