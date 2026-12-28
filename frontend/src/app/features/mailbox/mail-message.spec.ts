import type { MailMessageAttachmentResponse } from '../../core/api/generated/models/mail-message-attachment-response';
import type { MailMessageDetailResponse } from '../../core/api/generated/models/mail-message-detail-response';
import type { MailMessageResponse } from '../../core/api/generated/models/mail-message-response';
import type { MailSyncStateResponse } from '../../core/api/generated/models/mail-sync-state-response';
import {
  attachmentStatusKey,
  attachmentStatusTone,
  formatAttachmentSize,
  mailAccountOptionLabel,
  mailSyncResultKey,
  MAX_ATTACHMENT_FILENAME_LENGTH,
  normalizeMailAttachment,
  normalizeMailAttachmentStatus,
  normalizeMailMessage,
  normalizeMailMessageDetail,
  normalizeMailMessages,
  normalizeMailSyncResult,
  normalizeMailSyncState,
  sanitizeAttachmentFilename,
  MAIL_ATTACHMENT_STATUSES,
  MAIL_SYNC_RESULTS,
} from './mail-message';

function rawMessage(overrides: Partial<MailMessageResponse> = {}): MailMessageResponse {
  return {
    id: 10,
    accountId: 5,
    threadId: 'thread-1',
    sender: ' sender@example.com ',
    recipients: [' one@example.com ', '', 'two@example.com'],
    subject: ' Subject ',
    receivedAt: '2026-01-15T10:00:00+02:00',
    readAt: '2026-01-15T11:00:00Z',
    hasAttachments: true,
    snippet: 'private snippet',
    ...overrides,
  };
}

function rawAttachment(
  overrides: Partial<MailMessageAttachmentResponse> = {},
): MailMessageAttachmentResponse {
  return {
    id: 3,
    filename: ' file.pdf ',
    mimeType: ' application/pdf ',
    sizeBytes: 2048,
    status: 'DOWNLOADED',
    downloadedAt: '2026-01-15T11:30:00Z',
    partId: '1.2',
    sha256: 'abc123',
    ...overrides,
  };
}

function rawDetail(
  overrides: Partial<MailMessageDetailResponse> = {},
): MailMessageDetailResponse {
  return {
    ...rawMessage(),
    attachments: [rawAttachment()],
    ...overrides,
  };
}

describe('mail-message utilities', () => {
  it('exposes attachment statuses and sync results in order', () => {
    expect(MAIL_ATTACHMENT_STATUSES).toEqual([
      'NOT_DOWNLOADED',
      'DOWNLOADED',
      'PURGED',
      'ERROR',
    ]);
    expect(MAIL_SYNC_RESULTS).toEqual(['SUCCESS', 'PARTIAL', 'FAILED']);
  });

  it('normalizes a complete message and never exposes the snippet', () => {
    const message = normalizeMailMessage(rawMessage());

    expect(message).toEqual({
      id: 10,
      accountId: 5,
      threadId: 'thread-1',
      sender: 'sender@example.com',
      recipients: ['one@example.com', 'two@example.com'],
      subject: 'Subject',
      receivedAt: '2026-01-15T08:00:00.000Z',
      readAt: '2026-01-15T11:00:00.000Z',
      hasAttachments: true,
    });
    expect(message).not.toHaveProperty('snippet');
  });

  it('discards messages without a valid positive integer id', () => {
    expect(normalizeMailMessage(null)).toBeNull();
    expect(normalizeMailMessage(undefined)).toBeNull();
    expect(normalizeMailMessage(rawMessage({ id: 0 }))).toBeNull();
    expect(normalizeMailMessage(rawMessage({ id: -3 }))).toBeNull();
    expect(normalizeMailMessage(rawMessage({ id: 1.5 }))).toBeNull();
    expect(
      normalizeMailMessage({ ...rawMessage(), id: '10' } as unknown as MailMessageResponse),
    ).toBeNull();
  });

  it('degrades invalid optional fields while keeping a valid message', () => {
    const message = normalizeMailMessage({
      id: 7,
      accountId: 0,
      threadId: '   ',
      sender: 12,
      recipients: 'not-an-array',
      subject: null,
      receivedAt: 'not-a-date',
      readAt: 'also-invalid',
      hasAttachments: 'yes',
    } as unknown as MailMessageResponse);

    expect(message).toEqual({
      id: 7,
      accountId: null,
      threadId: null,
      sender: null,
      recipients: [],
      subject: null,
      receivedAt: null,
      readAt: null,
      hasAttachments: false,
    });
  });

  it('keeps a valid date and nulls the other date independently', () => {
    const message = normalizeMailMessage(
      rawMessage({ receivedAt: 'invalid', readAt: '2026-03-01T00:00:00Z' }),
    );

    expect(message?.receivedAt).toBeNull();
    expect(message?.readAt).toBe('2026-03-01T00:00:00.000Z');
  });

  it('normalizes lists and drops invalid entries', () => {
    const messages = normalizeMailMessages([
      rawMessage({ id: 1 }),
      rawMessage({ id: 0 }),
      null,
      undefined,
      rawMessage({ id: 2 }),
    ]);

    expect(messages.map((message) => message.id)).toEqual([1, 2]);
    expect(normalizeMailMessages(null)).toEqual([]);
    expect(normalizeMailMessages(undefined)).toEqual([]);
  });

  it('normalizes an attachment and drops internal fields', () => {
    const attachment = normalizeMailAttachment(rawAttachment());

    expect(attachment).toEqual({
      id: 3,
      filename: 'file.pdf',
      mimeType: 'application/pdf',
      sizeBytes: 2048,
      status: 'DOWNLOADED',
      downloadedAt: '2026-01-15T11:30:00.000Z',
    });
    expect(attachment).not.toHaveProperty('partId');
    expect(attachment).not.toHaveProperty('sha256');
  });

  it('degrades attachment fields and unknown statuses', () => {
    const attachment = normalizeMailAttachment({
      id: 4,
      filename: '  ',
      mimeType: 42,
      sizeBytes: -1,
      status: 'FUTURE',
      downloadedAt: 'bad-date',
    } as unknown as MailMessageAttachmentResponse);

    expect(attachment).toEqual({
      id: 4,
      filename: null,
      mimeType: null,
      sizeBytes: null,
      status: 'UNKNOWN',
      downloadedAt: null,
    });
    expect(normalizeMailAttachment(rawAttachment({ id: 0 }))).toBeNull();
    expect(normalizeMailAttachment(null)).toBeNull();
    expect(normalizeMailAttachment(rawAttachment({ sizeBytes: 1.5 }))?.sizeBytes).toBeNull();
  });

  it('normalizes a message detail with valid attachments only', () => {
    const detail = normalizeMailMessageDetail(
      rawDetail({
        attachments: [rawAttachment({ id: 1 }), rawAttachment({ id: 0 }), rawAttachment({ id: 2 })],
      }),
    );

    expect(detail?.id).toBe(10);
    expect(detail?.attachments.map((attachment) => attachment.id)).toEqual([1, 2]);
    expect(detail).not.toHaveProperty('snippet');
  });

  it('returns null for an invalid detail and empty attachments when missing', () => {
    expect(normalizeMailMessageDetail(null)).toBeNull();
    expect(normalizeMailMessageDetail(rawDetail({ id: 0 }))).toBeNull();
    expect(normalizeMailMessageDetail(rawDetail({ attachments: undefined }))?.attachments).toEqual(
      [],
    );
    expect(
      normalizeMailMessageDetail({
        ...rawDetail(),
        attachments: 'not-an-array',
      } as unknown as MailMessageDetailResponse)?.attachments,
    ).toEqual([]);
  });

  it('normalizes sync state fields and unknown results', () => {
    const state = normalizeMailSyncState({
      accountId: 5,
      inProgress: true,
      lastSyncAt: '2026-01-15T10:00:00+02:00',
      result: 'PARTIAL',
      newMessagesCount: 4,
      watermark: 'internal',
    });

    expect(state).toEqual({
      accountId: 5,
      inProgress: true,
      lastSyncAt: '2026-01-15T08:00:00.000Z',
      result: 'PARTIAL',
      newMessagesCount: 4,
    });
  });

  it('degrades sync state values and distinguishes null from unknown results', () => {
    expect(normalizeMailSyncState(null)).toBeNull();
    expect(
      normalizeMailSyncState({
        accountId: 0,
        inProgress: 'yes',
        lastSyncAt: 'bad',
        result: 'FUTURE',
        newMessagesCount: -1,
      } as unknown as MailSyncStateResponse),
    ).toEqual({
      accountId: null,
      inProgress: false,
      lastSyncAt: null,
      result: 'UNKNOWN',
      newMessagesCount: null,
    });
    expect(normalizeMailSyncState({})?.result).toBeNull();
    expect(
      normalizeMailSyncState({ result: '' } as unknown as MailSyncStateResponse)?.result,
    ).toBeNull();
    expect(normalizeMailSyncState({ result: 'SUCCESS' })?.result).toBe('SUCCESS');
  });

  it('normalizes known and unknown attachment statuses', () => {
    expect(normalizeMailAttachmentStatus('NOT_DOWNLOADED')).toBe('NOT_DOWNLOADED');
    expect(normalizeMailAttachmentStatus('DOWNLOADED')).toBe('DOWNLOADED');
    expect(normalizeMailAttachmentStatus('PURGED')).toBe('PURGED');
    expect(normalizeMailAttachmentStatus('ERROR')).toBe('ERROR');
    expect(normalizeMailAttachmentStatus('FUTURE')).toBe('UNKNOWN');
    expect(normalizeMailAttachmentStatus(null)).toBe('UNKNOWN');
  });

  it('returns i18n keys and accessible tones for attachment statuses', () => {
    expect(attachmentStatusKey('NOT_DOWNLOADED')).toBe(
      'mailMessages.attachmentStatus.NOT_DOWNLOADED',
    );
    expect(attachmentStatusKey('future')).toBe('mailMessages.attachmentStatus.UNKNOWN');
    expect(attachmentStatusTone('DOWNLOADED')).toBe('success');
    expect(attachmentStatusTone('ERROR')).toBe('error');
    expect(attachmentStatusTone('PURGED')).toBe('muted');
    expect(attachmentStatusTone('NOT_DOWNLOADED')).toBe('neutral');
    expect(attachmentStatusTone('UNKNOWN')).toBe('neutral');
  });

  it('returns i18n keys for sync results including unknown values', () => {
    expect(normalizeMailSyncResult('SUCCESS')).toBe('SUCCESS');
    expect(normalizeMailSyncResult('PARTIAL')).toBe('PARTIAL');
    expect(normalizeMailSyncResult('FAILED')).toBe('FAILED');
    expect(normalizeMailSyncResult('FUTURE')).toBe('UNKNOWN');
    expect(normalizeMailSyncResult(null)).toBe('UNKNOWN');
    expect(mailSyncResultKey('FAILED')).toBe('mailMessages.sync.result.FAILED');
    expect(mailSyncResultKey(undefined)).toBe('mailMessages.sync.result.UNKNOWN');
  });

  it('formats attachment sizes with one decimal from KB and byte precision below', () => {
    expect(formatAttachmentSize(0)).toEqual({ value: '0', unitKey: 'mailMessages.units.B' });
    expect(formatAttachmentSize(1023)).toEqual({
      value: '1023',
      unitKey: 'mailMessages.units.B',
    });
    expect(formatAttachmentSize(1024)).toEqual({
      value: '1.0',
      unitKey: 'mailMessages.units.KB',
    });
    expect(formatAttachmentSize(1536)).toEqual({
      value: '1.5',
      unitKey: 'mailMessages.units.KB',
    });
    expect(formatAttachmentSize(1024 * 1024)).toEqual({
      value: '1.0',
      unitKey: 'mailMessages.units.MB',
    });
    expect(formatAttachmentSize(1024 * 1024 * 1024)).toEqual({
      value: '1.0',
      unitKey: 'mailMessages.units.GB',
    });
  });

  it('returns null for invalid attachment sizes', () => {
    expect(formatAttachmentSize(null)).toBeNull();
    expect(formatAttachmentSize(undefined)).toBeNull();
    expect(formatAttachmentSize(-1)).toBeNull();
    expect(formatAttachmentSize(1.5)).toBeNull();
    expect(formatAttachmentSize(Number.NaN)).toBeNull();
    expect(formatAttachmentSize('1024')).toBeNull();
  });

  it('sanitizes attachment filenames and falls back when empty', () => {
    expect(sanitizeAttachmentFilename('  report final.pdf  ', 'fichero')).toBe(
      'report final.pdf',
    );
    expect(sanitizeAttachmentFilename('a/b\\c"d\'e.txt', 'fichero')).toBe('abcde.txt');
    expect(sanitizeAttachmentFilename('bad\u0000\u001Fname\n.txt', 'fichero')).toBe(
      'badname.txt',
    );
    expect(sanitizeAttachmentFilename('multiple   spaces.txt', 'fichero')).toBe(
      'multiple spaces.txt',
    );
    expect(sanitizeAttachmentFilename(null, 'adjunto')).toBe('adjunto');
    expect(sanitizeAttachmentFilename('   ', 'adjunto')).toBe('adjunto');
    expect(sanitizeAttachmentFilename('///', 'adjunto')).toBe('adjunto');
    expect(sanitizeAttachmentFilename(null, '   ')).toBe('attachment');
  });

  it('limits sanitized filename length and trims after truncating', () => {
    const longName = `${'a'.repeat(MAX_ATTACHMENT_FILENAME_LENGTH)}   ${'b'.repeat(20)}`;
    const sanitized = sanitizeAttachmentFilename(longName, 'fallback');

    expect(sanitized).toHaveLength(MAX_ATTACHMENT_FILENAME_LENGTH);
    expect(sanitized).toBe('a'.repeat(MAX_ATTACHMENT_FILENAME_LENGTH));
  });

  it('builds account option labels with name, email or id fallback', () => {
    expect(
      mailAccountOptionLabel({ id: 5, name: ' Support ', email: ' support@example.com ' }),
    ).toBe('Support (support@example.com)');
    expect(mailAccountOptionLabel({ id: 5, name: 'Support', email: null })).toBe('Support');
    expect(mailAccountOptionLabel({ id: 5, name: '  ', email: 'support@example.com' })).toBe(
      '#5',
    );
  });
});
