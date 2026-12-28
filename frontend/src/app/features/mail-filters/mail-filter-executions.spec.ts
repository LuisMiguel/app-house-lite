import type { MailFilterExecutionResponse } from '../../core/api/generated/models/mail-filter-execution-response';
import type { MailFilterRunResponse } from '../../core/api/generated/models/mail-filter-run-response';
import type { MailFilterSummary } from './mail-filter';
import {
  DEFAULT_MAIL_FILTER_PAGE_SIZE,
  MAIL_FILTER_EMPTY_VALUE_KEY,
  MAIL_FILTER_EXECUTION_STATUSES,
  MAIL_FILTER_EXECUTIONS_AUTO_REFRESH_MS,
  MAIL_FILTER_PAGE_SIZE_OPTIONS,
  MAIL_FILTER_RUN_RESULTS,
  MAIL_FILTER_RUN_TRIGGERS,
  hasActiveExecution,
  isReprocessableError,
  mailFilterExecutionCounters,
  mailFilterExecutionStatusKey,
  mailFilterExecutionStatusTone,
  mailFilterRunResultKey,
  mailFilterRunTriggerKey,
  normalizeExecutionPage,
  normalizeMailFilterExecution,
  normalizeMailFilterExecutions,
  normalizeMailFilterRun,
  normalizeMailFilterRuns,
  normalizeRunPage,
  parseFilterRouteId,
  resolveTotal,
  type MailFilterExecutionStatus,
} from './mail-filter-executions';

function rawExecution(
  overrides: Partial<MailFilterExecutionResponse> = {},
): MailFilterExecutionResponse {
  return {
    messageId: 42,
    filterId: 7,
    status: 'ERROR',
    attempts: 2,
    subject: '  Invoice 42  ',
    sender: '  billing@example.com  ',
    lastError: '  SMTP timeout  ',
    receivedAt: '2026-01-15T10:00:00+02:00',
    processedAt: '2026-01-15T10:05:00+02:00',
    lastAttemptAt: '2026-01-15T10:04:00+02:00',
    nextAttemptAt: '2026-01-15T10:15:00+02:00',
    ...overrides,
  };
}

function rawExecutionWith(overrides: Record<string, unknown>): MailFilterExecutionResponse {
  return { ...rawExecution(), ...overrides } as unknown as MailFilterExecutionResponse;
}

function rawRun(overrides: Partial<MailFilterRunResponse> = {}): MailFilterRunResponse {
  return {
    id: 99,
    filterId: 7,
    trigger: 'MANUAL',
    result: 'SUCCESS',
    processedCount: 12,
    errorCount: 1,
    actorId: 3,
    startedAt: '2026-01-15T10:00:00+02:00',
    finishedAt: '2026-01-15T10:01:00+02:00',
    ...overrides,
  };
}

function rawRunWith(overrides: Record<string, unknown>): MailFilterRunResponse {
  return { ...rawRun(), ...overrides } as unknown as MailFilterRunResponse;
}

describe('mail-filter-executions utilities', () => {
  describe('constants', () => {
    it('exposes documented statuses, triggers, results, refresh interval and page sizes', () => {
      expect(MAIL_FILTER_EXECUTION_STATUSES).toEqual([
        'PENDING',
        'PROCESSED',
        'ERROR',
        'FAILED',
      ]);
      expect(MAIL_FILTER_RUN_TRIGGERS).toEqual(['SCHEDULED', 'MANUAL']);
      expect(MAIL_FILTER_RUN_RESULTS).toEqual(['SUCCESS', 'PARTIAL', 'FAILED']);
      expect(MAIL_FILTER_EXECUTIONS_AUTO_REFRESH_MS).toBe(5000);
      expect(MAIL_FILTER_PAGE_SIZE_OPTIONS).toEqual([10, 20, 50]);
      expect(DEFAULT_MAIL_FILTER_PAGE_SIZE).toBe(20);
      expect(MAIL_FILTER_EMPTY_VALUE_KEY).toBe('mailFilters.values.empty');
    });
  });

  describe('execution normalization', () => {
    it('normalizes a valid execution, trimming text and converting dates and counters', () => {
      expect(normalizeMailFilterExecution(rawExecution())).toEqual({
        messageId: 42,
        filterId: 7,
        status: 'ERROR',
        attempts: 2,
        subject: 'Invoice 42',
        sender: 'billing@example.com',
        lastError: 'SMTP timeout',
        receivedAt: '2026-01-15T08:00:00.000Z',
        processedAt: '2026-01-15T08:05:00.000Z',
        lastAttemptAt: '2026-01-15T08:04:00.000Z',
        nextAttemptAt: '2026-01-15T08:15:00.000Z',
      });
    });

    it('rejects null, missing or invalid messageId and unknown statuses', () => {
      expect(normalizeMailFilterExecution(null)).toBeNull();
      expect(normalizeMailFilterExecution(undefined)).toBeNull();

      for (const messageId of [undefined, 0, -1, 1.5, '42', null]) {
        expect(
          normalizeMailFilterExecution(rawExecutionWith({ messageId })),
          `messageId ${String(messageId)}`,
        ).toBeNull();
      }
      for (const status of [undefined, null, 'UNKNOWN', 'pending', 1]) {
        expect(
          normalizeMailFilterExecution(rawExecutionWith({ status })),
          `status ${String(status)}`,
        ).toBeNull();
      }
    });

    it('accepts every known status and sanitizes optional fields', () => {
      for (const status of MAIL_FILTER_EXECUTION_STATUSES) {
        expect(normalizeMailFilterExecution(rawExecution({ status }))?.status).toBe(status);
      }

      expect(
        normalizeMailFilterExecution(
          rawExecutionWith({
            filterId: 0,
            attempts: -3,
            subject: '   ',
            sender: 42,
            lastError: null,
            receivedAt: 'not-a-date',
            processedAt: '',
            lastAttemptAt: 123,
            nextAttemptAt: undefined,
          }),
        ),
      ).toEqual({
        messageId: 42,
        filterId: null,
        status: 'ERROR',
        attempts: 0,
        subject: null,
        sender: null,
        lastError: null,
        receivedAt: null,
        processedAt: null,
        lastAttemptAt: null,
        nextAttemptAt: null,
      });
    });

    it('normalizes lists and drops invalid rows', () => {
      expect(normalizeMailFilterExecutions(null)).toEqual([]);
      expect(normalizeMailFilterExecutions(undefined)).toEqual([]);

      const result = normalizeMailFilterExecutions([
        rawExecution({ messageId: 1, status: 'PENDING' }),
        null,
        rawExecutionWith({ messageId: 2, status: 'BOGUS' }),
        rawExecution({ messageId: 3, status: 'PROCESSED' }),
        undefined,
      ]);

      expect(result.map((execution) => execution.messageId)).toEqual([1, 3]);
      expect(result.map((execution) => execution.status)).toEqual(['PENDING', 'PROCESSED']);
    });
  });

  describe('run normalization', () => {
    it('normalizes a valid run, dates and counters', () => {
      expect(normalizeMailFilterRun(rawRun())).toEqual({
        id: 99,
        filterId: 7,
        trigger: 'MANUAL',
        result: 'SUCCESS',
        processedCount: 12,
        errorCount: 1,
        actorId: 3,
        startedAt: '2026-01-15T08:00:00.000Z',
        finishedAt: '2026-01-15T08:01:00.000Z',
      });
    });

    it('rejects null, missing or invalid ids', () => {
      expect(normalizeMailFilterRun(null)).toBeNull();
      expect(normalizeMailFilterRun(undefined)).toBeNull();

      for (const id of [undefined, 0, -2, 1.5, '99']) {
        expect(normalizeMailFilterRun(rawRunWith({ id })), `id ${String(id)}`).toBeNull();
      }
    });

    it('accepts known triggers and results and nulls unknown values and invalid fields', () => {
      for (const trigger of MAIL_FILTER_RUN_TRIGGERS) {
        expect(normalizeMailFilterRun(rawRun({ trigger }))?.trigger).toBe(trigger);
      }
      for (const result of MAIL_FILTER_RUN_RESULTS) {
        expect(normalizeMailFilterRun(rawRun({ result }))?.result).toBe(result);
      }

      expect(
        normalizeMailFilterRun(
          rawRunWith({
            filterId: 0,
            trigger: 'CRON',
            result: 'UNKNOWN',
            processedCount: -1,
            errorCount: 1.5,
            actorId: '3',
            startedAt: 'bad-date',
            finishedAt: undefined,
          }),
        ),
      ).toEqual({
        id: 99,
        filterId: null,
        trigger: null,
        result: null,
        processedCount: 0,
        errorCount: 0,
        actorId: null,
        startedAt: null,
        finishedAt: null,
      });
    });

    it('normalizes lists and drops invalid rows', () => {
      expect(normalizeMailFilterRuns(null)).toEqual([]);
      expect(normalizeMailFilterRuns(undefined)).toEqual([]);

      const result = normalizeMailFilterRuns([
        rawRun({ id: 1, trigger: 'SCHEDULED' }),
        null,
        rawRunWith({ id: 0 }),
        rawRun({ id: 3, result: 'FAILED' }),
        undefined,
      ]);

      expect(result.map((run) => run.id)).toEqual([1, 3]);
      expect(result.map((run) => run.result)).toEqual(['SUCCESS', 'FAILED']);
    });
  });

  describe('page normalization', () => {
    it('resolves totals only from non-negative integers', () => {
      expect(resolveTotal(0, 5)).toBe(0);
      expect(resolveTotal(12, 5)).toBe(12);

      for (const invalid of [-1, 1.5, Number.NaN, Number.POSITIVE_INFINITY, '4', null, undefined]) {
        expect(resolveTotal(invalid, 5), String(invalid)).toBe(5);
      }
    });

    it('normalizes execution pages with defaults and content fallback', () => {
      expect(normalizeExecutionPage(null)).toEqual({
        content: [],
        page: 0,
        size: DEFAULT_MAIL_FILTER_PAGE_SIZE,
        totalElements: 0,
        totalPages: 0,
      });

      expect(
        normalizeExecutionPage({
          content: [rawExecution()],
          page: 2,
          size: 50,
          totalElements: 120,
          totalPages: 3,
        }),
      ).toMatchObject({
        content: [{ messageId: 42 }],
        page: 2,
        size: 50,
        totalElements: 120,
        totalPages: 3,
      });

      expect(
        normalizeExecutionPage({
          content: [rawExecution(), rawExecutionWith({ messageId: 0 })],
          page: -2,
          size: 0,
          totalElements: -1,
          totalPages: -3,
        }),
      ).toMatchObject({
        content: [{ messageId: 42 }],
        page: 0,
        size: DEFAULT_MAIL_FILTER_PAGE_SIZE,
        totalElements: 1,
        totalPages: 0,
      });
    });

    it('normalizes run pages with defaults and content fallback', () => {
      expect(normalizeRunPage(undefined)).toEqual({
        content: [],
        page: 0,
        size: DEFAULT_MAIL_FILTER_PAGE_SIZE,
        totalElements: 0,
        totalPages: 0,
      });

      expect(
        normalizeRunPage({
          content: [rawRun()],
          page: 1,
          size: 10,
          totalElements: 30,
          totalPages: 3,
        }),
      ).toMatchObject({
        content: [{ id: 99 }],
        page: 1,
        size: 10,
        totalElements: 30,
        totalPages: 3,
      });

      expect(
        normalizeRunPage({
          content: [rawRun(), rawRunWith({ id: 0 })],
          page: -1,
          size: -5,
          totalElements: 1.5,
          totalPages: -1,
        }),
      ).toMatchObject({
        content: [{ id: 99 }],
        page: 0,
        size: DEFAULT_MAIL_FILTER_PAGE_SIZE,
        totalElements: 1,
        totalPages: 0,
      });
    });
  });

  describe('labels and tones', () => {
    it('maps execution status keys and accessible tones', () => {
      for (const status of MAIL_FILTER_EXECUTION_STATUSES) {
        expect(mailFilterExecutionStatusKey(status)).toBe(`mailFilters.executions.status.${status}`);
      }
      expect(mailFilterExecutionStatusTone('PENDING')).toBe('warning');
      expect(mailFilterExecutionStatusTone('PROCESSED')).toBe('success');
      expect(mailFilterExecutionStatusTone('ERROR')).toBe('error');
      expect(mailFilterExecutionStatusTone('FAILED')).toBe('error');
    });

    it('maps trigger and result keys', () => {
      for (const trigger of MAIL_FILTER_RUN_TRIGGERS) {
        expect(mailFilterRunTriggerKey(trigger)).toBe(
          `mailFilters.executions.triggers.${trigger}`,
        );
      }
      for (const result of MAIL_FILTER_RUN_RESULTS) {
        expect(mailFilterRunResultKey(result)).toBe(
          `mailFilters.executions.results.${result}`,
        );
      }
    });
  });

  describe('helpers', () => {
    it('identifies reprocessable error statuses', () => {
      const expected: Record<MailFilterExecutionStatus, boolean> = {
        PENDING: false,
        PROCESSED: false,
        ERROR: true,
        FAILED: true,
      };

      for (const status of MAIL_FILTER_EXECUTION_STATUSES) {
        expect(isReprocessableError(status), status).toBe(expected[status]);
      }
    });

    it('parses only positive safe integer route ids', () => {
      expect(parseFilterRouteId('1')).toBe(1);
      expect(parseFilterRouteId('42')).toBe(42);
      expect(parseFilterRouteId('9007199254740991')).toBe(9007199254740991);

      for (const invalid of [
        null,
        undefined,
        '',
        ' ',
        '0',
        '01',
        '-1',
        '1.5',
        'abc',
        ' 7',
        '9007199254740992',
      ]) {
        expect(parseFilterRouteId(invalid), String(invalid)).toBeNull();
      }
    });

    it('detects active executions from the summary running flag', () => {
      expect(hasActiveExecution(null)).toBe(false);
      expect(hasActiveExecution(undefined)).toBe(false);
      expect(hasActiveExecution({})).toBe(false);
      expect(hasActiveExecution({ running: false })).toBe(false);
      expect(hasActiveExecution({ running: true })).toBe(true);
    });

    it('builds the four status counters reusing the summary values', () => {
      const summary: MailFilterSummary = {
        lastRunAt: null,
        running: false,
        pending: 2,
        processed: 5,
        error: 1,
        failed: 3,
      };

      expect(mailFilterExecutionCounters(summary)).toEqual([
        {
          status: 'PENDING',
          labelKey: 'mailFilters.executions.summary.counters.PENDING',
          value: 2,
        },
        {
          status: 'PROCESSED',
          labelKey: 'mailFilters.executions.summary.counters.PROCESSED',
          value: 5,
        },
        {
          status: 'ERROR',
          labelKey: 'mailFilters.executions.summary.counters.ERROR',
          value: 1,
        },
        {
          status: 'FAILED',
          labelKey: 'mailFilters.executions.summary.counters.FAILED',
          value: 3,
        },
      ]);
      expect(mailFilterExecutionCounters(null)).toEqual([
        {
          status: 'PENDING',
          labelKey: 'mailFilters.executions.summary.counters.PENDING',
          value: 0,
        },
        {
          status: 'PROCESSED',
          labelKey: 'mailFilters.executions.summary.counters.PROCESSED',
          value: 0,
        },
        {
          status: 'ERROR',
          labelKey: 'mailFilters.executions.summary.counters.ERROR',
          value: 0,
        },
        {
          status: 'FAILED',
          labelKey: 'mailFilters.executions.summary.counters.FAILED',
          value: 0,
        },
      ]);
    });
  });
});
