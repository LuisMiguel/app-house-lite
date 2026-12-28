import type { Params } from '@angular/router';

import {
  isoToLocalMinute,
  localMinuteEndToIso,
  localMinuteStartToIso,
} from '../logs/logs-query';
import type { QueryParamReader } from './mail-account';

export type { QueryParamReader };
export { isoToLocalMinute, localMinuteEndToIso, localMinuteStartToIso };

export const MAIL_MESSAGES_PAGE_SIZE_OPTIONS = [10, 20, 50] as const;
export const DEFAULT_MAIL_MESSAGES_PAGE_SIZE = 20;
export const MAX_MAIL_MESSAGES_PAGE_SIZE = 100;
export const MAX_MAIL_MESSAGES_SENDER_LENGTH = 500;
export const MAX_MAIL_MESSAGES_SUBJECT_LENGTH = 1000;

const MIN_PAGE_SIZE = 1;
const POSITIVE_INTEGER_PATTERN = /^[1-9]\d*$/;
const INTEGER_PATTERN = /^\d+$/;

export interface MailMessagesQuery {
  readonly accountId: number | null;
  readonly sender: string | null;
  readonly subject: string | null;
  readonly from: string | null;
  readonly to: string | null;
  readonly page: number;
  readonly size: number;
}

export interface MailMessagesFilters {
  readonly sender: string | null;
  readonly subject: string | null;
  readonly from: string | null;
  readonly to: string | null;
}

export interface MailMessagesApiQuery {
  readonly page: number;
  readonly size: number;
  readonly sender?: string;
  readonly subject?: string;
  readonly from?: string;
  readonly to?: string;
}

export const DEFAULT_MAIL_MESSAGES_QUERY: MailMessagesQuery = {
  accountId: null,
  sender: null,
  subject: null,
  from: null,
  to: null,
  page: 0,
  size: DEFAULT_MAIL_MESSAGES_PAGE_SIZE,
};

function parseInteger(value: string | null): number | null {
  if (value === null || !INTEGER_PATTERN.test(value)) {
    return null;
  }
  const parsed = Number(value);
  return Number.isSafeInteger(parsed) ? parsed : null;
}

function parsePositiveInteger(value: string | null): number | null {
  if (value === null || !POSITIVE_INTEGER_PATTERN.test(value)) {
    return null;
  }
  const parsed = Number(value);
  return Number.isSafeInteger(parsed) && parsed >= 1 ? parsed : null;
}

function normalizePage(value: number | null): number {
  return value !== null && Number.isSafeInteger(value) && value >= 0 ? value : 0;
}

function normalizePageSize(value: number | null): number {
  return value !== null &&
    Number.isSafeInteger(value) &&
    value >= MIN_PAGE_SIZE &&
    value <= MAX_MAIL_MESSAGES_PAGE_SIZE
    ? value
    : DEFAULT_MAIL_MESSAGES_PAGE_SIZE;
}

function parsePage(value: string | null): number {
  const parsed = parseInteger(value);
  return parsed !== null && parsed >= 0 ? parsed : 0;
}

function parsePageSize(value: string | null): number {
  const parsed = parsePositiveInteger(value);
  return parsed !== null &&
    parsed >= MIN_PAGE_SIZE &&
    parsed <= MAX_MAIL_MESSAGES_PAGE_SIZE
    ? parsed
    : DEFAULT_MAIL_MESSAGES_PAGE_SIZE;
}

function normalizeFilterText(value: string | null | undefined, maxLength: number): string | null {
  if (typeof value !== 'string') {
    return null;
  }
  const trimmed = value.trim();
  if (trimmed.length === 0 || trimmed.length > maxLength) {
    return null;
  }
  return trimmed;
}

function parseInstant(value: string | null | undefined): string | null {
  if (typeof value !== 'string' || value.trim().length === 0) {
    return null;
  }
  const millis = Date.parse(value);
  return Number.isNaN(millis) ? null : new Date(millis).toISOString();
}

function normalizeRange(
  fromValue: string | null | undefined,
  toValue: string | null | undefined,
): { readonly from: string | null; readonly to: string | null } {
  let from = parseInstant(fromValue);
  let to = parseInstant(toValue);
  if (from !== null && to !== null && Date.parse(from) > Date.parse(to)) {
    from = null;
    to = null;
  }
  return { from, to };
}

function normalizeAccountId(value: number | null | undefined): number | null {
  return typeof value === 'number' &&
    Number.isSafeInteger(value) &&
    value >= 1
    ? value
    : null;
}

export function parseMailMessagesQuery(params: QueryParamReader): MailMessagesQuery {
  const { from, to } = normalizeRange(params.get('from'), params.get('to'));
  return {
    accountId: parsePositiveInteger(params.get('account')),
    sender: normalizeFilterText(params.get('sender'), MAX_MAIL_MESSAGES_SENDER_LENGTH),
    subject: normalizeFilterText(params.get('subject'), MAX_MAIL_MESSAGES_SUBJECT_LENGTH),
    from,
    to,
    page: parsePage(params.get('page')),
    size: parsePageSize(params.get('size')),
  };
}

export function serializeMailMessagesQuery(query: MailMessagesQuery): Params {
  const params: Record<string, string> = {};
  if (query.accountId !== null) {
    params['account'] = String(query.accountId);
  }
  if (query.sender !== null) {
    params['sender'] = query.sender;
  }
  if (query.subject !== null) {
    params['subject'] = query.subject;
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
  if (query.size !== DEFAULT_MAIL_MESSAGES_PAGE_SIZE) {
    params['size'] = String(query.size);
  }
  return params;
}

export function applyMailMessagesFilters(
  query: MailMessagesQuery,
  filters: MailMessagesFilters,
): MailMessagesQuery {
  const { from, to } = normalizeRange(filters.from, filters.to);
  return {
    accountId: query.accountId,
    sender: normalizeFilterText(filters.sender, MAX_MAIL_MESSAGES_SENDER_LENGTH),
    subject: normalizeFilterText(filters.subject, MAX_MAIL_MESSAGES_SUBJECT_LENGTH),
    from,
    to,
    page: 0,
    size: query.size,
  };
}

export function clearMailMessagesFilters(query: MailMessagesQuery): MailMessagesQuery {
  return {
    accountId: query.accountId,
    sender: null,
    subject: null,
    from: null,
    to: null,
    page: 0,
    size: query.size,
  };
}

export function switchMailMessagesAccount(
  query: MailMessagesQuery,
  accountId: number | null,
): MailMessagesQuery {
  return {
    ...query,
    accountId: normalizeAccountId(accountId),
    page: 0,
  };
}

export function changeMailMessagesPage(
  query: MailMessagesQuery,
  page: number,
): MailMessagesQuery {
  return {
    ...query,
    page: normalizePage(page),
  };
}

export function changeMailMessagesPageSize(
  query: MailMessagesQuery,
  size: number,
): MailMessagesQuery {
  return {
    ...query,
    page: 0,
    size: normalizePageSize(size),
  };
}

export function hasMailMessagesFilters(
  query: Pick<MailMessagesQuery, 'sender' | 'subject' | 'from' | 'to'>,
): boolean {
  return (
    query.sender !== null ||
    query.subject !== null ||
    query.from !== null ||
    query.to !== null
  );
}

export function toMailMessagesApiQuery(query: MailMessagesQuery): MailMessagesApiQuery {
  const apiQuery: {
    page: number;
    size: number;
    sender?: string;
    subject?: string;
    from?: string;
    to?: string;
  } = {
    page: query.page,
    size: query.size,
  };
  if (query.sender !== null) {
    apiQuery.sender = query.sender;
  }
  if (query.subject !== null) {
    apiQuery.subject = query.subject;
  }
  if (query.from !== null) {
    apiQuery.from = query.from;
  }
  if (query.to !== null) {
    apiQuery.to = query.to;
  }
  return apiQuery;
}
