import type { Params } from '@angular/router';

import {
  ACCESS_LOG_TYPES,
  AUDIT_ACTIONS,
  AUDIT_ENTITY_TYPES,
  isAccessLogType,
  isValidAuditActionCode,
  type AccessLogType,
} from './audit-catalog';

export { ACCESS_LOG_TYPES, AUDIT_ACTIONS, AUDIT_ENTITY_TYPES };
export type { AccessLogType };

export const PAGE_SIZE_OPTIONS = [10, 20, 50, 100] as const;
export const DEFAULT_PAGE_SIZE = 20;
export const MAX_PAGE_SIZE = 100;

const MIN_PAGE_SIZE = 1;
const INTEGER_PATTERN = /^\d+$/;
const LOCAL_MINUTE_PATTERN = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})$/;

export type LogsTab = 'access' | 'audit';

export interface LogsQuery {
  readonly tab: LogsTab;
  readonly userId: number | null;
  readonly type: AccessLogType | null;
  readonly action: string | null;
  readonly from: string | null;
  readonly to: string | null;
  readonly page: number;
  readonly size: number;
}

export interface LogsFilters {
  readonly userId: number | null;
  readonly type: AccessLogType | null;
  readonly action: string | null;
  readonly from: string | null;
  readonly to: string | null;
}

export interface QueryParamReader {
  get(name: string): string | null;
}

export const DEFAULT_LOGS_QUERY: LogsQuery = {
  tab: 'access',
  userId: null,
  type: null,
  action: null,
  from: null,
  to: null,
  page: 0,
  size: DEFAULT_PAGE_SIZE,
};

function parseInteger(value: string | null): number | null {
  if (value === null || !INTEGER_PATTERN.test(value)) {
    return null;
  }
  const parsed = Number(value);
  return Number.isSafeInteger(parsed) ? parsed : null;
}

function parsePositiveInteger(value: string | null): number | null {
  const parsed = parseInteger(value);
  return parsed !== null && parsed >= 1 ? parsed : null;
}

function parsePage(value: string | null): number {
  const parsed = parseInteger(value);
  return parsed !== null && parsed >= 0 ? parsed : 0;
}

function parsePageSize(value: string | null): number {
  const parsed = parsePositiveInteger(value);
  return parsed !== null && parsed <= MAX_PAGE_SIZE && parsed >= MIN_PAGE_SIZE
    ? parsed
    : DEFAULT_PAGE_SIZE;
}

function parseInstant(value: string | null): string | null {
  if (value === null || value.trim().length === 0) {
    return null;
  }
  const millis = Date.parse(value);
  return Number.isNaN(millis) ? null : new Date(millis).toISOString();
}

function parseAction(value: string | null): string | null {
  return value !== null && isValidAuditActionCode(value) ? value : null;
}

function parseTab(value: string | null): LogsTab {
  return value === 'audit' ? 'audit' : 'access';
}

function normalizeUserId(value: number | null): number | null {
  return value !== null && Number.isSafeInteger(value) && value >= 1 ? value : null;
}

function normalizeRange(
  fromValue: string | null,
  toValue: string | null,
): { readonly from: string | null; readonly to: string | null } {
  let from = parseInstant(fromValue);
  let to = parseInstant(toValue);
  if (from !== null && to !== null && Date.parse(from) > Date.parse(to)) {
    from = null;
    to = null;
  }
  return { from, to };
}

export function parseLogsQuery(params: QueryParamReader): LogsQuery {
  const tab = parseTab(params.get('tab'));
  const rawType = params.get('type');
  const userId = parsePositiveInteger(params.get('userId'));
  const { from, to } = normalizeRange(params.get('from'), params.get('to'));

  return {
    tab,
    userId,
    type: tab === 'access' && isAccessLogType(rawType) ? rawType : null,
    action: tab === 'audit' ? parseAction(params.get('action')) : null,
    from,
    to,
    page: parsePage(params.get('page')),
    size: parsePageSize(params.get('size')),
  };
}

export function serializeLogsQuery(query: LogsQuery): Params {
  const params: Record<string, string> = {};

  if (query.tab !== 'access') {
    params['tab'] = query.tab;
  }
  if (query.userId !== null) {
    params['userId'] = String(query.userId);
  }
  if (query.tab === 'access' && query.type !== null) {
    params['type'] = query.type;
  }
  if (query.tab === 'audit' && query.action !== null) {
    params['action'] = query.action;
  }
  if (query.from !== null) {
    params['from'] = query.from;
  }
  if (query.to !== null) {
    params['to'] = query.to;
  }
  if (query.page !== 0) {
    params['page'] = String(query.page);
  }
  if (query.size !== DEFAULT_PAGE_SIZE) {
    params['size'] = String(query.size);
  }

  return params;
}

export function applyFilters(query: LogsQuery, filters: LogsFilters): LogsQuery {
  const { from, to } = normalizeRange(filters.from, filters.to);

  return {
    tab: query.tab,
    userId: normalizeUserId(filters.userId),
    type: query.tab === 'access' && isAccessLogType(filters.type) ? filters.type : null,
    action: query.tab === 'audit' ? parseAction(filters.action) : null,
    from,
    to,
    page: 0,
    size: query.size,
  };
}

export function clearFilters(query: LogsQuery): LogsQuery {
  return {
    tab: query.tab,
    userId: null,
    type: null,
    action: null,
    from: null,
    to: null,
    page: 0,
    size: query.size,
  };
}

export function switchTab(query: LogsQuery, tab: LogsTab): LogsQuery {
  return {
    tab,
    userId: query.userId,
    type: tab === 'access' ? query.type : null,
    action: tab === 'audit' ? query.action : null,
    from: query.from,
    to: query.to,
    page: 0,
    size: query.size,
  };
}

function parseLocalMinute(value: string): Date | null {
  const match = LOCAL_MINUTE_PATTERN.exec(value);
  if (match === null) {
    return null;
  }
  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  const hour = Number(match[4]);
  const minute = Number(match[5]);
  const date = new Date(0);
  date.setFullYear(year, month - 1, day);
  date.setHours(hour, minute, 0, 0);

  const isValid =
    date.getFullYear() === year &&
    date.getMonth() === month - 1 &&
    date.getDate() === day &&
    date.getHours() === hour &&
    date.getMinutes() === minute;
  return isValid ? date : null;
}

function pad(value: number, length = 2): string {
  return String(value).padStart(length, '0');
}

export function localMinuteStartToIso(value: string): string | null {
  const date = parseLocalMinute(value);
  return date === null ? null : date.toISOString();
}

export function localMinuteEndToIso(value: string): string | null {
  const date = parseLocalMinute(value);
  if (date === null) {
    return null;
  }
  date.setSeconds(59, 999);
  return date.toISOString();
}

export function isoToLocalMinute(iso: string | null): string {
  if (iso === null) {
    return '';
  }
  const millis = Date.parse(iso);
  if (Number.isNaN(millis)) {
    return '';
  }
  const date = new Date(millis);
  return `${pad(date.getFullYear(), 4)}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}
