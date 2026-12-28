import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed, type ComponentFixture } from '@angular/core/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import { SILENCED_ERROR_CODES } from '../../core/errors/error-context';
import { FileSaverService } from '../../core/navigation/file-saver.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { MailMessageDetailDialogComponent } from './mail-message-detail-dialog.component';

const DETAIL = {
  id: 15,
  accountId: 5,
  threadId: 'thread-1',
  sender: 'alice@example.com',
  recipients: ['support@example.com', 'ops@example.com'],
  subject: 'Invoice 42',
  receivedAt: '2026-01-15T10:30:00.000Z',
  readAt: '2026-01-15T11:00:00.000Z',
  hasAttachments: true,
  snippet: 'HIDDEN SNIPPET SHOULD NEVER APPEAR',
  attachments: [
    {
      id: 100,
      partId: 'PARTID-SECRET',
      sha256: 'SHA256-SECRET',
      filename: 'invoice.pdf',
      mimeType: 'application/pdf',
      sizeBytes: 2048,
      status: 'NOT_DOWNLOADED',
    },
    {
      id: 101,
      filename: undefined,
      mimeType: undefined,
      sizeBytes: 512,
      status: 'DOWNLOADED',
    },
    {
      id: 102,
      filename: 'archived.zip',
      mimeType: 'application/zip',
      sizeBytes: undefined,
      status: 'PURGED',
    },
    {
      id: 103,
      filename: 'broken.bin',
      mimeType: 'application/octet-stream',
      sizeBytes: 1024 * 1024,
      status: 'ERROR',
    },
    {
      id: 104,
      filename: 'unknown.dat',
      mimeType: 'application/octet-stream',
      sizeBytes: 0,
      status: 'FUTURE_STATUS',
    },
  ],
};

const SMALL_DETAIL = {
  id: 15,
  sender: 'alice@example.com',
  recipients: ['support@example.com'],
  subject: 'Invoice 42',
  receivedAt: '2026-01-15T10:30:00.000Z',
  hasAttachments: true,
  attachments: [
    {
      id: 100,
      filename: 'invoice.pdf',
      mimeType: 'application/pdf',
      sizeBytes: 2048,
      status: 'NOT_DOWNLOADED',
    },
    {
      id: 101,
      filename: 'other.txt',
      mimeType: 'text/plain',
      sizeBytes: 512,
      status: 'DOWNLOADED',
    },
  ],
};

function formattedDateTime(iso: string): string {
  return new Intl.DateTimeFormat('es-ES', {
    dateStyle: 'medium',
    timeStyle: 'medium',
  }).format(new Date(iso));
}

function buttonByText(element: HTMLElement, label: string): HTMLButtonElement | undefined {
  return Array.from(element.querySelectorAll<HTMLButtonElement>('button')).find(
    (button) => button.textContent?.trim() === label,
  );
}

function attachmentItems(element: HTMLElement): HTMLElement[] {
  return Array.from(
    element.querySelectorAll<HTMLElement>('li.app-mail-message-detail__attachment'),
  );
}

describe('MailMessageDetailDialogComponent', () => {
  let httpMock: HttpTestingController;
  let dialogRef: { close: ReturnType<typeof vi.fn> };
  let fileSaver: { save: ReturnType<typeof vi.fn> };

  function configure(): void {
    dialogRef = { close: vi.fn() };
    fileSaver = { save: vi.fn() };
    TestBed.configureTestingModule({
      imports: [MailMessageDetailDialogComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
        { provide: MAT_DIALOG_DATA, useValue: { messageId: 15 } },
        { provide: MatDialogRef, useValue: dialogRef },
        { provide: FileSaverService, useValue: fileSaver },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  }

  beforeEach(() => {
    localStorage.clear();
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
    document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
  });

  async function create(): Promise<{
    fixture: ComponentFixture<MailMessageDetailDialogComponent>;
    element: HTMLElement;
  }> {
    const fixture = TestBed.createComponent(MailMessageDetailDialogComponent);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  async function waitForDownloadState(
    fixture: ComponentFixture<MailMessageDetailDialogComponent>,
    check: () => void,
  ): Promise<void> {
    await vi.waitFor(() => {
      fixture.detectChanges();
      check();
    });
  }

  it('loads the message metadata and attachments without body, snippet, partId or sha256', async () => {
    configure();
    const { fixture, element } = await create();

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(DETAIL);
    fixture.detectChanges();

    expect(element.querySelector('h2')?.textContent).toContain('Email details');
    expect(element.textContent).toContain('alice@example.com');
    expect(element.textContent).toContain('support@example.com');
    expect(element.textContent).toContain('ops@example.com');
    expect(element.textContent).toContain('Invoice 42');
    expect(element.textContent).toContain(formattedDateTime('2026-01-15T10:30:00.000Z'));
    expect(element.textContent).toContain('Read on');
    expect(element.textContent).toContain(formattedDateTime('2026-01-15T11:00:00.000Z'));
    expect(element.textContent).toContain('With attachments');

    const text = element.textContent ?? '';
    expect(text).not.toContain('HIDDEN SNIPPET');
    expect(text).not.toContain('PARTID-SECRET');
    expect(text).not.toContain('SHA256-SECRET');

    const section = element.querySelector('section[aria-label="Attachments"]');
    expect(section).not.toBeNull();
    const items = attachmentItems(element);
    expect(items).toHaveLength(5);

    expect(items[0]?.textContent).toContain('invoice.pdf');
    expect(items[0]?.textContent).toContain('application/pdf');
    expect(items[0]?.textContent).toContain('2.0 KB');
    expect(items[0]?.textContent).toContain('Not downloaded');
    expect(items[0]?.querySelector('.app-mail-status')?.className).toBe(
      'app-mail-status app-mail-status--neutral',
    );
    expect(
      items[0]?.querySelector('button')?.getAttribute('aria-label'),
    ).toBe('Download attachment invoice.pdf');

    expect(items[1]?.textContent).toContain('Unnamed');
    expect(items[1]?.textContent).toContain('Unknown type');
    expect(items[1]?.textContent).toContain('512 B');
    expect(items[1]?.textContent).toContain('Downloaded');
    expect(items[1]?.querySelector('.app-mail-status')?.className).toBe(
      'app-mail-status app-mail-status--success',
    );
    expect(items[1]?.querySelector('button')?.getAttribute('aria-label')).toBe(
      'Download attachment Unnamed',
    );

    expect(items[2]?.textContent).toContain('archived.zip');
    expect(items[2]?.textContent).toContain('Purged');
    expect(items[2]?.textContent).toContain('—');
    expect(items[2]?.querySelector('.app-mail-status')?.className).toBe(
      'app-mail-status app-mail-status--muted',
    );

    expect(items[3]?.textContent).toContain('1.0 MB');
    expect(items[3]?.textContent).toContain('Error');
    expect(items[3]?.querySelector('.app-mail-status')?.className).toBe(
      'app-mail-status app-mail-status--error',
    );

    expect(items[4]?.textContent).toContain('0 B');
    expect(items[4]?.textContent).toContain('Unknown');
    expect(items[4]?.querySelector('.app-mail-status')?.className).toBe(
      'app-mail-status app-mail-status--neutral',
    );

    buttonByText(element, 'Close')?.click();
    expect(dialogRef.close).toHaveBeenCalledTimes(1);
  });

  it('shows fallbacks when there are no recipients, subject, dates or attachments', async () => {
    configure();
    const { fixture, element } = await create();
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush({
      id: 15,
      hasAttachments: false,
      attachments: [],
    });
    fixture.detectChanges();

    expect(element.textContent).toContain('No recipients');
    expect(element.textContent).toContain('No subject');
    expect(element.textContent).toContain('No attachments');
    expect(element.textContent).toContain('This email has no attachments.');
    expect(element.textContent).not.toContain('Read on');
    expect(attachmentItems(element)).toHaveLength(0);
  });

  it('downloads attachments with progress per state, CSRF header, silenced codes, saving and reloading', async () => {
    configure();
    const { fixture, element } = await create();
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(DETAIL);
    fixture.detectChanges();

    const items = attachmentItems(element);
    const retrievingButton = items[0]?.querySelector<HTMLButtonElement>('button');
    retrievingButton?.click();
    fixture.detectChanges();

    expect(retrievingButton?.disabled).toBe(true);
    expect(items[0]?.getAttribute('aria-busy')).toBe('true');
    expect(items[0]?.querySelector('[role="status"]')?.textContent?.trim()).toBe(
      'Retrieving from Gmail, this may take a while…',
    );

    const request = httpMock.expectOne('/api/v1/mailbox/attachments/100/download');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(SILENCED_ERROR_CODES)).toEqual([
      'ATTACHMENT_DOWNLOAD_TIMEOUT',
      'MAIL_ACCOUNT_NOT_AVAILABLE',
    ]);
    const blob = new Blob(['pdf-content'], { type: 'application/pdf' });
    request.flush(blob);

    expect(fileSaver.save).toHaveBeenCalledWith(blob, 'invoice.pdf');
    const reload = httpMock.expectOne('/api/v1/mailbox/messages/15');
    reload.flush({
      ...DETAIL,
      attachments: [
        { ...DETAIL.attachments[0], status: 'DOWNLOADED' },
        ...DETAIL.attachments.slice(1),
      ],
    });
    fixture.detectChanges();

    expect(fileSaver.save).toHaveBeenCalledTimes(1);
    expect(attachmentItems(element)[0]?.textContent).toContain('Downloaded');
    expect(attachmentItems(element)[0]?.querySelector('[role="status"]')).toBeNull();
    expect(attachmentItems(element)[0]?.getAttribute('aria-busy')).toBeNull();
    expect(dialogRef.close).not.toHaveBeenCalled();

    const downloadedButton = attachmentItems(element)[1]?.querySelector<HTMLButtonElement>('button');
    downloadedButton?.click();
    fixture.detectChanges();
    expect(attachmentItems(element)[1]?.querySelector('[role="status"]')?.textContent?.trim()).toBe(
      'Downloading…',
    );
    const secondRequest = httpMock.expectOne('/api/v1/mailbox/attachments/101/download');
    secondRequest.flush(new Blob(['text'], { type: 'text/plain' }));
    expect(fileSaver.save).toHaveBeenNthCalledWith(
      2,
      expect.any(Blob),
      'Unnamed',
    );
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(DETAIL);
    fixture.detectChanges();

    const purgedButton = attachmentItems(element)[2]?.querySelector<HTMLButtonElement>('button');
    purgedButton?.click();
    fixture.detectChanges();
    expect(attachmentItems(element)[2]?.querySelector('[role="status"]')?.textContent?.trim()).toBe(
      'Retrieving from Gmail, this may take a while…',
    );
    const purgedRequest = httpMock.expectOne('/api/v1/mailbox/attachments/102/download');
    purgedRequest.flush(new Blob(['zip']));
    expect(fileSaver.save).toHaveBeenNthCalledWith(3, expect.any(Blob), 'archived.zip');
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(DETAIL);
    fixture.detectChanges();
  });

  it('sanitizes the filename used to save the blob', async () => {
    configure();
    const { fixture, element } = await create();
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush({
      ...DETAIL,
      attachments: [
        {
          id: 200,
          filename: '../evil/na"me\u0000.pdf',
          mimeType: 'application/pdf',
          sizeBytes: 10,
          status: 'NOT_DOWNLOADED',
        },
      ],
    });
    fixture.detectChanges();

    attachmentItems(element)[0]?.querySelector<HTMLButtonElement>('button')?.click();
    httpMock
      .expectOne('/api/v1/mailbox/attachments/200/download')
      .flush(new Blob(['data']));
    expect(fileSaver.save).toHaveBeenCalledWith(expect.any(Blob), '..evilname.pdf');
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(SMALL_DETAIL);
    fixture.detectChanges();
  });

  it('shows timeout and account unavailable messages from blob error bodies with retry', async () => {
    configure();
    const { fixture, element } = await create();
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(DETAIL);
    fixture.detectChanges();

    attachmentItems(element)[0]?.querySelector<HTMLButtonElement>('button')?.click();
    httpMock
      .expectOne('/api/v1/mailbox/attachments/100/download')
      .flush(
        new Blob([JSON.stringify({ code: 'ATTACHMENT_DOWNLOAD_TIMEOUT' })]),
        { status: 504, statusText: 'Gateway Timeout' },
      );
    await waitForDownloadState(fixture, () => {
      expect(attachmentItems(element)[0]?.querySelector('[role="alert"]')).not.toBeNull();
    });

    expect(attachmentItems(element)[0]?.querySelector('[role="status"]')).toBeNull();
    expect(attachmentItems(element)[0]?.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'The download took too long. Please try again.',
    );
    expect(attachmentItems(element)[0]?.querySelector('button')?.disabled).toBe(false);
    const retry = attachmentItems(element)[0]?.querySelectorAll<HTMLButtonElement>('button')[1];
    expect(retry?.textContent?.trim()).toBe('Retry');
    expect(retry?.getAttribute('aria-label')).toBe(
      'Retry downloading attachment invoice.pdf',
    );

    retry?.click();
    fixture.detectChanges();
    expect(attachmentItems(element)[0]?.querySelector('[role="alert"]')).toBeNull();
    expect(attachmentItems(element)[0]?.querySelector('[role="status"]')?.textContent?.trim()).toBe(
      'Retrieving from Gmail, this may take a while…',
    );
    httpMock
      .expectOne('/api/v1/mailbox/attachments/100/download')
      .flush(new Blob(['ok']));
    expect(fileSaver.save).toHaveBeenCalledWith(expect.any(Blob), 'invoice.pdf');
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(DETAIL);
    fixture.detectChanges();

    attachmentItems(element)[1]?.querySelector<HTMLButtonElement>('button')?.click();
    httpMock
      .expectOne('/api/v1/mailbox/attachments/101/download')
      .flush(new Blob([JSON.stringify({ code: 'MAIL_ACCOUNT_NOT_AVAILABLE' })]), {
        status: 409,
        statusText: 'Conflict',
      });
    await waitForDownloadState(fixture, () => {
      expect(attachmentItems(element)[1]?.querySelector('[role="alert"]')).not.toBeNull();
    });
    expect(attachmentItems(element)[1]?.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'The mail account is not available to download the attachment. Please try again.',
    );
    expect(
      attachmentItems(element)[1]?.querySelectorAll<HTMLButtonElement>('button')[1]?.textContent?.trim(),
    ).toBe('Retry');
  });

  it('clears progress on other download errors without closing the dialog or showing a local error', async () => {
    configure();
    const { fixture, element } = await create();
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(SMALL_DETAIL);
    fixture.detectChanges();

    attachmentItems(element)[0]?.querySelector<HTMLButtonElement>('button')?.click();
    httpMock
      .expectOne('/api/v1/mailbox/attachments/100/download')
      .flush(new Blob([JSON.stringify({ code: 'SERVER_ERROR' })]), {
        status: 500,
        statusText: 'Server Error',
      });
    await waitForDownloadState(fixture, () => {
      expect(attachmentItems(element)[0]?.querySelector('[role="status"]')).toBeNull();
    });

    expect(attachmentItems(element)[0]?.querySelector('[role="status"]')).toBeNull();
    expect(attachmentItems(element)[0]?.querySelector('[role="alert"]')).toBeNull();
    expect(attachmentItems(element)[0]?.querySelector<HTMLButtonElement>('button')?.disabled).toBe(
      false,
    );
    expect(fileSaver.save).not.toHaveBeenCalled();
    expect(dialogRef.close).not.toHaveBeenCalled();
  });

  it('handles concurrent downloads independently by attachment id', async () => {
    configure();
    const { fixture, element } = await create();
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(SMALL_DETAIL);
    fixture.detectChanges();

    attachmentItems(element)[0]?.querySelector<HTMLButtonElement>('button')?.click();
    attachmentItems(element)[1]?.querySelector<HTMLButtonElement>('button')?.click();
    fixture.detectChanges();

    expect(attachmentItems(element)[0]?.querySelector('[role="status"]')?.textContent?.trim()).toBe(
      'Retrieving from Gmail, this may take a while…',
    );
    expect(attachmentItems(element)[1]?.querySelector('[role="status"]')?.textContent?.trim()).toBe(
      'Downloading…',
    );
    httpMock
      .expectOne('/api/v1/mailbox/attachments/100/download')
      .flush(new Blob(['first']));
    expect(fileSaver.save).toHaveBeenNthCalledWith(1, expect.any(Blob), 'invoice.pdf');
    expect(attachmentItems(element)[1]?.querySelector('[role="status"]')?.textContent?.trim()).toBe(
      'Downloading…',
    );
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(SMALL_DETAIL);
    httpMock
      .expectOne('/api/v1/mailbox/attachments/101/download')
      .flush(new Blob(['second']));
    expect(fileSaver.save).toHaveBeenNthCalledWith(2, expect.any(Blob), 'other.txt');
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(SMALL_DETAIL);
    fixture.detectChanges();
  });

  it('shows a load error with retry and recovers', async () => {
    configure();
    const { fixture, element } = await create();
    httpMock
      .expectOne('/api/v1/mailbox/messages/15')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The email details could not be loaded.',
    );
    element.querySelector<HTMLButtonElement>('app-error-state button')?.click();
    httpMock.expectOne('/api/v1/mailbox/messages/15').flush(DETAIL);
    fixture.detectChanges();
    expect(element.textContent).toContain('Invoice 42');
    expect(dialogRef.close).not.toHaveBeenCalled();
  });

  it('closes the dialog on navigation errors but keeps it open for CSRF errors', async () => {
    configure();
    const first = await create();
    httpMock
      .expectOne('/api/v1/mailbox/messages/15')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    first.fixture.detectChanges();
    expect(dialogRef.close).toHaveBeenCalledTimes(1);

    TestBed.resetTestingModule();
    configure();
    const second = await create();
    httpMock
      .expectOne('/api/v1/mailbox/messages/15')
      .flush({ code: 'FORBIDDEN' }, { status: 403, statusText: 'Forbidden' });
    second.fixture.detectChanges();
    expect(dialogRef.close).toHaveBeenCalledTimes(1);

    TestBed.resetTestingModule();
    configure();
    const third = await create();
    httpMock
      .expectOne('/api/v1/mailbox/messages/15')
      .flush({ code: 'CSRF_TOKEN_INVALID' }, { status: 403, statusText: 'Forbidden' });
    third.fixture.detectChanges();
    expect(dialogRef.close).not.toHaveBeenCalled();
    expect(third.element.querySelector('app-error-state')?.textContent).toContain(
      'The email details could not be loaded.',
    );
  });
});
