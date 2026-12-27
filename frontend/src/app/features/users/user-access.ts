export type UserStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'DISABLED';
export type NormalizedUserStatus = UserStatus | 'UNKNOWN';
export type UserModuleRole = 'NO_ACCESS' | 'READER' | 'ADMIN';

export interface RoleOption {
  readonly value: UserModuleRole;
  readonly disabled: boolean;
  readonly labelKey: string;
}

export interface UserAllowedActions {
  readonly approve: boolean;
  readonly reject: boolean;
  readonly reopen: boolean;
  readonly disable: boolean;
  readonly enable: boolean;
}

const ROLE_ORDER: readonly UserModuleRole[] = ['NO_ACCESS', 'READER', 'ADMIN'];
const ROLE_RANK: Readonly<Record<UserModuleRole, number>> = {
  NO_ACCESS: 0,
  READER: 1,
  ADMIN: 2,
};
const USER_STATUSES: readonly UserStatus[] = [
  'PENDING',
  'APPROVED',
  'REJECTED',
  'DISABLED',
];

export function normalizeUserStatus(status: unknown): NormalizedUserStatus {
  if (typeof status === 'string' && (USER_STATUSES as readonly string[]).includes(status)) {
    return status as UserStatus;
  }
  return 'UNKNOWN';
}

export function normalizeModuleRole(role: unknown): UserModuleRole {
  return role === 'READER' || role === 'ADMIN' ? role : 'NO_ACCESS';
}

export function userStatusKey(status: unknown): string {
  return `users.statuses.${normalizeUserStatus(status)}`;
}

export function moduleRoleKey(role: unknown): string {
  return `users.roles.${normalizeModuleRole(role)}`;
}

export function roleOptionsFor(ownRole: unknown): readonly RoleOption[] {
  const normalizedOwnRole = normalizeModuleRole(ownRole);
  const ownRank = ROLE_RANK[normalizedOwnRole];
  return ROLE_ORDER.map((value) => ({
    value,
    disabled: ROLE_RANK[value] > ownRank,
    labelKey: moduleRoleKey(value),
  }));
}

export function roleOptionsForUser(
  moduleCode: string,
  ownRole: unknown,
  isSelf: boolean,
): readonly RoleOption[] {
  const options = roleOptionsFor(ownRole);
  if (!isSelf || moduleCode !== 'users') {
    return options;
  }
  return options.map((option) => ({
    ...option,
    disabled: option.disabled || option.value !== 'ADMIN',
  }));
}

export function allowedActions(status: unknown, isSelf: boolean): UserAllowedActions {
  const normalizedStatus = normalizeUserStatus(status);
  return {
    approve: normalizedStatus === 'PENDING',
    reject: normalizedStatus === 'PENDING',
    reopen: normalizedStatus === 'REJECTED',
    disable: normalizedStatus === 'APPROVED' && !isSelf,
    enable: normalizedStatus === 'DISABLED',
  };
}
