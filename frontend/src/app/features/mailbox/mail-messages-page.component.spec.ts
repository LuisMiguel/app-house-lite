import { type DebugElement, signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FormControl, FormGroup } from '@angular/forms';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatDialog } from '@angular/material/dialog';
import { MatPaginator } from '@angular/material/paginator';
import { MatSelect } from '@angular/material/select';
import { By } from '@angular/platform-browser';
import { NavigationEnd, provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { filter, firstValueFrom } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { MailAccountPageResponse } from '../../core/api/generated/models/mail-account-page-response';
import type { MailMessagePageResponse } from '../../core/api/generated/models/mail-message-page-response';
import type { MailSyncStateResponse } from '../../core/api/generated/models/mail-sync-state-response';
import { AccessService } from '../../core/access.service';
import { ViewportService } from '../../core/layout/viewport.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { MailMessageDetailDialogComponent } from './mail-message-detail-dialog.component';
import {
  localMinuteEndToIso,
  localMinuteStartToIso,
} from './mail-messages-query';
import { MailMessagesPageComponent } from './mail-messages-page.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const ACCOUNTS_PAGE: MailAccountPageResponse = {
  content: [
    {
      id: 5,
      name: 'Support',
      email: 'support@example.com',
      groupId: 1,
      status: 'CONNECTED',
      version: 2,
    },
    {
      id: 6,
      name: '',
      status: 'PENDING_AUTH',
      version: 1,
    },
  ],
  page: 0,
  size: 100,
  totalElements: 2,
  totalPages: 1,
};

const MESSAGES_PAGE: MailMessagePageResponse = {
  content: [
    {
      id: 11,
      accountId: 5,
      threadId: 'thread-1',
      sender: 'alice@example.com',
      recipients: ['support@example.com'],
      subject: 'Invoice 42',
      receivedAt: '2026-01-15T10:30:00.000Z',
      hasAttachments: true,
      snippet: 'SECRET SNIPPET SHOULD NEVER APPEAR',
    },
    {
      id: 12,
      accountId: 5,
      threadId: 'thread-2',
      sender: 'bob@example.com',
      recipients: [],
      subject: 'Without date',
      receivedAt: undefined,
      hasAttachments: false,
      snippet: 'ANOTHER SECRET SNIPPET',
    },
  ],
  page: 0,
  size: 20,
  totalElements: 25,
  totalPages: 2,
};

const EMPTY_PAGE: MailMessagePageResponse = {
  content: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
};

const SYNC_STATE: MailSyncStateResponse = {
  accountId: 5,
  inProgress: true,
  lastSyncAt: '2026-01-15T09:00:00.000Z',
  result: 'SUCCESS',
  newMessagesCount: 4,
  watermark: 'w-1',
};

type FiltersForm = FormGroup<{
  sender: FormControl<string>;
  subject: FormControl<string>;
  from: FormControl<string>;
  to: FormControl<string>;
}>;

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

interface Opened {
  readonly harness: RouterTestingHarness;
  readonly element: HTMLElement;
  readonly debug: DebugElement;
}

describe('MailMessagesPageComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;
  let dialog: { open: ReturnType<typeof vi.fn> };
  let canWriteFlag: boolean;

  beforeEach(() => {
    localStorage.clear();
    document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
    canWriteFlag = true;
    viewport = new ViewportStub();
    dialog = { open: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'mantenimiento/correo/mensajes', component: MailMessagesPageComponent },
          { path: 'mantenimiento/correo', component: MailMessagesPageComponent },
        ]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
        { provide: ViewportService, useValue: viewport },
        { provide: MatDialog, useValue: dialog },
        {
          provide: AccessService,
          useValue: { canWrite: vi.fn(() => canWriteFlag) },
        },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
    document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
  });

  async function open(url = '/mantenimiento/correo/mensajes'): Promise<Opened> {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url);
    harness.detectChanges();
    const element = harness.routeNativeElement as HTMLElement;
    return { harness, element, debug: harness.fixture.debugElement };
  }

  async function settle(harness: RouterTestingHarness): Promise<void> {
    await Promise.resolve();
    harness.detectChanges();
    await Promise.resolve();
    harness.detectChanges();
    await harness.fixture.whenStable();
    harness.detectChanges();
  }

  async function navigateWhile(
    harness: RouterTestingHarness,
    action: () => void,
  ): Promise<void> {
    const router = TestBed.inject(Router);
    const done = firstValueFrom(
      router.events.pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      ),
    );
    action();
    await done;
    await settle(harness);
  }

  async function openLoaded(url = '/mantenimiento/correo/mensajes?account=5'): Promise<Opened> {
    const opened = await open(url);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=100').flush(ACCOUNTS_PAGE);
    opened.harness.detectChanges();
    await settle(opened.harness);
    return opened;
  }

  function expectMessages(
    accountId: number,
    expected: Record<string, string>,
  ): ReturnType<HttpTestingController['expectOne']> {
    const request = httpMock.expectOne((req) => {
      if (req.url !== `/api/v1/mailbox/accounts/${accountId}/messages`) {
        return false;
      }
      return Object.entries(expected).every(
        ([key, value]) => req.params.get(key) === value,
      );
    });
    return request;
  }

  function flushInitialRequests(
    harness: RouterTestingHarness,
    messagesPage: MailMessagePageResponse = MESSAGES_PAGE,
    syncState: MailSyncStateResponse = SYNC_STATE,
    accountId = 5,
  ): void {
    expectMessages(accountId, { page: '0', size: '20' }).flush(messagesPage);
    httpMock.expectOne(`/api/v1/mailbox/accounts/${accountId}/sync-state`).flush(syncState);
    harness.detectChanges();
  }

  function formOf(harness: RouterTestingHarness): FiltersForm {
    const debug = harness.fixture.debugElement.query(By.directive(MailMessagesPageComponent));
    return (debug.componentInstance as unknown as { form: FiltersForm }).form;
  }

  function accountSelect(harness: RouterTestingHarness): MatSelect {
    return harness.fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;
  }

  function paginatorOf(harness: RouterTestingHarness): MatPaginator {
    return harness.fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
  }

  it('normalizes the URL to the first visible account and renders the desktop list, sync panel and detail shortcut', async () => {
    const { harness, element } = await open();
    expect(element.querySelector('app-loading-state')).not.toBeNull();

    const router = TestBed.inject(Router);
    const navigation = firstValueFrom(
      router.events.pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      ),
    );
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=100').flush(ACCOUNTS_PAGE);
    await navigation;
    await settle(harness);

    expect(router.parseUrl(router.url).queryParamMap.get('account')).toBe('5');
    expect(router.parseUrl(router.url).queryParamMap.get('page')).toBeNull();
    expect(router.parseUrl(router.url).queryParamMap.get('size')).toBeNull();

    expectMessages(5, { page: '0', size: '20' }).flush(MESSAGES_PAGE);
    httpMock.expectOne('/api/v1/mailbox/accounts/5/sync-state').flush(SYNC_STATE);
    harness.detectChanges();
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(element.querySelector('h1')?.textContent).toContain('Synced emails');
    expect(element.textContent).toContain(
      'Browse the synced emails of an account and trigger manual synchronization.',
    );
    expect(element.querySelector('.app-mail-messages-page__readonly')).toBeNull();

    const select = accountSelect(harness);
    expect(
      element.querySelector('.app-mail-messages-page__account mat-select')?.getAttribute('aria-label'),
    ).toBe('Select mail account');
    expect(select.options.map((option) => option.value)).toEqual([5, 6]);
    expect(select.options.map((option) => option.viewValue)).toEqual([
      'Support (support@example.com)',
      '#6',
    ]);

    const syncPanel = element.querySelector('section[aria-label="Synchronization"]');
    expect(syncPanel?.textContent).toContain('Synchronization in progress');
    expect(syncPanel?.querySelector('[role="status"]')?.textContent?.trim()).toBe(
      'Synchronization in progress',
    );
    expect(syncPanel?.textContent).toContain('Last synchronization');
    expect(syncPanel?.textContent).toContain(formattedDateTime('2026-01-15T09:00:00.000Z'));
    expect(syncPanel?.textContent).toContain('Result');
    expect(syncPanel?.textContent).toContain('Successful');
    expect(syncPanel?.textContent).toContain('New emails');
    expect(syncPanel?.textContent).toContain('4');
    const trigger = syncPanel?.querySelector<HTMLButtonElement>('button');
    expect(trigger?.textContent?.trim()).toBe('Sync now');
    expect(trigger?.getAttribute('aria-label')).toBe(
      'Sync account Support (support@example.com) now',
    );
    expect(trigger?.disabled).toBe(false);

    const table = element.querySelector('table');
    expect(table?.getAttribute('aria-label')).toBe('Synced emails list');
    const headers = Array.from(table?.querySelectorAll('th') ?? []).map((th) =>
      th.textContent?.trim(),
    );
    expect(headers).toEqual(['Sender', 'Subject', 'Received on', 'Attachments', 'Actions']);
    const rows = Array.from(table?.querySelectorAll('tbody tr') ?? []);
    expect(rows).toHaveLength(2);
    expect(rows[0]?.textContent).toContain('alice@example.com');
    expect(rows[0]?.textContent).toContain('Invoice 42');
    expect(rows[0]?.textContent).toContain(formattedDateTime('2026-01-15T10:30:00.000Z'));
    expect(rows[0]?.textContent).toContain('With attachments');
    expect(rows[1]?.textContent).toContain('bob@example.com');
    expect(rows[1]?.textContent).toContain('Without date');
    expect(rows[1]?.querySelectorAll('td')[2]?.textContent?.trim()).toBe('—');
    expect(rows[1]?.textContent).toContain('No attachments');
    expect(element.textContent).not.toContain('SECRET SNIPPET');
    expect(element.textContent).not.toContain('ANOTHER SECRET SNIPPET');

    const detailButtons = Array.from(table?.querySelectorAll('button') ?? []);
    expect(detailButtons).toHaveLength(2);
    expect(detailButtons[0]?.getAttribute('aria-label')).toBe(
      'View details of email Invoice 42',
    );
    expect(detailButtons[1]?.getAttribute('aria-label')).toBe(
      'View details of email Without date',
    );
    detailButtons[0]?.click();
    expect(dialog.open).toHaveBeenCalledWith(MailMessageDetailDialogComponent, {
      data: { messageId: 11 },
      width: 'min(48rem, 95vw)',
      autoFocus: 'dialog',
      restoreFocus: true,
    });

    const paginator = paginatorOf(harness);
    expect(paginator.length).toBe(25);
    expect(paginator.pageIndex).toBe(0);
    expect(paginator.pageSize).toBe(20);
    expect(paginator.pageSizeOptions).toEqual([10, 20, 50]);
    expect(element.querySelector('mat-paginator')?.getAttribute('aria-label')).toBe(
      'Emails pagination',
    );
  });

  it('shows the no-accounts empty state with a link to mail accounts', async () => {
    const { harness, element } = await open();
    httpMock
      .expectOne('/api/v1/mailbox/accounts?page=0&size=100')
      .flush({ content: [], page: 0, size: 100, totalElements: 0, totalPages: 0 });
    harness.detectChanges();
    await settle(harness);

    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no visible mail accounts.',
    );
    const link = element.querySelector('a[href="/mantenimiento/correo"]');
    expect(link?.textContent?.trim()).toBe('Go to mail accounts');
    expect(element.querySelector('mat-select')).toBeNull();
    httpMock.expectNone((req) => req.url.includes('/messages'));
    httpMock.expectNone((req) => req.url.includes('/sync-state'));
  });

  it('retries account loading errors and recovers with the normalized URL and list', async () => {
    const { harness, element } = await open();
    httpMock
      .expectOne('/api/v1/mailbox/accounts?page=0&size=100')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    harness.detectChanges();
    await settle(harness);

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The mail accounts could not be loaded.',
    );
    expect(element.querySelector('mat-select')).toBeNull();

    const router = TestBed.inject(Router);
    const navigation = firstValueFrom(
      router.events.pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      ),
    );
    element.querySelector<HTMLButtonElement>('app-error-state button')?.click();
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=100').flush(ACCOUNTS_PAGE);
    await navigation;
    await settle(harness);

    expect(router.parseUrl(router.url).queryParamMap.get('account')).toBe('5');
    flushInitialRequests(harness);
    expect(element.querySelector('table')).not.toBeNull();
  });

  it('replaces an unknown URL account with the first visible account', async () => {
    const { harness } = await open('/mantenimiento/correo/mensajes?account=999');
    const router = TestBed.inject(Router);
    const navigation = firstValueFrom(
      router.events.pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      ),
    );
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=100').flush(ACCOUNTS_PAGE);
    await navigation;
    await settle(harness);

    expect(router.parseUrl(router.url).queryParamMap.get('account')).toBe('5');
    flushInitialRequests(harness);
  });

  it('hides synchronization for readers and shows read-only notice, never-synced panel and empty list', async () => {
    canWriteFlag = false;
    const { harness, element } = await openLoaded();
    httpMock.expectOne('/api/v1/mailbox/accounts/5/messages?page=0&size=20').flush(EMPTY_PAGE);
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5/sync-state')
      .flush({ accountId: 5, inProgress: false });
    harness.detectChanges();

    const readonly = element.querySelector('.app-mail-messages-page__readonly');
    expect(readonly?.getAttribute('role')).toBe('status');
    expect(readonly?.textContent).toContain('You have read-only access to emails.');
    expect(buttonByText(element, 'Sync now')).toBeUndefined();
    expect(element.textContent).not.toContain('Synchronization in progress');
    expect(element.textContent).toContain('No synchronizations yet');
    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no synced emails to display.',
    );
    expect(element.querySelector('mat-paginator')).toBeNull();
    httpMock.expectNone((req) => req.url.endsWith('/sync'));
  });

  it('renders cards and collapsible filters on mobile', async () => {
    viewport.setDesktop(false);
    const { harness, element } = await openLoaded();
    flushInitialRequests(harness);

    expect(element.querySelector('table')).toBeNull();
    expect(element.querySelector('mat-paginator')).not.toBeNull();

    const toggle = element.querySelector<HTMLButtonElement>(
      '.app-mail-messages-page__filters-toggle',
    );
    expect(toggle?.getAttribute('aria-expanded')).toBe('false');
    expect(toggle?.getAttribute('aria-controls')).toBe('mail-messages-filters-panel');
    expect(toggle?.getAttribute('aria-label')).toBe('Show or hide filters');
    expect(toggle?.textContent?.trim()).toBe('Show filters');
    expect(element.querySelector('form')).toBeNull();

    toggle?.click();
    harness.detectChanges();
    expect(toggle?.getAttribute('aria-expanded')).toBe('true');
    expect(toggle?.textContent?.trim()).toBe('Hide filters');
    const form = element.querySelector('form');
    expect(form?.id).toBe('mail-messages-filters-panel');
    expect(form?.getAttribute('aria-label')).toBe('Email filters');

    toggle?.click();
    harness.detectChanges();
    expect(toggle?.getAttribute('aria-expanded')).toBe('false');
    expect(element.querySelector('form')).toBeNull();

    const list = element.querySelector('ul');
    expect(list?.getAttribute('aria-label')).toBe('Synced emails');
    const cards = Array.from(list?.querySelectorAll('li') ?? []);
    expect(cards).toHaveLength(2);
    expect(cards[0]?.textContent).toContain('alice@example.com');
    expect(cards[0]?.textContent).toContain('Invoice 42');
    expect(cards[0]?.textContent).toContain('With attachments');
    expect(cards[1]?.textContent).toContain('Without date');
    expect(cards[1]?.textContent).toContain('No attachments');
    const detailButtons = Array.from(list?.querySelectorAll('button') ?? []);
    expect(detailButtons).toHaveLength(2);
    detailButtons[1]?.click();
    expect(dialog.open).toHaveBeenCalledWith(MailMessageDetailDialogComponent, {
      data: { messageId: 12 },
      width: 'min(48rem, 95vw)',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
  });

  it('writes applied and cleared filters to the canonical URL and validates length and range', async () => {
    const { harness, element } = await openLoaded(
      '/mantenimiento/correo/mensajes?account=5&page=2&size=10',
    );
    expectMessages(5, { page: '2', size: '10' }).flush(MESSAGES_PAGE);
    httpMock.expectOne('/api/v1/mailbox/accounts/5/sync-state').flush(SYNC_STATE);
    harness.detectChanges();

    const router = TestBed.inject(Router);
    const form = formOf(harness);
    const urlBeforeInvalid = router.url;

    form.controls.sender.setValue('x'.repeat(501));
    buttonByText(element, 'Apply')?.click();
    harness.detectChanges();
    expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'Sender cannot exceed 500 characters.',
    );
    expect(router.url).toBe(urlBeforeInvalid);

    form.controls.sender.setValue('');
    form.controls.subject.setValue('y'.repeat(1001));
    buttonByText(element, 'Apply')?.click();
    harness.detectChanges();
    expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'Subject cannot exceed 1000 characters.',
    );
    expect(router.url).toBe(urlBeforeInvalid);

    form.controls.subject.setValue('');
    form.controls.from.setValue('2026-01-15T12:00');
    form.controls.to.setValue('2026-01-15T11:00');
    buttonByText(element, 'Apply')?.click();
    harness.detectChanges();
    expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'The start date cannot be later than the end date.',
    );
    expect(router.url).toBe(urlBeforeInvalid);
    httpMock.expectNone((req) => req.url.includes('/messages'));

    form.controls.sender.setValue('  alice  ');
    form.controls.subject.setValue('  Invoice 42  ');
    form.controls.from.setValue('2026-01-15T10:00');
    form.controls.to.setValue('2026-01-15T11:00');
    const expectedFrom = localMinuteStartToIso('2026-01-15T10:00');
    const expectedTo = localMinuteEndToIso('2026-01-15T11:00');

    await navigateWhile(harness, () => buttonByText(element, 'Apply')?.click());
    const params = router.parseUrl(router.url).queryParamMap;
    expect(params.get('account')).toBe('5');
    expect(params.get('sender')).toBe('alice');
    expect(params.get('subject')).toBe('Invoice 42');
    expect(params.get('from')).toBe(expectedFrom);
    expect(params.get('to')).toBe(expectedTo);
    expect(params.get('page')).toBeNull();
    expect(params.get('size')).toBe('10');

    expectMessages(5, {
      page: '0',
      size: '10',
      sender: 'alice',
      subject: 'Invoice 42',
      from: expectedFrom ?? '',
      to: expectedTo ?? '',
    }).flush(MESSAGES_PAGE);
    harness.detectChanges();

    await navigateWhile(harness, () => buttonByText(element, 'Clear')?.click());
    const cleared = router.parseUrl(router.url).queryParamMap;
    expect(cleared.get('account')).toBe('5');
    expect(cleared.get('size')).toBe('10');
    expect(cleared.get('sender')).toBeNull();
    expect(cleared.get('subject')).toBeNull();
    expect(cleared.get('from')).toBeNull();
    expect(cleared.get('to')).toBeNull();
    expect(cleared.get('page')).toBeNull();
    expect(form.controls.sender.value).toBe('');
    expect(form.controls.subject.value).toBe('');
    expect(form.controls.from.value).toBe('');
    expect(form.controls.to.value).toBe('');

    const clearedRequest = httpMock.expectOne(
      (req) =>
        req.url === '/api/v1/mailbox/accounts/5/messages' &&
        req.params.get('page') === '0' &&
        req.params.get('size') === '10' &&
        !req.params.has('sender') &&
        !req.params.has('subject') &&
        !req.params.has('from') &&
        !req.params.has('to'),
    );
    clearedRequest.flush(EMPTY_PAGE);
    harness.detectChanges();
    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no synced emails to display.',
    );
    httpMock.expectNone('/api/v1/mailbox/accounts/5/sync-state');
  });

  it('shows a distinct empty state when filters are active', async () => {
    const { harness, element } = await openLoaded(
      '/mantenimiento/correo/mensajes?account=5&sender=alice',
    );
    expectMessages(5, { page: '0', size: '20', sender: 'alice' }).flush(EMPTY_PAGE);
    httpMock.expectOne('/api/v1/mailbox/accounts/5/sync-state').flush(SYNC_STATE);
    harness.detectChanges();

    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no emails matching the filters.',
    );
  });

  it('shows message and sync errors with retries without blocking each other', async () => {
    const { harness, element } = await openLoaded();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5/messages?page=0&size=20')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5/sync-state')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    harness.detectChanges();

    const errorStates = Array.from(element.querySelectorAll('app-error-state'));
    expect(errorStates).toHaveLength(2);
    expect(errorStates[0]?.textContent).toContain(
      'The synchronization status could not be loaded.',
    );
    expect(errorStates[1]?.textContent).toContain('The emails could not be loaded.');

    errorStates[0]?.querySelector<HTMLButtonElement>('button')?.click();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5/sync-state')
      .flush({ accountId: 5, inProgress: false, result: 'FAILED' });
    harness.detectChanges();
    expect(element.textContent).toContain('Failed');
    expect(element.querySelector('table')).toBeNull();

    Array.from(element.querySelectorAll('app-error-state'))
      .at(-1)
      ?.querySelector<HTMLButtonElement>('button')
      ?.click();
    httpMock.expectOne('/api/v1/mailbox/accounts/5/messages?page=0&size=20').flush(MESSAGES_PAGE);
    harness.detectChanges();
    expect(element.querySelector('table')?.textContent).toContain('Invoice 42');
  });

  it('updates page, size and account in the URL preserving filters and resets page on account change', async () => {
    const { harness } = await openLoaded(
      '/mantenimiento/correo/mensajes?account=5&sender=alice&page=1&size=10',
    );
    expectMessages(5, { page: '1', size: '10', sender: 'alice' }).flush(MESSAGES_PAGE);
    httpMock.expectOne('/api/v1/mailbox/accounts/5/sync-state').flush(SYNC_STATE);
    harness.detectChanges();

    const router = TestBed.inject(Router);

    await navigateWhile(harness, () =>
      paginatorOf(harness).page.emit({ pageIndex: 2, pageSize: 10, length: 25 }),
    );
    let params = router.parseUrl(router.url).queryParamMap;
    expect(params.get('account')).toBe('5');
    expect(params.get('sender')).toBe('alice');
    expect(params.get('page')).toBe('2');
    expect(params.get('size')).toBe('10');
    expectMessages(5, { page: '2', size: '10', sender: 'alice' }).flush(MESSAGES_PAGE);
    harness.detectChanges();
    httpMock.expectNone('/api/v1/mailbox/accounts/5/sync-state');

    await navigateWhile(harness, () =>
      paginatorOf(harness).page.emit({ pageIndex: 2, pageSize: 50, length: 25 }),
    );
    params = router.parseUrl(router.url).queryParamMap;
    expect(params.get('account')).toBe('5');
    expect(params.get('sender')).toBe('alice');
    expect(params.get('page')).toBeNull();
    expect(params.get('size')).toBe('50');
    expectMessages(5, { page: '0', size: '50', sender: 'alice' }).flush(MESSAGES_PAGE);
    harness.detectChanges();

    await navigateWhile(harness, () => accountSelect(harness).valueChange.emit(6));
    params = router.parseUrl(router.url).queryParamMap;
    expect(params.get('account')).toBe('6');
    expect(params.get('sender')).toBe('alice');
    expect(params.get('page')).toBeNull();
    expect(params.get('size')).toBe('50');
    expectMessages(6, { page: '0', size: '50', sender: 'alice' }).flush({
      content: [
        {
          id: 21,
          accountId: 6,
          sender: 'other@example.com',
          subject: 'Other account message',
          hasAttachments: false,
        },
      ],
      page: 0,
      size: 50,
      totalElements: 1,
      totalPages: 1,
    });
    httpMock
      .expectOne('/api/v1/mailbox/accounts/6/sync-state')
      .flush({ accountId: 6, inProgress: false, result: null, newMessagesCount: null });
    harness.detectChanges();
    expect(router.parseUrl(router.url).queryParamMap.get('account')).toBe('6');
    expect(document.body.textContent).not.toBeNull();
  });

  it('goes back one page when a page becomes empty after data is trimmed', async () => {
    const { harness, element } = await openLoaded(
      '/mantenimiento/correo/mensajes?account=5&page=2',
    );
    expectMessages(5, { page: '2', size: '20' }).flush({
      content: [],
      page: 2,
      size: 20,
      totalElements: 25,
      totalPages: 2,
    });
    httpMock.expectOne('/api/v1/mailbox/accounts/5/sync-state').flush(SYNC_STATE);
    harness.detectChanges();

    const router = TestBed.inject(Router);
    const navigation = firstValueFrom(
      router.events.pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      ),
    );
    await navigation;
    await settle(harness);

    expect(router.parseUrl(router.url).queryParamMap.get('page')).toBe('1');
    expectMessages(5, { page: '1', size: '20' }).flush(MESSAGES_PAGE);
    harness.detectChanges();
    expect(paginatorOf(harness).pageIndex).toBe(1);
    expect(element.querySelector('table')?.textContent).toContain('Invoice 42');
  });

  it('grants messages from readers and never requests sync state again when only paging', async () => {
    const { harness, element } = await openLoaded(
      '/mantenimiento/correo/mensajes?account=5&page=0&size=20',
    );
    expectMessages(5, { page: '0', size: '20' }).flush(MESSAGES_PAGE);
    httpMock.expectOne('/api/v1/mailbox/accounts/5/sync-state').flush(SYNC_STATE);
    harness.detectChanges();

    await navigateWhile(harness, () =>
      paginatorOf(harness).page.emit({ pageIndex: 1, pageSize: 20, length: 25 }),
    );
    expectMessages(5, { page: '1', size: '20' }).flush(MESSAGES_PAGE);
    harness.detectChanges();
    httpMock.expectNone('/api/v1/mailbox/accounts/5/sync-state');
    expect(element.querySelector('table')?.textContent).toContain('Invoice 42');
  });

  it('triggers manual synchronization for admins and refreshes sync state and messages', async () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const { harness, element } = await openLoaded();
    expectMessages(5, { page: '0', size: '20' }).flush(MESSAGES_PAGE);
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5/sync-state')
      .flush({ accountId: 5, inProgress: false });
    harness.detectChanges();

    const trigger = Array.from(element.querySelectorAll<HTMLButtonElement>('button')).find(
      (button) => button.textContent?.trim() === 'Sync now',
    );
    expect(trigger).toBeDefined();
    trigger?.click();
    harness.detectChanges();
    expect(trigger?.disabled).toBe(true);

    const syncRequest = httpMock.expectOne('/api/v1/mailbox/accounts/5/sync');
    expect(syncRequest.request.method).toBe('POST');
    expect(syncRequest.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    syncRequest.flush(null, { status: 202, statusText: 'Accepted' });
    harness.detectChanges();

    expect(element.textContent).toContain('Synchronization started.');
    expect(element.querySelector('.app-mail-messages-page__sync-notice')?.getAttribute('role')).toBe(
      'status',
    );
    httpMock.expectOne('/api/v1/mailbox/accounts/5/sync-state').flush(SYNC_STATE);
    expectMessages(5, { page: '0', size: '20' }).flush(MESSAGES_PAGE);
    harness.detectChanges();
    expect(trigger?.disabled).toBe(false);
    expect(element.textContent).toContain('Synchronization in progress');
    expect(element.textContent).toContain('Successful');

    trigger?.click();
    harness.detectChanges();
    const conflict = httpMock.expectOne('/api/v1/mailbox/accounts/5/sync');
    expect(conflict.request.method).toBe('POST');
    conflict.flush(
      { code: 'SYNC_IN_PROGRESS' },
      { status: 409, statusText: 'Conflict' },
    );
    harness.detectChanges();

    expect(buttonByText(element, 'Sync now')?.disabled).toBe(false);
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5/sync-state')
      .flush({ accountId: 5, inProgress: true });
    harness.detectChanges();
    httpMock.expectNone((req) => req.url.includes('/messages'));
    expect(element.textContent).toContain('Synchronization in progress');
  });

  it('loads messages from the URL account when account loading fails', async () => {
    const { harness, element } = await open('/mantenimiento/correo/mensajes?account=5');
    httpMock
      .expectOne('/api/v1/mailbox/accounts?page=0&size=100')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    harness.detectChanges();
    await settle(harness);

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The mail accounts could not be loaded.',
    );
    expectMessages(5, { page: '0', size: '20' }).flush(MESSAGES_PAGE);
    httpMock.expectOne('/api/v1/mailbox/accounts/5/sync-state').flush(SYNC_STATE);
    harness.detectChanges();
    expect(element.querySelector('table')?.textContent).toContain('Invoice 42');
    expect(element.querySelector('.app-mail-messages-page__account')).toBeNull();
  });
});
