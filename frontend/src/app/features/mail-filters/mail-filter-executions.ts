import type { MailFilterExecutionPageResponse } from '../../core/api/generated/models/mail-filter-execution-page-response';
import type { MailFilterExecutionResponse } from '../../core/api/generated/models/mail-filter-execution-response';
import type { MailFilterRunPageResponse } from '../../core/api/generated/models/mail-filter-run-page-response';
import type { MailFilterRunResponse } from '../../core/api/generated/models/mail-filter-run-response';
import {
  DEFAULT_MAIL_FILTER_PAGE_SIZE,
  type MailFilterSummary,
} from './mail-filter';

export {
  DEFAULT_MAIL_FILTER_PAGE_SIZE,
  MAIL_FILTER_PAGE_SIZE_OPTIONS,
} from './mail-filter';

export const MAIL_FILTER_EXECUTION_STATUSES = [
  'PENDING',
  'PROCESSED',
  'ERROR',
  'FAILED',
] as const;
export type MailFilterExecutionStatus = (typeof MAIL_FILTER_EXECUTION_STATUSES)[number];
export type MailFilterExecutionStatusTone = 'warning' | 'success' | 'error';

export const MAIL_FILTER_RUN_TRIGGERS = ['SCHEDULED', 'MANUAL'] as const;
export type MailFilterRunTrigger = (typeof MAIL_FILTER_RUN_TRIGGERS)[number];

export const MAIL_FILTER_RUN_RESULTS = ['SUCCESS', 'PARTIAL', 'FAILED'] as const;
export type MailFilterRunResult = (typeof MAIL_FILTER_RUN_RESULTS)[number];

export const MAIL_FILTER_EXECUTIONS_AUTO_REFRESH_MS = 5000;
export const MAIL_FILTER_EMPTY_VALUE_KEY = 'mailFilters.values.empty';

export interface MailFilterExecution {
  readonly messageId: number;
  readonly filterId: number | null;
  readonly status: MailFilterExecutionStatus;
  readonly attempts: number;
  readonly subject: string | null;
  readonly sender: string | null;
  readonly lastError: string | null;
  readonly receivedAt: string | null;
  readonly processedAt: string | null;
  readonly lastAttemptAt: string | null;
  readonly nextAttemptAt: string | null;
}

export interface MailFilterRun {
  readonly id: number;
  readonly filterId: number | null;
  readonly trigger: MailFilterRunTrigger | null;
  readonly result: MailFilterRunResult | null;
  readonly processedCount: number;
  readonly errorCount: number;
  readonly actorId: number | null;
  readonly startedAt: string | null;
  readonly finishedAt: string | null;
}

export interface MailFilterExecutionPage {
  readonly content: readonly MailFilterExecution[];
  readonly page: number;
  readonly size: number;
  readonly totalElements: number;
  readonly totalPages: number;
}

export interface MailFilterRunPage {
  readonly content: readonly MailFilterRun[];
  readonly page: number;
  readonly size: number;
  readonly totalElements: number;
  readonly totalPages: number;
}

export interface MailFilterExecutionCounter {
  readonly status: MailFilterExecutionStatus;
  readonly labelKey: string;
  readonly value: number;
}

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

function normalizeIsoDate(value: unknown): string | null {
  const text = normalizeString(value);
  if (text === null) {
    return null;
  }
  const millis = Date.parse(text);
  return Number.isNaN(millis) ? null : new Date(millis).toISOString();
}

function normalizeCount(value: unknown): number {
  return isNonNegativeInteger(value) ? value : 0;
}

function isExecutionStatus(value: unknown): value is MailFilterExecutionStatus {
  return MAIL_FILTER_EXECUTION_STATUSES.some((status) => status === value);
}

function isRunTrigger(value: unknown): value is MailFilterRunTrigger {
  return MAIL_FILTER_RUN_TRIGGERS.some((trigger) => trigger === value);
}

function isRunResult(value: unknown): value is MailFilterRunResult {
  return MAIL_FILTER_RUN_RESULTS.some((result) => result === value);
}

export function normalizeMailFilterExecution(
  raw: MailFilterExecutionResponse | null | undefined,
): MailFilterExecution | null {
  if (raw === null || raw === undefined) {
    return null;
  }
  const messageId = raw.messageId;
  if (!isPositiveInteger(messageId)) {
    return null;
  }
  const status = raw.status;
  if (!isExecutionStatus(status)) {
    return null;
  }
  return {
    messageId,
    filterId: isPositiveInteger(raw.filterId) ? raw.filterId : null,
    status,
    attempts: normalizeCount(raw.attempts),
    subject: normalizeString(raw.subject),
    sender: normalizeString(raw.sender),
    lastError: normalizeString(raw.lastError),
    receivedAt: normalizeIsoDate(raw.receivedAt),
    processedAt: normalizeIsoDate(raw.processedAt),
    lastAttemptAt: normalizeIsoDate(raw.lastAttemptAt),
    nextAttemptAt: normalizeIsoDate(raw.nextAttemptAt),
  };
}

export function normalizeMailFilterExecutions(
  rawExecutions:
    | readonly (MailFilterExecutionResponse | null | undefined)[]
    | null
    | undefined,
): MailFilterExecution[] {
  if (!rawExecutions) {
    return [];
  }
  const executions: MailFilterExecution[] = [];
  for (const raw of rawExecutions) {
    const execution = normalizeMailFilterExecution(raw);
    if (execution !== null) {
      executions.push(execution);
    }
  }
  return executions;
}

export function normalizeMailFilterRun(
  raw: MailFilterRunResponse | null | undefined,
): MailFilterRun | null {
  if (raw === null || raw === undefined) {
    return null;
  }
  const id = raw.id;
  if (!isPositiveInteger(id)) {
    return null;
  }
  const trigger = raw.trigger;
  const result = raw.result;
  return {
    id,
    filterId: isPositiveInteger(raw.filterId) ? raw.filterId : null,
    trigger: isRunTrigger(trigger) ? trigger : null,
    result: isRunResult(result) ? result : null,
    processedCount: normalizeCount(raw.processedCount),
    errorCount: normalizeCount(raw.errorCount),
    actorId: isPositiveInteger(raw.actorId) ? raw.actorId : null,
    startedAt: normalizeIsoDate(raw.startedAt),
    finishedAt: normalizeIsoDate(raw.finishedAt),
  };
}

export function normalizeMailFilterRuns(
  rawRuns:
    | readonly (MailFilterRunResponse | null | undefined)[]
    | null
    | undefined,
): MailFilterRun[] {
  if (!rawRuns) {
    return [];
  }
  const runs: MailFilterRun[] = [];
  for (const raw of rawRuns) {
    const run = normalizeMailFilterRun(raw);
    if (run !== null) {
      runs.push(run);
    }
  }
  return runs;
}

export function resolveTotal(value: unknown, fallback: number): number {
  return isNonNegativeInteger(value) ? value : fallback;
}

export function normalizeExecutionPage(
  raw: MailFilterExecutionPageResponse | null | undefined,
): MailFilterExecutionPage {
  const content = normalizeMailFilterExecutions(raw?.content);
  const page = raw?.page;
  const size = raw?.size;
  return {
    content,
    page: normalizeCount(page),
    size: isPositiveInteger(size) ? size : DEFAULT_MAIL_FILTER_PAGE_SIZE,
    totalElements: resolveTotal(raw?.totalElements, content.length),
    totalPages: normalizeCount(raw?.totalPages),
  };
}

export function normalizeRunPage(
  raw: MailFilterRunPageResponse | null | undefined,
): MailFilterRunPage {
  const content = normalizeMailFilterRuns(raw?.content);
  const page = raw?.page;
  const size = raw?.size;
  return {
    content,
    page: normalizeCount(page),
    size: isPositiveInteger(size) ? size : DEFAULT_MAIL_FILTER_PAGE_SIZE,
    totalElements: resolveTotal(raw?.totalElements, content.length),
    totalPages: normalizeCount(raw?.totalPages),
  };
}

export function mailFilterExecutionStatusKey(status: MailFilterExecutionStatus): string {
  return `mailFilters.executions.status.${status}`;
}

export function mailFilterExecutionStatusTone(
  status: MailFilterExecutionStatus,
): MailFilterExecutionStatusTone {
  if (status === 'PROCESSED') {
    return 'success';
  }
  if (status === 'PENDING') {
    return 'warning';
  }
  return 'error';
}

export function mailFilterRunTriggerKey(trigger: MailFilterRunTrigger): string {
  return `mailFilters.executions.triggers.${trigger}`;
}

export function mailFilterRunResultKey(result: MailFilterRunResult): string {
  return `mailFilters.executions.results.${result}`;
}

export function isReprocessableError(status: MailFilterExecutionStatus): boolean {
  return status === 'ERROR' || status === 'FAILED';
}

export function parseFilterRouteId(raw: string | null | undefined): number | null {
  if (typeof raw !== 'string' || !/^[1-9]\d*$/.test(raw)) {
    return null;
  }
  const parsed = Number(raw);
  return Number.isSafeInteger(parsed) && parsed > 0 ? parsed : null;
}

export function hasActiveExecution(
  summary: { readonly running?: boolean } | null | undefined,
): boolean {
  return summary?.running === true;
}

function counterKey(status: MailFilterExecutionStatus): string {
  return `mailFilters.executions.summary.counters.${status}`;
}

export function mailFilterExecutionCounters(
  summary: MailFilterSummary | null | undefined,
): readonly MailFilterExecutionCounter[] {
  return [
    { status: 'PENDING', labelKey: counterKey('PENDING'), value: summary?.pending ?? 0 },
    {
      status: 'PROCESSED',
      labelKey: counterKey('PROCESSED'),
      value: summary?.processed ?? 0,
    },
    { status: 'ERROR', labelKey: counterKey('ERROR'), value: summary?.error ?? 0 },
    { status: 'FAILED', labelKey: counterKey('FAILED'), value: summary?.failed ?? 0 },
  ];
}
