import { HttpErrorResponse } from '@angular/common/http';

import type { AttachmentCriteriaDto } from '../../core/api/generated/models/attachment-criteria-dto';
import type { MailFilterAccountOptionResponse } from '../../core/api/generated/models/mail-filter-account-option-response';
import type { MailFilterCriteriaDto } from '../../core/api/generated/models/mail-filter-criteria-dto';
import type { MailFilterLimitsResponse } from '../../core/api/generated/models/mail-filter-limits-response';
import type { MailFilterMatchMessageResponse } from '../../core/api/generated/models/mail-filter-match-message-response';
import type { MailFilterResponse } from '../../core/api/generated/models/mail-filter-response';
import type { MailFilterSummaryResponse } from '../../core/api/generated/models/mail-filter-summary-response';
import type { TextCriterionDto } from '../../core/api/generated/models/text-criterion-dto';
import { readErrorBodySync } from '../../core/errors/error-body';
import { localMinuteStartToIso } from '../logs/logs-query';

export const MAIL_FILTER_PAGE_SIZE_OPTIONS = [10, 20, 50] as const;
export const DEFAULT_MAIL_FILTER_PAGE_SIZE = 20;
export const DEFAULT_MIN_PERIODICITY_MINUTES = 5;
export const DEFAULT_REGEX_MAX_LENGTH = 200;
export const MAIL_FILTER_NAME_MAX_LENGTH = 120;
export const MAIL_FILTER_DESCRIPTION_MAX_LENGTH = 500;
export const MAIL_FILTER_SENDER_MAX_LENGTH = 1000;
export const MAIL_FILTER_SUBJECT_MAX_LENGTH = 1000;
export const MAIL_FILTER_ATTACHMENT_FILENAME_MAX_LENGTH = 500;
export const MAIL_FILTER_ATTACHMENT_MIME_TYPE_MAX_LENGTH = 255;
export const MAIL_FILTER_PROCESSOR_PASSWORD_MAX_LENGTH = 500;

export const MAIL_FILTER_STATUSES = ['active', 'inactive'] as const;
export type MailFilterStatus = (typeof MAIL_FILTER_STATUSES)[number];
export type MailFilterStatusTone = 'success' | 'muted';

export const MAIL_FILTER_CRITERION_MODES = ['EQUALS', 'CONTAINS', 'REGEX'] as const;
export type MailFilterCriterionMode = (typeof MAIL_FILTER_CRITERION_MODES)[number];
export const MAIL_FILTER_SENDER_MODES = ['EQUALS', 'CONTAINS'] as const;
export type MailFilterSenderMode = (typeof MAIL_FILTER_SENDER_MODES)[number];
export const MAIL_FILTER_ATTACHMENT_STATES = ['ANY', 'YES', 'NO'] as const;
export type MailFilterAttachmentState = (typeof MAIL_FILTER_ATTACHMENT_STATES)[number];

export const MAIL_FILTER_PERIODICITY_UNITS = ['MINUTES', 'HOURS', 'DAYS'] as const;
export type MailFilterPeriodicityUnit = (typeof MAIL_FILTER_PERIODICITY_UNITS)[number];

export const MAIL_FILTER_PROCESSOR_CODES = [
  'IBERDROLA_ELECTRICITY_BILL',
  'AQUALIA_WATER_BILL',
] as const;
export type MailFilterProcessorCode = (typeof MAIL_FILTER_PROCESSOR_CODES)[number];

export interface MailFilterTextCriterion {
  readonly mode: MailFilterCriterionMode;
  readonly value: string;
}

export interface MailFilterCriteria {
  readonly sender: MailFilterTextCriterion | null;
  readonly subject: MailFilterTextCriterion | null;
  readonly hasAttachment: boolean | null;
  readonly attachmentFilename: MailFilterTextCriterion | null;
  readonly attachmentMimeType: MailFilterTextCriterion | null;
  readonly receivedFrom: string | null;
}

export interface MailFilter {
  readonly id: number;
  readonly name: string;
  readonly description: string | null;
  readonly accountId: number | null;
  readonly groupId: number | null;
  readonly criteria: MailFilterCriteria;
  readonly processorCode: string;
  readonly hasProcessorPassword: boolean;
  readonly periodicityMinutes: number | null;
  readonly active: boolean;
  readonly createdAt: string | null;
  readonly version: number | null;
}

export interface MailFilterAccountOption {
  readonly id: number;
  readonly name: string;
  readonly groupId: number | null;
  readonly groupName: string | null;
}

export interface MailFilterMatchMessage {
  readonly id: number;
  readonly accountId: number | null;
  readonly threadId: string | null;
  readonly sender: string | null;
  readonly subject: string | null;
  readonly receivedAt: string | null;
  readonly readAt: string | null;
  readonly hasAttachments: boolean;
}

export interface MailFilterSummary {
  readonly lastRunAt: string | null;
  readonly running: boolean;
  readonly pending: number;
  readonly processed: number;
  readonly error: number;
  readonly failed: number;
}

export interface MailFilterLimits {
  readonly minPeriodicityMinutes: number;
  readonly regexMaxLength: number;
}

export interface MailFilterPeriodicity {
  readonly value: number | null;
  readonly unit: MailFilterPeriodicityUnit;
}

export interface MailFilterTranslatableText {
  readonly key: string;
  readonly params: Readonly<Record<string, string | number>>;
}

export type MailFilterCriterionIssue = 'tooLong' | 'invalid';

export interface MailFilterCriteriaValidation {
  readonly hasAnyCriterion: boolean;
  readonly sender: MailFilterCriterionIssue | null;
  readonly subject: MailFilterCriterionIssue | null;
  readonly attachmentFilename: MailFilterCriterionIssue | null;
  readonly attachmentMimeType: MailFilterCriterionIssue | null;
  readonly attachmentConflict: boolean;
  readonly valid: boolean;
}

export type MailFilterPeriodicityIssue = 'required' | 'invalid' | 'tooSmall';

const LOCAL_MINUTE_PATTERN = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/;
const EMPTY_PARAMS: Readonly<Record<string, string | number>> = {};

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
  return typeof value === 'number' && Number.isSafeInteger(value) && value >= 0 ? value : 0;
}

function normalizeLocalOrIsoDate(value: string | null): string | null {
  const text = normalizeString(value);
  if (text === null) {
    return null;
  }
  if (LOCAL_MINUTE_PATTERN.test(text)) {
    return localMinuteStartToIso(text);
  }
  return normalizeIsoDate(text);
}

function normalizeCriterion(
  raw: TextCriterionDto | null | undefined,
  allowedModes: readonly MailFilterCriterionMode[],
  fallbackMode: MailFilterCriterionMode,
): MailFilterTextCriterion | null {
  if (raw === null || raw === undefined) {
    return null;
  }
  const value = normalizeString(raw.value);
  if (value === null) {
    return null;
  }
  const mode =
    typeof raw.mode === 'string' && (allowedModes as readonly string[]).includes(raw.mode)
      ? (raw.mode as MailFilterCriterionMode)
      : fallbackMode;
  return { mode, value };
}

export function normalizeMailFilterCriteria(
  raw: MailFilterCriteriaDto | null | undefined,
): MailFilterCriteria {
  const attachment = raw?.attachment;
  return {
    sender: normalizeCriterion(raw?.sender, MAIL_FILTER_SENDER_MODES, 'EQUALS'),
    subject: normalizeCriterion(raw?.subject, MAIL_FILTER_CRITERION_MODES, 'EQUALS'),
    hasAttachment: typeof raw?.hasAttachment === 'boolean' ? raw.hasAttachment : null,
    attachmentFilename: normalizeCriterion(
      attachment?.filename,
      MAIL_FILTER_SENDER_MODES,
      'EQUALS',
    ),
    attachmentMimeType: normalizeCriterion(
      attachment?.mimeType,
      MAIL_FILTER_SENDER_MODES,
      'EQUALS',
    ),
    receivedFrom: normalizeIsoDate(raw?.receivedFrom),
  };
}

export function criteriaFromDto(
  raw: MailFilterCriteriaDto | null | undefined,
): MailFilterCriteria {
  return normalizeMailFilterCriteria(raw);
}

function criterionToDto(criterion: MailFilterTextCriterion | null): TextCriterionDto | undefined {
  if (criterion === null) {
    return undefined;
  }
  const value = criterion.value.trim();
  if (value.length === 0) {
    return undefined;
  }
  return { mode: criterion.mode, value };
}

export function criteriaToDto(criteria: MailFilterCriteria): MailFilterCriteriaDto {
  const dto: MailFilterCriteriaDto = {};
  const sender = criterionToDto(criteria.sender);
  if (sender !== undefined) {
    dto.sender = sender;
  }
  const subject = criterionToDto(criteria.subject);
  if (subject !== undefined) {
    dto.subject = subject;
  }
  if (typeof criteria.hasAttachment === 'boolean') {
    dto.hasAttachment = criteria.hasAttachment;
  }
  if (criteria.hasAttachment !== false) {
    const filename = criterionToDto(criteria.attachmentFilename);
    const mimeType = criterionToDto(criteria.attachmentMimeType);
    if (filename !== undefined || mimeType !== undefined) {
      const attachment: AttachmentCriteriaDto = {};
      if (filename !== undefined) {
        attachment.filename = filename;
      }
      if (mimeType !== undefined) {
        attachment.mimeType = mimeType;
      }
      dto.attachment = attachment;
    }
  }
  const receivedFrom = normalizeLocalOrIsoDate(criteria.receivedFrom);
  if (receivedFrom !== null) {
    dto.receivedFrom = receivedFrom;
  }
  return dto;
}

function hasTextValue(criterion: MailFilterTextCriterion | null): boolean {
  return criterion !== null && criterion.value.trim().length > 0;
}

function validateCriterion(
  criterion: MailFilterTextCriterion | null,
  maxLength: number,
  options: { readonly allowRegex: boolean; readonly regexMaxLength: number },
): MailFilterCriterionIssue | null {
  if (criterion === null) {
    return null;
  }
  const value = criterion.value.trim();
  if (value.length === 0) {
    return null;
  }
  if (value.length > maxLength) {
    return 'tooLong';
  }
  if (criterion.mode === 'REGEX') {
    if (!options.allowRegex) {
      return 'invalid';
    }
    if (value.length > options.regexMaxLength) {
      return 'tooLong';
    }
    try {
      new RegExp(value);
    } catch {
      return 'invalid';
    }
  }
  return null;
}

export function validateMailFilterCriteria(
  criteria: MailFilterCriteria,
  limits: MailFilterLimits,
): MailFilterCriteriaValidation {
  const hasAnyCriterion =
    hasTextValue(criteria.sender) ||
    hasTextValue(criteria.subject) ||
    criteria.hasAttachment !== null ||
    hasTextValue(criteria.attachmentFilename) ||
    hasTextValue(criteria.attachmentMimeType) ||
    criteria.receivedFrom !== null;
  const sender = validateCriterion(criteria.sender, MAIL_FILTER_SENDER_MAX_LENGTH, {
    allowRegex: false,
    regexMaxLength: limits.regexMaxLength,
  });
  const subject = validateCriterion(criteria.subject, MAIL_FILTER_SUBJECT_MAX_LENGTH, {
    allowRegex: true,
    regexMaxLength: limits.regexMaxLength,
  });
  const attachmentFilename = validateCriterion(
    criteria.attachmentFilename,
    MAIL_FILTER_ATTACHMENT_FILENAME_MAX_LENGTH,
    {
      allowRegex: false,
      regexMaxLength: limits.regexMaxLength,
    },
  );
  const attachmentMimeType = validateCriterion(
    criteria.attachmentMimeType,
    MAIL_FILTER_ATTACHMENT_MIME_TYPE_MAX_LENGTH,
    {
      allowRegex: false,
      regexMaxLength: limits.regexMaxLength,
    },
  );
  const attachmentConflict =
    criteria.hasAttachment === false &&
    (hasTextValue(criteria.attachmentFilename) || hasTextValue(criteria.attachmentMimeType));
  const valid =
    hasAnyCriterion &&
    !attachmentConflict &&
    sender === null &&
    subject === null &&
    attachmentFilename === null &&
    attachmentMimeType === null;

  return {
    hasAnyCriterion,
    sender,
    subject,
    attachmentFilename,
    attachmentMimeType,
    attachmentConflict,
    valid,
  };
}

function periodicityMultiplier(unit: MailFilterPeriodicityUnit): number {
  switch (unit) {
    case 'MINUTES':
      return 1;
    case 'HOURS':
      return 60;
    case 'DAYS':
      return 1440;
    default:
      return 0;
  }
}

export function periodicityToMinutes(periodicity: MailFilterPeriodicity): number | null {
  const { value, unit } = periodicity;
  if (value === null || !Number.isSafeInteger(value) || value < 1) {
    return null;
  }
  const multiplier = periodicityMultiplier(unit);
  if (multiplier < 1) {
    return null;
  }
  const minutes = value * multiplier;
  return Number.isSafeInteger(minutes) ? minutes : null;
}

export function periodicityFromMinutes(minutes: number | null): MailFilterPeriodicity {
  if (minutes === null || !Number.isSafeInteger(minutes) || minutes < 1) {
    return { value: null, unit: 'MINUTES' };
  }
  if (minutes % 1440 === 0) {
    return { value: minutes / 1440, unit: 'DAYS' };
  }
  if (minutes % 60 === 0) {
    return { value: minutes / 60, unit: 'HOURS' };
  }
  return { value: minutes, unit: 'MINUTES' };
}

export function validateMailFilterPeriodicity(
  periodicity: MailFilterPeriodicity,
  limits: MailFilterLimits,
): MailFilterPeriodicityIssue | null {
  if (periodicity.value === null) {
    return 'required';
  }
  const minutes = periodicityToMinutes(periodicity);
  if (minutes === null) {
    return 'invalid';
  }
  if (minutes < limits.minPeriodicityMinutes) {
    return 'tooSmall';
  }
  return null;
}

export function periodicityUnitKey(unit: MailFilterPeriodicityUnit): string {
  return `mailFilters.periodicity.units.${unit}`;
}

export function periodicityLabel(minutes: number | null): MailFilterTranslatableText {
  const periodicity = periodicityFromMinutes(minutes);
  if (periodicity.value === null) {
    return { key: 'mailFilters.values.empty', params: EMPTY_PARAMS };
  }
  const count = periodicity.value;
  if (periodicity.unit === 'MINUTES') {
    return count === 1
      ? { key: 'mailFilters.periodicity.everyMinute', params: EMPTY_PARAMS }
      : {
          key: 'mailFilters.periodicity.everyMinutes',
          params: { count },
        };
  }
  if (periodicity.unit === 'HOURS') {
    return count === 1
      ? { key: 'mailFilters.periodicity.everyHour', params: EMPTY_PARAMS }
      : {
          key: 'mailFilters.periodicity.everyHours',
          params: { count },
        };
  }
  return count === 1
    ? { key: 'mailFilters.periodicity.everyDay', params: EMPTY_PARAMS }
    : {
        key: 'mailFilters.periodicity.everyDays',
        params: { count },
      };
}

export function normalizeMailFilterLimits(
  raw: MailFilterLimitsResponse | null | undefined,
): MailFilterLimits {
  const minPeriodicityMinutes = raw?.minPeriodicityMinutes;
  const regexMaxLength = raw?.regexMaxLength;
  return {
    minPeriodicityMinutes: isPositiveInteger(minPeriodicityMinutes)
      ? minPeriodicityMinutes
      : DEFAULT_MIN_PERIODICITY_MINUTES,
    regexMaxLength: isPositiveInteger(regexMaxLength) ? regexMaxLength : DEFAULT_REGEX_MAX_LENGTH,
  };
}

export function normalizeMailFilter(raw: MailFilterResponse | null | undefined): MailFilter | null {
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
    description: normalizeString(raw.description),
    accountId: isPositiveInteger(raw.accountId) ? raw.accountId : null,
    groupId: isPositiveInteger(raw.groupId) ? raw.groupId : null,
    criteria: normalizeMailFilterCriteria(raw.criteria),
    processorCode: normalizeString(raw.processorCode) ?? '',
    hasProcessorPassword: raw.hasProcessorPassword === true,
    periodicityMinutes: isPositiveInteger(raw.periodicityMinutes)
      ? raw.periodicityMinutes
      : null,
    active: raw.active === true,
    createdAt: normalizeIsoDate(raw.createdAt),
    version: isNonNegativeInteger(raw.version) ? raw.version : null,
  };
}

export function normalizeMailFilters(
  rawFilters: readonly (MailFilterResponse | null | undefined)[] | null | undefined,
): MailFilter[] {
  if (!rawFilters) {
    return [];
  }
  const filters: MailFilter[] = [];
  for (const raw of rawFilters) {
    const filter = normalizeMailFilter(raw);
    if (filter !== null) {
      filters.push(filter);
    }
  }
  return filters;
}

export function normalizeMailFilterAccountOption(
  raw: MailFilterAccountOptionResponse | null | undefined,
): MailFilterAccountOption | null {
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
    groupId: isPositiveInteger(raw.groupId) ? raw.groupId : null,
    groupName: normalizeString(raw.groupName),
  };
}

export function normalizeMailFilterAccountOptions(
  rawOptions:
    | readonly (MailFilterAccountOptionResponse | null | undefined)[]
    | null
    | undefined,
): MailFilterAccountOption[] {
  if (!rawOptions) {
    return [];
  }
  const options: MailFilterAccountOption[] = [];
  for (const raw of rawOptions) {
    const option = normalizeMailFilterAccountOption(raw);
    if (option !== null) {
      options.push(option);
    }
  }
  return options;
}

export function normalizeMailFilterMatchMessage(
  raw: MailFilterMatchMessageResponse | null | undefined,
): MailFilterMatchMessage | null {
  if (raw === null || raw === undefined) {
    return null;
  }
  const id = raw.id;
  if (!isPositiveInteger(id)) {
    return null;
  }
  return {
    id,
    accountId: isPositiveInteger(raw.accountId) ? raw.accountId : null,
    threadId: normalizeString(raw.threadId),
    sender: normalizeString(raw.sender),
    subject: normalizeString(raw.subject),
    receivedAt: normalizeIsoDate(raw.receivedAt),
    readAt: normalizeIsoDate(raw.readAt),
    hasAttachments: raw.hasAttachments === true,
  };
}

export function normalizeMailFilterMatches(
  rawMessages:
    | readonly (MailFilterMatchMessageResponse | null | undefined)[]
    | null
    | undefined,
): MailFilterMatchMessage[] {
  if (!rawMessages) {
    return [];
  }
  const messages: MailFilterMatchMessage[] = [];
  for (const raw of rawMessages) {
    const message = normalizeMailFilterMatchMessage(raw);
    if (message !== null) {
      messages.push(message);
    }
  }
  return messages;
}

export function normalizeMailFilterSummary(
  raw: MailFilterSummaryResponse | null | undefined,
): MailFilterSummary {
  return {
    lastRunAt: normalizeIsoDate(raw?.lastRunAt),
    running: raw?.running === true,
    pending: normalizeCount(raw?.pending),
    processed: normalizeCount(raw?.processed),
    error: normalizeCount(raw?.error),
    failed: normalizeCount(raw?.failed),
  };
}

export function hasHistory(summary: MailFilterSummary | null | undefined): boolean {
  if (summary === null || summary === undefined) {
    return false;
  }
  return (
    summary.lastRunAt !== null ||
    summary.running ||
    summary.pending > 0 ||
    summary.processed > 0 ||
    summary.error > 0 ||
    summary.failed > 0
  );
}

export function mailFilterStatus(active: boolean): MailFilterStatus {
  return active ? 'active' : 'inactive';
}

export function mailFilterStatusKey(active: boolean): string {
  return `mailFilters.status.${mailFilterStatus(active)}`;
}

export function mailFilterStatusTone(active: boolean): MailFilterStatusTone {
  return active ? 'success' : 'muted';
}

export function mailFilterCriterionModeKey(mode: MailFilterCriterionMode): string {
  return `mailFilters.criteria.mode.${mode}`;
}

export function mailFilterAttachmentStateKey(state: MailFilterAttachmentState): string {
  return `mailFilters.criteria.attachmentState.${state}`;
}

export function mailFilterProcessorKey(code: string | null | undefined): string | null {
  const normalized = normalizeString(code);
  if (
    normalized === null ||
    !MAIL_FILTER_PROCESSOR_CODES.includes(normalized as MailFilterProcessorCode)
  ) {
    return null;
  }
  return `mailFilters.processors.${normalized}`;
}

export function attachmentStateFromHasAttachment(
  hasAttachment: boolean | null,
): MailFilterAttachmentState {
  if (hasAttachment === true) {
    return 'YES';
  }
  if (hasAttachment === false) {
    return 'NO';
  }
  return 'ANY';
}

export function hasAttachmentFromAttachmentState(
  state: MailFilterAttachmentState,
): boolean | null {
  if (state === 'YES') {
    return true;
  }
  if (state === 'NO') {
    return false;
  }
  return null;
}

export function extractMailFilterErrorCode(error: unknown): string | null {
  if (!(error instanceof HttpErrorResponse)) {
    return null;
  }
  const body = readErrorBodySync(error);
  const code = body?.code;
  return typeof code === 'string' && code.length > 0 ? code : null;
}

export function mailFilterErrorKey(code: string | null | undefined): string | null {
  const normalized = normalizeString(code);
  return normalized === null ? null : `errors.${normalized}`;
}

export function mailFilterVersionKey(id: number): string {
  return `mail-filter:${id}`;
}

export function mailFilterExecutionsUrl(id: number): string {
  return `/mantenimiento/filtros/${id}/ejecuciones`;
}
