import { HttpErrorResponse } from '@angular/common/http';

import type { MailFilterAccountOptionResponse } from '../../core/api/generated/models/mail-filter-account-option-response';
import type { MailFilterCriteriaDto } from '../../core/api/generated/models/mail-filter-criteria-dto';
import type { MailFilterMatchMessageResponse } from '../../core/api/generated/models/mail-filter-match-message-response';
import type { MailFilterResponse } from '../../core/api/generated/models/mail-filter-response';
import type { MailFilterSummaryResponse } from '../../core/api/generated/models/mail-filter-summary-response';
import {
  attachmentStateFromHasAttachment,
  criteriaFromDto,
  criteriaToDto,
  DEFAULT_MIN_PERIODICITY_MINUTES,
  DEFAULT_REGEX_MAX_LENGTH,
  extractMailFilterErrorCode,
  hasAttachmentFromAttachmentState,
  hasHistory,
  MAIL_FILTER_ATTACHMENT_FILENAME_MAX_LENGTH,
  MAIL_FILTER_ATTACHMENT_MIME_TYPE_MAX_LENGTH,
  MAIL_FILTER_SENDER_MAX_LENGTH,
  MAIL_FILTER_SUBJECT_MAX_LENGTH,
  mailFilterAttachmentStateKey,
  mailFilterCriterionModeKey,
  mailFilterErrorKey,
  mailFilterExecutionsUrl,
  mailFilterProcessorKey,
  mailFilterStatus,
  mailFilterStatusKey,
  mailFilterStatusTone,
  mailFilterVersionKey,
  normalizeMailFilter,
  normalizeMailFilterAccountOption,
  normalizeMailFilterAccountOptions,
  normalizeMailFilterCriteria,
  normalizeMailFilterLimits,
  normalizeMailFilterMatchMessage,
  normalizeMailFilterMatches,
  normalizeMailFilterSummary,
  normalizeMailFilters,
  periodicityFromMinutes,
  periodicityLabel,
  periodicityToMinutes,
  periodicityUnitKey,
  validateMailFilterCriteria,
  validateMailFilterPeriodicity,
  type MailFilterCriteria,
  type MailFilterLimits,
  type MailFilterPeriodicityUnit,
} from './mail-filter';

const LIMITS: MailFilterLimits = {
  minPeriodicityMinutes: 5,
  regexMaxLength: 200,
};

function criteria(overrides: Partial<MailFilterCriteria> = {}): MailFilterCriteria {
  return {
    sender: null,
    subject: null,
    hasAttachment: null,
    attachmentFilename: null,
    attachmentMimeType: null,
    receivedFrom: null,
    ...overrides,
  };
}

function rawFilter(overrides: Partial<MailFilterResponse> = {}): MailFilterResponse {
  return {
    id: 7,
    name: ' Invoice filter ',
    description: ' Keeps invoices ',
    accountId: 5,
    groupId: 2,
    criteria: {
      sender: { mode: 'CONTAINS', value: ' billing@example.com ' },
      subject: { mode: 'REGEX', value: ' ^Invoice' },
      hasAttachment: true,
      attachment: {
        filename: { mode: 'CONTAINS', value: ' .pdf ' },
        mimeType: { mode: 'EQUALS', value: 'application/pdf' },
      },
      receivedFrom: '2026-01-15T10:00:00+02:00',
    },
    processorCode: ' INVOICE ',
    hasProcessorPassword: true,
    periodicityMinutes: 60,
    active: true,
    createdAt: '2026-01-15T10:00:00+02:00',
    version: 3,
    ...overrides,
  };
}

function rawSummary(
  overrides: Partial<MailFilterSummaryResponse> = {},
): MailFilterSummaryResponse {
  return {
    lastRunAt: undefined,
    running: false,
    pending: 0,
    processed: 0,
    error: 0,
    failed: 0,
    ...overrides,
  };
}

describe('mail-filter utilities', () => {
  describe('limits', () => {
    it('keeps valid configured limits', () => {
      expect(normalizeMailFilterLimits({ minPeriodicityMinutes: 15, regexMaxLength: 80 })).toEqual({
        minPeriodicityMinutes: 15,
        regexMaxLength: 80,
      });
    });

    it('falls back to documented defaults when limits are missing or invalid', () => {
      expect(normalizeMailFilterLimits(null)).toEqual({
        minPeriodicityMinutes: DEFAULT_MIN_PERIODICITY_MINUTES,
        regexMaxLength: DEFAULT_REGEX_MAX_LENGTH,
      });
      expect(normalizeMailFilterLimits({})).toEqual({
        minPeriodicityMinutes: 5,
        regexMaxLength: 200,
      });
      expect(
        normalizeMailFilterLimits({ minPeriodicityMinutes: 0, regexMaxLength: -1 }),
      ).toEqual({
        minPeriodicityMinutes: 5,
        regexMaxLength: 200,
      });
      expect(
        normalizeMailFilterLimits({ minPeriodicityMinutes: 1.5, regexMaxLength: 1.2 }),
      ).toEqual({
        minPeriodicityMinutes: 5,
        regexMaxLength: 200,
      });
    });
  });

  describe('criteria normalization and conversion', () => {
    it('normalizes criteria from a DTO, trimming values and falling back on unsupported modes', () => {
      const normalized = normalizeMailFilterCriteria({
        sender: { mode: 'REGEX', value: '  sender@example.com  ' },
        subject: { mode: 'CONTAINS', value: '  invoice  ' },
        hasAttachment: false,
        attachment: {
          filename: { mode: 'REGEX', value: '  file.pdf  ' },
          mimeType: { mode: 'CONTAINS', value: '  application/pdf  ' },
        },
        receivedFrom: '2026-01-15T10:00:00+02:00',
      });

      expect(normalized).toEqual({
        sender: { mode: 'EQUALS', value: 'sender@example.com' },
        subject: { mode: 'CONTAINS', value: 'invoice' },
        hasAttachment: false,
        attachmentFilename: { mode: 'EQUALS', value: 'file.pdf' },
        attachmentMimeType: { mode: 'CONTAINS', value: 'application/pdf' },
        receivedFrom: '2026-01-15T08:00:00.000Z',
      });
    });

    it('drops blank criteria values and invalid dates', () => {
      expect(
        normalizeMailFilterCriteria({
          sender: { mode: 'CONTAINS', value: '   ' },
          subject: { mode: 'REGEX', value: '' },
          receivedFrom: 'not-a-date',
        }),
      ).toEqual(criteria());
      expect(normalizeMailFilterCriteria(null)).toEqual(criteria());
      expect(normalizeMailFilterCriteria(undefined)).toEqual(criteria());
    });

    it('exposes criteriaFromDto as a bidirectional DTO reader', () => {
      const dto: MailFilterCriteriaDto = {
        sender: { mode: 'EQUALS', value: 'a@example.com' },
        hasAttachment: true,
      };
      expect(criteriaFromDto(dto)).toEqual(
        criteria({
          sender: { mode: 'EQUALS', value: 'a@example.com' },
          hasAttachment: true,
        }),
      );
    });

    it('serializes only criteria with value and omits blank fields', () => {
      const dto = criteriaToDto(
        criteria({
          sender: { mode: 'CONTAINS', value: '  a@example.com  ' },
          subject: { mode: 'REGEX', value: '   ' },
          hasAttachment: true,
          attachmentFilename: { mode: 'CONTAINS', value: '  invoice  ' },
          attachmentMimeType: { mode: 'EQUALS', value: '' },
        }),
      );

      expect(dto).toEqual({
        sender: { mode: 'CONTAINS', value: 'a@example.com' },
        hasAttachment: true,
        attachment: {
          filename: { mode: 'CONTAINS', value: 'invoice' },
        },
      });
    });

    it('never sends attachment criteria when hasAttachment is false', () => {
      const dto = criteriaToDto(
        criteria({
          hasAttachment: false,
          attachmentFilename: { mode: 'CONTAINS', value: 'invoice.pdf' },
          attachmentMimeType: { mode: 'EQUALS', value: 'application/pdf' },
        }),
      );

      expect(dto).toEqual({ hasAttachment: false });
    });

    it('sends attachment criteria without hasAttachment when the state is indifferent', () => {
      const dto = criteriaToDto(
        criteria({
          attachmentFilename: { mode: 'CONTAINS', value: 'invoice' },
          attachmentMimeType: { mode: 'CONTAINS', value: 'pdf' },
        }),
      );

      expect(dto).toEqual({
        attachment: {
          filename: { mode: 'CONTAINS', value: 'invoice' },
          mimeType: { mode: 'CONTAINS', value: 'pdf' },
        },
      });
    });

    it('converts local datetime input to ISO and keeps ISO instants', () => {
      const local = '2026-01-15T10:30';
      const localIso = new Date(2026, 0, 15, 10, 30, 0, 0).toISOString();

      expect(criteriaToDto(criteria({ receivedFrom: local })).receivedFrom).toBe(localIso);
      expect(
        criteriaToDto(criteria({ receivedFrom: '2026-01-15T10:00:00+02:00' })).receivedFrom,
      ).toBe('2026-01-15T08:00:00.000Z');
    });

    it('omits invalid or blank receivedFrom values', () => {
      expect(criteriaToDto(criteria({ receivedFrom: '   ' }))).toEqual({});
      expect(criteriaToDto(criteria({ receivedFrom: 'not-a-date' }))).toEqual({});
    });
  });

  describe('criteria validation', () => {
    it('requires at least one non-blank criterion', () => {
      const blank = validateMailFilterCriteria(
        criteria({
          sender: { mode: 'CONTAINS', value: '   ' },
          subject: { mode: 'REGEX', value: '' },
        }),
        LIMITS,
      );

      expect(blank.hasAnyCriterion).toBe(false);
      expect(blank.valid).toBe(false);
      expect(blank.sender).toBeNull();
      expect(blank.subject).toBeNull();
    });

    it('accepts each kind of individual criterion', () => {
      expect(
        validateMailFilterCriteria(
          criteria({ sender: { mode: 'EQUALS', value: 'a@example.com' } }),
          LIMITS,
        ).valid,
      ).toBe(true);
      expect(
        validateMailFilterCriteria(
          criteria({ subject: { mode: 'REGEX', value: '^Invoice \\d+$' } }),
          LIMITS,
        ).subject,
      ).toBeNull();
      expect(validateMailFilterCriteria(criteria({ hasAttachment: false }), LIMITS).valid).toBe(
        true,
      );
      expect(
        validateMailFilterCriteria(
          criteria({ attachmentMimeType: { mode: 'CONTAINS', value: 'pdf' } }),
          LIMITS,
        ).valid,
      ).toBe(true);
      expect(
        validateMailFilterCriteria(
          criteria({ receivedFrom: '2026-01-15T10:00:00.000Z' }),
          LIMITS,
        ).valid,
      ).toBe(true);
    });

    it('flags values exceeding each maximum length', () => {
      expect(
        validateMailFilterCriteria(
          criteria({
            sender: {
              mode: 'CONTAINS',
              value: 'a'.repeat(MAIL_FILTER_SENDER_MAX_LENGTH + 1),
            },
          }),
          LIMITS,
        ).sender,
      ).toBe('tooLong');
      expect(
        validateMailFilterCriteria(
          criteria({
            subject: {
              mode: 'CONTAINS',
              value: 'a'.repeat(MAIL_FILTER_SUBJECT_MAX_LENGTH + 1),
            },
          }),
          LIMITS,
        ).subject,
      ).toBe('tooLong');
      expect(
        validateMailFilterCriteria(
          criteria({
            attachmentFilename: {
              mode: 'CONTAINS',
              value: 'a'.repeat(MAIL_FILTER_ATTACHMENT_FILENAME_MAX_LENGTH + 1),
            },
          }),
          LIMITS,
        ).attachmentFilename,
      ).toBe('tooLong');
      expect(
        validateMailFilterCriteria(
          criteria({
            attachmentMimeType: {
              mode: 'EQUALS',
              value: 'a'.repeat(MAIL_FILTER_ATTACHMENT_MIME_TYPE_MAX_LENGTH + 1),
            },
          }),
          LIMITS,
        ).attachmentMimeType,
      ).toBe('tooLong');
    });

    it('flags invalid regex and regex exceeding the configured maximum before compiling', () => {
      expect(
        validateMailFilterCriteria(
          criteria({ subject: { mode: 'REGEX', value: '([' } }),
          LIMITS,
        ).subject,
      ).toBe('invalid');

      const longInvalidRegex = '[' + 'a'.repeat(10);
      expect(
        validateMailFilterCriteria(
          criteria({ subject: { mode: 'REGEX', value: longInvalidRegex } }),
          { minPeriodicityMinutes: 5, regexMaxLength: 5 },
        ).subject,
      ).toBe('tooLong');
    });

    it('rejects regex mode on fields that do not support it', () => {
      const result = validateMailFilterCriteria(
        criteria({
          sender: { mode: 'REGEX', value: 'a@example.com' },
          attachmentFilename: { mode: 'REGEX', value: 'invoice.pdf' },
        }),
        LIMITS,
      );

      expect(result.sender).toBe('invalid');
      expect(result.attachmentFilename).toBe('invalid');
      expect(result.valid).toBe(false);
    });

    it('rejects attachment criteria combined with hasAttachment=false', () => {
      const result = validateMailFilterCriteria(
        criteria({
          hasAttachment: false,
          attachmentFilename: { mode: 'CONTAINS', value: 'invoice' },
        }),
        LIMITS,
      );

      expect(result.attachmentConflict).toBe(true);
      expect(result.valid).toBe(false);
    });
  });

  describe('periodicity', () => {
    it('converts minutes, hours and days with safe integer arithmetic', () => {
      expect(periodicityToMinutes({ value: 30, unit: 'MINUTES' })).toBe(30);
      expect(periodicityToMinutes({ value: 2, unit: 'HOURS' })).toBe(120);
      expect(periodicityToMinutes({ value: 3, unit: 'DAYS' })).toBe(4320);
    });

    it('rejects empty, non-positive, decimal, unsafe or unknown periodicity', () => {
      expect(periodicityToMinutes({ value: null, unit: 'MINUTES' })).toBeNull();
      expect(periodicityToMinutes({ value: 0, unit: 'MINUTES' })).toBeNull();
      expect(periodicityToMinutes({ value: -2, unit: 'HOURS' })).toBeNull();
      expect(periodicityToMinutes({ value: 1.5, unit: 'HOURS' })).toBeNull();
      expect(
        periodicityToMinutes({
          value: Number.MAX_SAFE_INTEGER,
          unit: 'DAYS',
        }),
      ).toBeNull();
      expect(
        periodicityToMinutes({
          value: 1,
          unit: 'WEEKS' as MailFilterPeriodicityUnit,
        }),
      ).toBeNull();
    });

    it('initializes edit values in the largest exact unit', () => {
      expect(periodicityFromMinutes(1440)).toEqual({ value: 1, unit: 'DAYS' });
      expect(periodicityFromMinutes(2880)).toEqual({ value: 2, unit: 'DAYS' });
      expect(periodicityFromMinutes(60)).toEqual({ value: 1, unit: 'HOURS' });
      expect(periodicityFromMinutes(120)).toEqual({ value: 2, unit: 'HOURS' });
      expect(periodicityFromMinutes(90)).toEqual({ value: 90, unit: 'MINUTES' });
      expect(periodicityFromMinutes(null)).toEqual({ value: null, unit: 'MINUTES' });
      expect(periodicityFromMinutes(0)).toEqual({ value: null, unit: 'MINUTES' });
      expect(periodicityFromMinutes(-60)).toEqual({ value: null, unit: 'MINUTES' });
      expect(periodicityFromMinutes(1.5)).toEqual({ value: null, unit: 'MINUTES' });
    });

    it('validates required, invalid and minimum periodicity', () => {
      const limits = { minPeriodicityMinutes: 15, regexMaxLength: 200 };

      expect(validateMailFilterPeriodicity({ value: null, unit: 'MINUTES' }, limits)).toBe(
        'required',
      );
      expect(validateMailFilterPeriodicity({ value: 0, unit: 'MINUTES' }, limits)).toBe(
        'invalid',
      );
      expect(validateMailFilterPeriodicity({ value: 1.5, unit: 'MINUTES' }, limits)).toBe(
        'invalid',
      );
      expect(validateMailFilterPeriodicity({ value: 14, unit: 'MINUTES' }, limits)).toBe(
        'tooSmall',
      );
      expect(validateMailFilterPeriodicity({ value: 1, unit: 'HOURS' }, limits)).toBeNull();
      expect(validateMailFilterPeriodicity({ value: 15, unit: 'MINUTES' }, limits)).toBeNull();
    });

    it('formats legible periodicity labels', () => {
      expect(periodicityLabel(null)).toEqual({
        key: 'mailFilters.values.empty',
        params: {},
      });
      expect(periodicityLabel(1)).toEqual({
        key: 'mailFilters.periodicity.everyMinute',
        params: {},
      });
      expect(periodicityLabel(5)).toEqual({
        key: 'mailFilters.periodicity.everyMinutes',
        params: { count: 5 },
      });
      expect(periodicityLabel(60)).toEqual({
        key: 'mailFilters.periodicity.everyHour',
        params: {},
      });
      expect(periodicityLabel(120)).toEqual({
        key: 'mailFilters.periodicity.everyHours',
        params: { count: 2 },
      });
      expect(periodicityLabel(1440)).toEqual({
        key: 'mailFilters.periodicity.everyDay',
        params: {},
      });
      expect(periodicityLabel(2880)).toEqual({
        key: 'mailFilters.periodicity.everyDays',
        params: { count: 2 },
      });
      expect(periodicityLabel(90)).toEqual({
        key: 'mailFilters.periodicity.everyMinutes',
        params: { count: 90 },
      });
    });

    it('returns translation keys for periodicity units', () => {
      expect(periodicityUnitKey('MINUTES')).toBe('mailFilters.periodicity.units.MINUTES');
      expect(periodicityUnitKey('HOURS')).toBe('mailFilters.periodicity.units.HOURS');
      expect(periodicityUnitKey('DAYS')).toBe('mailFilters.periodicity.units.DAYS');
    });
  });

  describe('processor labels', () => {
    it('returns translation keys for known processor codes', () => {
      expect(mailFilterProcessorKey('IBERDROLA_ELECTRICITY_BILL')).toBe(
        'mailFilters.processors.IBERDROLA_ELECTRICITY_BILL',
      );
      expect(mailFilterProcessorKey(' AQUALIA_WATER_BILL ')).toBe(
        'mailFilters.processors.AQUALIA_WATER_BILL',
      );
    });

    it('returns null for unknown or empty processor codes', () => {
      expect(mailFilterProcessorKey('EXAMPLE_LIGHT_INVOICE')).toBeNull();
      expect(mailFilterProcessorKey('iberdrola_electricity_bill')).toBeNull();
      expect(mailFilterProcessorKey('')).toBeNull();
      expect(mailFilterProcessorKey('   ')).toBeNull();
      expect(mailFilterProcessorKey(null)).toBeNull();
      expect(mailFilterProcessorKey(undefined)).toBeNull();
    });
  });

  describe('filters normalization', () => {
    it('normalizes a full filter response', () => {
      expect(normalizeMailFilter(rawFilter())).toEqual({
        id: 7,
        name: 'Invoice filter',
        description: 'Keeps invoices',
        accountId: 5,
        groupId: 2,
        criteria: {
          sender: { mode: 'CONTAINS', value: 'billing@example.com' },
          subject: { mode: 'REGEX', value: '^Invoice' },
          hasAttachment: true,
          attachmentFilename: { mode: 'CONTAINS', value: '.pdf' },
          attachmentMimeType: { mode: 'EQUALS', value: 'application/pdf' },
          receivedFrom: '2026-01-15T08:00:00.000Z',
        },
        processorCode: 'INVOICE',
        hasProcessorPassword: true,
        periodicityMinutes: 60,
        active: true,
        createdAt: '2026-01-15T08:00:00.000Z',
        version: 3,
      });
    });

    it('degrades optional fields and invalid dates', () => {
      const normalized = normalizeMailFilter(
        rawFilter({
          name: '   ',
          description: '   ',
          accountId: 0,
          groupId: -1,
          criteria: undefined,
          processorCode: undefined,
          hasProcessorPassword: undefined,
          periodicityMinutes: 0,
          active: undefined,
          createdAt: 'bad-date',
          version: -1,
        }),
      );

      expect(normalized).toEqual({
        id: 7,
        name: '',
        description: null,
        accountId: null,
        groupId: null,
        criteria: criteria(),
        processorCode: '',
        hasProcessorPassword: false,
        periodicityMinutes: null,
        active: false,
        createdAt: null,
        version: null,
      });
    });

    it('discards filters without a valid positive integer id', () => {
      expect(normalizeMailFilter(null)).toBeNull();
      expect(normalizeMailFilter(undefined)).toBeNull();
      expect(normalizeMailFilter(rawFilter({ id: 0 }))).toBeNull();
      expect(normalizeMailFilter(rawFilter({ id: -1 }))).toBeNull();
      expect(normalizeMailFilter(rawFilter({ id: 1.5 }))).toBeNull();
      expect(
        normalizeMailFilters([rawFilter({ id: 1 }), null, rawFilter({ id: 0 }), rawFilter({ id: 2 })]),
      ).toHaveLength(2);
      expect(normalizeMailFilters(null)).toEqual([]);
    });
  });

  describe('account options and matches', () => {
    it('normalizes account options and discards invalid ids', () => {
      const raw: MailFilterAccountOptionResponse = {
        id: 5,
        name: ' Support ',
        groupId: 2,
        groupName: ' Ops ',
      };
      expect(normalizeMailFilterAccountOption(raw)).toEqual({
        id: 5,
        name: 'Support',
        groupId: 2,
        groupName: 'Ops',
      });
      expect(normalizeMailFilterAccountOption({ id: 0 })).toBeNull();
      expect(normalizeMailFilterAccountOption(null)).toBeNull();
      expect(
        normalizeMailFilterAccountOption({ id: 6, name: ' ', groupId: 0, groupName: ' ' }),
      ).toEqual({ id: 6, name: '', groupId: null, groupName: null });
      expect(normalizeMailFilterAccountOptions([raw, null, { id: -2 }])).toHaveLength(1);
      expect(normalizeMailFilterAccountOptions(null)).toEqual([]);
    });

    it('normalizes matching messages without exposing snippet', () => {
      const raw: MailFilterMatchMessageResponse = {
        id: 9,
        accountId: 5,
        threadId: ' thread ',
        sender: ' sender@example.com ',
        subject: ' Subject ',
        receivedAt: '2026-01-15T10:00:00+02:00',
        readAt: 'invalid',
        hasAttachments: true,
        snippet: 'SECRET SNIPPET SHOULD NOT LEAK',
      };

      const normalized = normalizeMailFilterMatchMessage(raw);
      expect(normalized).toEqual({
        id: 9,
        accountId: 5,
        threadId: 'thread',
        sender: 'sender@example.com',
        subject: 'Subject',
        receivedAt: '2026-01-15T08:00:00.000Z',
        readAt: null,
        hasAttachments: true,
      });
      expect(normalized).not.toHaveProperty('snippet');
      expect(normalizeMailFilterMatchMessage({ id: 0 })).toBeNull();
      expect(normalizeMailFilterMatchMessage(null)).toBeNull();
      expect(
        normalizeMailFilterMatches([raw, null, { id: -1 }]),
      ).toHaveLength(1);
      expect(normalizeMailFilterMatches(null)).toEqual([]);
    });
  });

  describe('summary and history', () => {
    it('normalizes summary defaults', () => {
      expect(normalizeMailFilterSummary(null)).toEqual({
        lastRunAt: null,
        running: false,
        pending: 0,
        processed: 0,
        error: 0,
        failed: 0,
      });
      expect(normalizeMailFilterSummary(rawSummary())).toEqual({
        lastRunAt: null,
        running: false,
        pending: 0,
        processed: 0,
        error: 0,
        failed: 0,
      });
      expect(
        normalizeMailFilterSummary({
          lastRunAt: '2026-01-15T10:00:00+02:00',
          running: true,
          pending: 1,
          processed: 2,
          error: 3,
          failed: 4,
        }),
      ).toEqual({
        lastRunAt: '2026-01-15T08:00:00.000Z',
        running: true,
        pending: 1,
        processed: 2,
        error: 3,
        failed: 4,
      });
      expect(
        normalizeMailFilterSummary({
          lastRunAt: 'bad',
          running: 'yes' as unknown as boolean,
          pending: -1,
          processed: 1.5,
          error: Number.MAX_SAFE_INTEGER + 1,
        }),
      ).toEqual({
        lastRunAt: null,
        running: false,
        pending: 0,
        processed: 0,
        error: 0,
        failed: 0,
      });
    });

    it('detects history when lastRunAt, running or any counter is present', () => {
      expect(hasHistory(null)).toBe(false);
      expect(hasHistory(undefined)).toBe(false);
      expect(hasHistory(normalizeMailFilterSummary(rawSummary()))).toBe(false);
      expect(hasHistory(normalizeMailFilterSummary(rawSummary({ lastRunAt: '2026-01-15T10:00:00Z' })))).toBe(
        true,
      );
      expect(hasHistory(normalizeMailFilterSummary(rawSummary({ running: true })))).toBe(true);
      expect(hasHistory(normalizeMailFilterSummary(rawSummary({ pending: 1 })))).toBe(true);
      expect(hasHistory(normalizeMailFilterSummary(rawSummary({ processed: 1 })))).toBe(true);
      expect(hasHistory(normalizeMailFilterSummary(rawSummary({ error: 1 })))).toBe(true);
      expect(hasHistory(normalizeMailFilterSummary(rawSummary({ failed: 1 })))).toBe(true);
    });
  });

  describe('presentation helpers', () => {
    it('maps filter status to translation keys and tones', () => {
      expect(mailFilterStatus(true)).toBe('active');
      expect(mailFilterStatus(false)).toBe('inactive');
      expect(mailFilterStatusKey(true)).toBe('mailFilters.status.active');
      expect(mailFilterStatusKey(false)).toBe('mailFilters.status.inactive');
      expect(mailFilterStatusTone(true)).toBe('success');
      expect(mailFilterStatusTone(false)).toBe('muted');
    });

    it('maps criterion modes, attachment states and periodicity units to keys', () => {
      expect(mailFilterCriterionModeKey('EQUALS')).toBe('mailFilters.criteria.mode.EQUALS');
      expect(mailFilterCriterionModeKey('CONTAINS')).toBe(
        'mailFilters.criteria.mode.CONTAINS',
      );
      expect(mailFilterCriterionModeKey('REGEX')).toBe('mailFilters.criteria.mode.REGEX');
      expect(mailFilterAttachmentStateKey('ANY')).toBe(
        'mailFilters.criteria.attachmentState.ANY',
      );
      expect(mailFilterAttachmentStateKey('YES')).toBe(
        'mailFilters.criteria.attachmentState.YES',
      );
      expect(mailFilterAttachmentStateKey('NO')).toBe(
        'mailFilters.criteria.attachmentState.NO',
      );
      expect(attachmentStateFromHasAttachment(null)).toBe('ANY');
      expect(attachmentStateFromHasAttachment(true)).toBe('YES');
      expect(attachmentStateFromHasAttachment(false)).toBe('NO');
      expect(hasAttachmentFromAttachmentState('ANY')).toBeNull();
      expect(hasAttachmentFromAttachmentState('YES')).toBe(true);
      expect(hasAttachmentFromAttachmentState('NO')).toBe(false);
    });

    it('builds version keys, error keys and executions URLs', () => {
      expect(mailFilterVersionKey(7)).toBe('mail-filter:7');
      expect(mailFilterErrorKey('INVALID_REGEX')).toBe('errors.INVALID_REGEX');
      expect(mailFilterErrorKey('  ')).toBeNull();
      expect(mailFilterErrorKey(null)).toBeNull();
      expect(mailFilterExecutionsUrl(7)).toBe('/mantenimiento/filtros/7/ejecuciones');
    });
  });

  describe('error code extraction', () => {
    it('extracts the code from an HttpErrorResponse body', () => {
      expect(
        extractMailFilterErrorCode(
          new HttpErrorResponse({ error: { code: 'INVALID_REGEX' }, status: 400 }),
        ),
      ).toBe('INVALID_REGEX');
      expect(
        extractMailFilterErrorCode(
          new HttpErrorResponse({
            error: JSON.stringify({ code: 'PROCESSOR_NOT_FOUND' }),
            status: 400,
          }),
        ),
      ).toBe('PROCESSOR_NOT_FOUND');
    });

    it('returns null for non HTTP errors, missing or empty codes and unreadable bodies', () => {
      expect(extractMailFilterErrorCode(new Error('boom'))).toBeNull();
      expect(extractMailFilterErrorCode(null)).toBeNull();
      expect(extractMailFilterErrorCode(new HttpErrorResponse({ status: 500 }))).toBeNull();
      expect(
        extractMailFilterErrorCode(
          new HttpErrorResponse({ error: { code: '' }, status: 400 }),
        ),
      ).toBeNull();
      expect(
        extractMailFilterErrorCode(
          new HttpErrorResponse({ error: 'plain text', status: 500 }),
        ),
      ).toBeNull();
      expect(
        extractMailFilterErrorCode(
          new HttpErrorResponse({
            error: new Blob(['{"code":"BLOB_CODE"}'], { type: 'application/json' }),
            status: 400,
          }),
        ),
      ).toBeNull();
    });
  });
});
