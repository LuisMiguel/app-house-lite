import type { MailMessageAttachmentResponse } from '../../core/api/generated/models/mail-message-attachment-response';
import type { MailMessageDetailResponse } from '../../core/api/generated/models/mail-message-detail-response';
import type { MailMessageResponse } from '../../core/api/generated/models/mail-message-response';
import type { MailSyncStateResponse } from '../../core/api/generated/models/mail-sync-state-response';
import type { MailAccount, MailStatusTone } from './mail-account';

export const MAIL_ATTACHMENT_STATUSES = [
  'NOT_DOWNLOADED',
  'DOWNLOADED',
  'PURGED',
  'ERROR',
] as const;

export type MailAttachmentStatus = (typeof MAIL_ATTACHMENT_STATUSES)[number];
export type NormalizedMailAttachmentStatus = MailAttachmentStatus | 'UNKNOWN';

export const MAIL_SYNC_RESULTS = ['SUCCESS', 'PARTIAL', 'FAILED'] as const;

export type MailSyncResult = (typeof MAIL_SYNC_RESULTS)[number];
export type NormalizedMailSyncResult = MailSyncResult | 'UNKNOWN';

export const MAX_ATTACHMENT_FILENAME_LENGTH = 120;

export interface MailMessage {
  readonly id: number;
  readonly accountId: number | null;
  readonly threadId: string | null;
  readonly sender: string | null;
  readonly recipients: readonly string[];
  readonly subject: string | null;
  readonly receivedAt: string | null;
  readonly readAt: string | null;
  readonly hasAttachments: boolean;
}

export interface MailMessageAttachment {
  readonly id: number;
  readonly filename: string | null;
  readonly mimeType: string | null;
  readonly sizeBytes: number | null;
  readonly status: NormalizedMailAttachmentStatus;
  readonly downloadedAt: string | null;
}

export interface MailMessageDetail extends MailMessage {
  readonly attachments: readonly MailMessageAttachment[];
}

export interface MailSyncState {
  readonly accountId: number | null;
  readonly inProgress: boolean;
  readonly lastSyncAt: string | null;
  readonly result: NormalizedMailSyncResult | null;
  readonly newMessagesCount: number | null;
}

export interface FormattedAttachmentSize {
  readonly value: string;
  readonly unitKey: string;
}

const CONTROL_CHARACTERS_PATTERN = /[\u0000-\u001F\u007F]/g;
const UNSAFE_FILENAME_CHARACTERS_PATTERN = /[\\/"']/g;
const WHITESPACE_PATTERN = /\s+/g;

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

function normalizeRecipients(value: unknown): string[] {
  if (!Array.isArray(value)) {
    return [];
  }
  const recipients: string[] = [];
  for (const item of value) {
    const normalized = normalizeString(item);
    if (normalized !== null) {
      recipients.push(normalized);
    }
  }
  return recipients;
}

export function normalizeMailAttachmentStatus(status: unknown): NormalizedMailAttachmentStatus {
  return typeof status === 'string' &&
    (MAIL_ATTACHMENT_STATUSES as readonly string[]).includes(status)
    ? (status as MailAttachmentStatus)
    : 'UNKNOWN';
}

export function normalizeMailSyncResult(value: unknown): NormalizedMailSyncResult {
  return typeof value === 'string' && (MAIL_SYNC_RESULTS as readonly string[]).includes(value)
    ? (value as MailSyncResult)
    : 'UNKNOWN';
}

export function normalizeMailMessage(
  raw: MailMessageResponse | null | undefined,
): MailMessage | null {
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
    recipients: normalizeRecipients(raw.recipients),
    subject: normalizeString(raw.subject),
    receivedAt: normalizeIsoDate(raw.receivedAt),
    readAt: normalizeIsoDate(raw.readAt),
    hasAttachments: raw.hasAttachments === true,
  };
}

export function normalizeMailMessages(
  rawMessages: readonly (MailMessageResponse | null | undefined)[] | null | undefined,
): MailMessage[] {
  if (!rawMessages) {
    return [];
  }
  const messages: MailMessage[] = [];
  for (const raw of rawMessages) {
    const message = normalizeMailMessage(raw);
    if (message !== null) {
      messages.push(message);
    }
  }
  return messages;
}

export function normalizeMailAttachment(
  raw: MailMessageAttachmentResponse | null | undefined,
): MailMessageAttachment | null {
  if (raw === null || raw === undefined) {
    return null;
  }
  const id = raw.id;
  if (!isPositiveInteger(id)) {
    return null;
  }
  const sizeBytes = raw.sizeBytes;
  return {
    id,
    filename: normalizeString(raw.filename),
    mimeType: normalizeString(raw.mimeType),
    sizeBytes: isNonNegativeInteger(sizeBytes) ? sizeBytes : null,
    status: normalizeMailAttachmentStatus(raw.status),
    downloadedAt: normalizeIsoDate(raw.downloadedAt),
  };
}

export function normalizeMailMessageDetail(
  raw: MailMessageDetailResponse | null | undefined,
): MailMessageDetail | null {
  const message = normalizeMailMessage(raw);
  if (message === null || raw === null || raw === undefined) {
    return null;
  }
  const attachments: MailMessageAttachment[] = [];
  const rawAttachments: unknown = raw.attachments;
  if (Array.isArray(rawAttachments)) {
    for (const item of rawAttachments) {
      const attachment = normalizeMailAttachment(
        item as MailMessageAttachmentResponse | null | undefined,
      );
      if (attachment !== null) {
        attachments.push(attachment);
      }
    }
  }
  return { ...message, attachments };
}

export function normalizeMailSyncState(
  raw: MailSyncStateResponse | null | undefined,
): MailSyncState | null {
  if (raw === null || raw === undefined) {
    return null;
  }
  const accountId = raw.accountId;
  const rawResult = raw.result;
  const result: NormalizedMailSyncResult | null =
    normalizeString(rawResult) === null ? null : normalizeMailSyncResult(rawResult);
  const count = raw.newMessagesCount;
  return {
    accountId: isPositiveInteger(accountId) ? accountId : null,
    inProgress: raw.inProgress === true,
    lastSyncAt: normalizeIsoDate(raw.lastSyncAt),
    result,
    newMessagesCount: isNonNegativeInteger(count) ? count : null,
  };
}

export function attachmentStatusKey(status: unknown): string {
  return `mailMessages.attachmentStatus.${normalizeMailAttachmentStatus(status)}`;
}

export function attachmentStatusTone(status: unknown): MailStatusTone {
  switch (normalizeMailAttachmentStatus(status)) {
    case 'DOWNLOADED':
      return 'success';
    case 'ERROR':
      return 'error';
    case 'PURGED':
      return 'muted';
    default:
      return 'neutral';
  }
}

export function mailSyncResultKey(result: unknown): string {
  return `mailMessages.sync.result.${normalizeMailSyncResult(result)}`;
}

export function formatAttachmentSize(sizeBytes: unknown): FormattedAttachmentSize | null {
  if (!isNonNegativeInteger(sizeBytes)) {
    return null;
  }
  if (sizeBytes < 1024) {
    return { value: String(sizeBytes), unitKey: 'mailMessages.units.B' };
  }
  const kilobytes = sizeBytes / 1024;
  if (kilobytes < 1024) {
    return { value: kilobytes.toFixed(1), unitKey: 'mailMessages.units.KB' };
  }
  const megabytes = kilobytes / 1024;
  if (megabytes < 1024) {
    return { value: megabytes.toFixed(1), unitKey: 'mailMessages.units.MB' };
  }
  const gigabytes = megabytes / 1024;
  return { value: gigabytes.toFixed(1), unitKey: 'mailMessages.units.GB' };
}

function cleanFilename(value: string): string {
  return value
    .replace(CONTROL_CHARACTERS_PATTERN, '')
    .replace(UNSAFE_FILENAME_CHARACTERS_PATTERN, '')
    .replace(WHITESPACE_PATTERN, ' ')
    .trim()
    .slice(0, MAX_ATTACHMENT_FILENAME_LENGTH)
    .trim();
}

export function sanitizeAttachmentFilename(
  raw: string | null | undefined,
  fallback: string,
): string {
  const candidate = typeof raw === 'string' ? cleanFilename(raw) : '';
  if (candidate.length > 0) {
    return candidate;
  }
  const fallbackCandidate = cleanFilename(fallback);
  return fallbackCandidate.length > 0 ? fallbackCandidate : 'attachment';
}

export function mailAccountOptionLabel(
  account: Pick<MailAccount, 'id' | 'name' | 'email'>,
): string {
  const name = account.name.trim();
  const email = account.email?.trim() ?? '';
  if (name.length === 0) {
    return `#${account.id}`;
  }
  return email.length > 0 ? `${name} (${email})` : name;
}
