import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { MatPaginator, type PageEvent } from '@angular/material/paginator';
import { By } from '@angular/platform-browser';
import { NavigationEnd, provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { filter, firstValueFrom, of } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { MailAccountPageResponse } from '../../core/api/generated/models/mail-account-page-response';
import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';
import { AccessService } from '../../core/access.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import { SILENCED_ERROR_CODES } from '../../core/errors/error-context';
import { NotificationService } from '../../core/errors/notification.service';
import { ViewportService } from '../../core/layout/viewport.service';
import { ExternalNavigator } from '../../core/navigation/external-navigator.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { MailAccountDetailDialogComponent } from './mail-account-detail-dialog.component';
import { MailAccountFormDialogComponent } from './mail-account-form-dialog.component';
import { MailAccountsPageComponent } from './mail-accounts-page.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const TREE: readonly GroupTreeNodeResponse[] = [
  {
    id: 1,
    name: 'Dirección',
    description: 'Root',
    createdAt: '2026-01-01T00:00:00Z',
    version: 1,
    children: [
      {
        id: 2,
        name: 'Operaciones',
        parentId: 1,
        description: 'Ops',
        createdAt: '2026-01-02T00:00:00Z',
        version: 1,
        children: [],
      },
    ],
  },
];

function account(overrides: Partial<MailAccountResponse> = {}): MailAccountResponse {
  return {
    id: 5,
    name: 'Support',
    email: 'support@example.com',
    groupId: 2,
    status: 'CONNECTED',
    connectedAt: '2026-05-01T10:00:00Z',
    createdAt: '2026-04-01T10:00:00Z',
    version: 2,
    ...overrides,
  };
}

function pageResponse(overrides: Partial<MailAccountPageResponse> = {}): MailAccountPageResponse {
  return {
    content: [
      account(),
      account({
        id: 6,
        name: 'Pending',
        email: undefined,
        groupId: undefined,
        status: 'PENDING_AUTH',
        connectedAt: undefined,
        version: 1,
      }),
      account({
        id: 7,
        name: 'Errored',
        email: 'oops@example.com',
        groupId: 99,
        status: 'ERROR',
        connectedAt: undefined,
        lastErrorMessage: 'MAIL_ACCOUNT_EMAIL_DUPLICATED',
        lastErrorAt: '2026-06-01T10:00:00Z',
        version: 3,
      }),
      account({
        id: 8,
        name: 'Disabled',
        email: 'disabled@example.com',
        groupId: 1,
        status: 'DISABLED',
        connectedAt: undefined,
        version: 1,
      }),
      account({
        id: 9,
        name: 'Unknown reason',
        email: 'unknown@example.com',
        groupId: 2,
        status: 'ERROR',
        connectedAt: undefined,
        lastErrorMessage: 'FUTURE_UNKNOWN_REASON',
        lastErrorAt: '2026-06-02T10:00:00Z',
        version: 1,
      }),
    ],
    page: 0,
    size: 20,
    totalElements: 25,
    totalPages: 2,
    ...overrides,
  };
}

describe('MailAccountsPageComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;
  let access: { writable: boolean; canWrite: ReturnType<typeof vi.fn> };
  let dialog: { open: ReturnType<typeof vi.fn> };
  let externalNavigator: { navigate: ReturnType<typeof vi.fn> };
  let notifications: {
    showErrorKey: ReturnType<typeof vi.fn>;
    showErrorCode: ReturnType<typeof vi.fn>;
  };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    viewport = new ViewportStub();
    access = { writable: true, canWrite: vi.fn(() => access.writable) };
    dialog = { open: vi.fn() };
    externalNavigator = { navigate: vi.fn(() => true) };
    notifications = { showErrorKey: vi.fn(), showErrorCode: vi.fn() };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    TestBed.configureTestingModule({
      imports: [MailAccountsPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'mantenimiento/correo', component: MailAccountsPageComponent }]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: ViewportService, useValue: viewport },
        { provide: AccessService, useValue: access },
        { provide: MatDialog, useValue: dialog },
        { provide: ExternalNavigator, useValue: externalNavigator },
        { provide: NotificationService, useValue: notifications },
        { provide: ConfirmDialogService, useValue: confirmDialog },
        { provide: CsrfTokenService, useValue: { getToken: () => 'csrf-token' } },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  function create(): { fixture: ComponentFixture<MailAccountsPageComponent>; element: HTMLElement } {
    const fixture = TestBed.createComponent(MailAccountsPageComponent);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }



  function flushInitial(
    fixture: ComponentFixture<MailAccountsPageComponent>,
    tree: readonly GroupTreeNodeResponse[] = TREE,
    page: MailAccountPageResponse = pageResponse(),
  ): void {
    httpMock.expectOne('/api/v1/groups/tree').flush(tree);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(page);
    fixture.detectChanges();
  }

  it('loads groups and the first page into a desktop table with translated labels and data', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    const notice = element.querySelector('[role="note"]');
    expect(notice?.textContent).toContain(
      'If the Google application is in testing mode, the connection expires after 7 days',
    );
    expect(element.querySelector('.app-mail-accounts-page__readonly')).toBeNull();

    const table = element.querySelector('table[mat-table]');
    expect(table).not.toBeNull();
    expect(table?.getAttribute('aria-label')).toBe('Mail accounts list');
    const headers = Array.from(table?.querySelectorAll('th') ?? []).map((th) =>
      th.textContent?.trim(),
    );
    expect(headers).toEqual([
      'Name',
      'Email',
      'Group',
      'Status',
      'Connected on',
      'Last error',
      'Actions',
    ]);

    const text = table?.textContent ?? '';
    expect(text).toContain('Support');
    expect(text).toContain('support@example.com');
    expect(text).toContain('Operaciones');
    expect(text).toContain('Connected');
    expect(text).toContain('Pending connection');
    expect(text).toContain('Error');
    expect(text).toContain('Disabled');
    expect(text).toContain('No group');
    expect(text).toContain('Group unavailable');
    expect(text).toContain('The Gmail address is already linked to another account.');
    expect(text).toContain(
      'Check whether another account already uses that address before reconnecting.',
    );
    expect(text).toContain('The connection with Google could not be completed.');
    expect(text).not.toContain('FUTURE_UNKNOWN_REASON');
    expect(text).toContain('2026');

    const rows = table?.querySelectorAll('tr[mat-row]') ?? [];
    expect(rows).toHaveLength(5);
    expect(rows[1]?.querySelectorAll('td')[1]?.textContent?.trim()).toBe('');
    const statusSpans = Array.from(table?.querySelectorAll('.app-mail-status') ?? []);
    expect(statusSpans.map((span) => span.className)).toEqual([
      'app-mail-status app-mail-status--success',
      'app-mail-status app-mail-status--neutral',
      'app-mail-status app-mail-status--error',
      'app-mail-status app-mail-status--muted',
      'app-mail-status app-mail-status--error',
    ]);

    const links = Array.from(table?.querySelectorAll('a[href]') ?? []).map((link) =>
      link.getAttribute('href'),
    );
    expect(links).toEqual([
      '/mantenimiento/correo/mensajes?account=5',
      '/mantenimiento/correo/mensajes?account=6',
      '/mantenimiento/correo/mensajes?account=7',
      '/mantenimiento/correo/mensajes?account=8',
      '/mantenimiento/correo/mensajes?account=9',
    ]);
  });

  it('discards invalid accounts from the backend page', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      TREE,
      pageResponse({
        content: [account(), { name: 'No id' }, null as unknown as MailAccountResponse],
        totalElements: 1,
      }),
    );

    const rows = element.querySelectorAll('tr[mat-row]');
    expect(rows).toHaveLength(1);
    expect(element.querySelector('table')?.textContent).toContain('Support');
  });

  it('renders cards instead of a table below md with the same data and actions', () => {
    viewport.setDesktop(false);
    const { fixture, element } = create();
    flushInitial(fixture);

    expect(element.querySelector('table[mat-table]')).toBeNull();
    const cards = element.querySelectorAll('.app-mail-accounts-page__card');
    expect(cards).toHaveLength(5);
    const list = element.querySelector('ul.app-mail-accounts-page__cards');
    expect(list?.getAttribute('aria-label')).toBe('Mail accounts');
    expect(cards[0]?.textContent).toContain('Support');
    expect(cards[0]?.textContent).toContain('Operaciones');
    expect(cards[0]?.textContent).toContain('Connected');
    expect(cards[1]?.textContent).toContain('Pending connection');
    expect(cards[1]?.textContent).toContain('No group');
    expect(cards[2]?.textContent).toContain('The Gmail address is already linked');
    expect(cards[3]?.textContent).toContain('Disabled');
    const links = Array.from(cards[0]?.querySelectorAll('a[href]') ?? []);
    expect(links[0]?.getAttribute('href')).toBe('/mantenimiento/correo/mensajes?account=5');
    const cardButtons = Array.from(cards[0]?.querySelectorAll('button') ?? []).map((button) =>
      button.textContent?.trim(),
    );
    expect(cardButtons).toEqual(['Details', 'Reconnect', 'Edit', 'Delete']);
  });

  it('shows a read-only notice and only read actions for READER users', () => {
    access.writable = false;
    const { fixture, element } = create();
    flushInitial(fixture);

    const readonly = element.querySelector('.app-mail-accounts-page__readonly');
    expect(readonly?.getAttribute('role')).toBe('status');
    expect(readonly?.textContent?.trim()).toBe('You have read-only access to mail accounts.');
    const table = element.querySelector('table');
    const actionLabels = Array.from(table?.querySelectorAll('button, a') ?? []).map((control) =>
      control.textContent?.trim(),
    );
    expect(actionLabels).toEqual([
      'Details',
      'Messages',
      'Details',
      'Messages',
      'Details',
      'Messages',
      'Details',
      'Messages',
      'Details',
      'Messages',
    ]);
    expect(table?.textContent).not.toContain('Reconnect');
    expect(table?.textContent).not.toContain('Edit');
    expect(table?.textContent).not.toContain('Delete');
  });

  it('renders no password or token controls and stores nothing in browser storage', () => {
    localStorage.clear();
    sessionStorage.clear();
    const { fixture, element } = create();
    flushInitial(fixture);

    const text = (element.textContent ?? '').toLowerCase();
    expect(text).not.toContain('password');
    expect(text).not.toContain('token');
    expect(element.querySelector('input[type="password"]')).toBeNull();
    expect(localStorage.length).toBe(0);
    expect(sessionStorage.length).toBe(0);
  });

  it('shows the loading state while the initial requests are in flight', () => {
    const { fixture, element } = create();

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    flushInitial(fixture);
    expect(element.querySelector('app-loading-state')).toBeNull();
  });

  it('shows the empty state when there are no accounts', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      TREE,
      pageResponse({ content: [], totalElements: 0, totalPages: 0 }),
    );

    const empty = element.querySelector('app-empty-state');
    expect(empty?.textContent).toContain('There are no mail accounts to display.');
    expect(element.querySelector('table[mat-table]')).toBeNull();
  });

  it('shows the error state with retry and reloads the current page', () => {
    const { fixture, element } = create();
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock
      .expectOne('/api/v1/mailbox/accounts?page=0&size=20')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    const errorState = element.querySelector('app-error-state');
    expect(errorState?.textContent).toContain('The mail accounts could not be loaded.');
    expect(element.querySelector('[role="note"]')).not.toBeNull();

    const retryButton = errorState?.querySelector('button');
    retryButton?.click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();

    expect(element.querySelector('table[mat-table]')).not.toBeNull();
  });

  it('keeps the listing when the group tree fails and marks the group as unavailable', () => {
    const { fixture, element } = create();
    httpMock
      .expectOne('/api/v1/groups/tree')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();

    const table = element.querySelector('table');
    expect(table?.textContent).toContain('Group unavailable');
    expect(table?.textContent).toContain('Support');
    expect(element.querySelector('app-error-state')).toBeNull();
  });

  it('requests the selected server page and page size', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    expect(paginator.pageSizeOptions).toEqual([10, 20, 50]);
    expect(paginator.pageSize).toBe(20);

    paginator.page.emit({ pageIndex: 1, pageSize: 10, length: 25 } as PageEvent);
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mailbox/accounts?page=1&size=10').flush(
      pageResponse({
        content: [account({ id: 20, name: 'Second page' })],
        page: 1,
        size: 10,
        totalElements: 25,
        totalPages: 3,
      }),
    );
    fixture.detectChanges();

    expect(element.querySelector('table')?.textContent).toContain('Second page');
  });

  it('opens the detail dialog with the account id and resolved group name', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    const detailButton = element.querySelector('table button') as HTMLButtonElement | null;
    detailButton?.click();
    fixture.detectChanges();

    expect(dialog.open).toHaveBeenCalledWith(MailAccountDetailDialogComponent, {
      data: {
        accountId: 5,
        groupName: 'Operaciones',
        groupFallbackKey: 'mailbox.group.unavailable',
      },
      width: 'min(40rem, 95vw)',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
  });

  it('passes the no-group fallback key when opening detail for an account without group', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = element.querySelectorAll('table tr[mat-row]');
    const secondRowDetail = rows[1]?.querySelector('button');
    (secondRowDetail as HTMLButtonElement | null | undefined)?.click();
    fixture.detectChanges();

    expect(dialog.open).toHaveBeenCalledWith(
      MailAccountDetailDialogComponent,
      expect.objectContaining({
        data: {
          accountId: 6,
          groupName: null,
          groupFallbackKey: 'mailbox.group.none',
        },
      }),
    );
  });

  function buttonWithText(root: ParentNode, text: string): HTMLButtonElement {
    const button = Array.from(root.querySelectorAll('button')).find(
      (candidate) => candidate.textContent?.trim() === text,
    );
    if (!button) {
      throw new Error(`Button "${text}" not found`);
    }
    return button;
  }

  it('shows a success callback notice, refreshes and cleans result/account with replaceUrl', async () => {
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigate');
    const cleanupDone = firstValueFrom(
      router.events.pipe(
        filter(
          (event) =>
            event instanceof NavigationEnd && event.urlAfterRedirects === '/mantenimiento/correo',
        ),
      ),
    );
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/correo?result=CONNECTED&account=5');
    harness.detectChanges();

    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    await cleanupDone;
    harness.detectChanges();

    const element = harness.routeNativeElement as HTMLElement;
    const notice = element.querySelector('.app-mail-accounts-page__callback');
    expect(notice?.getAttribute('role')).toBe('status');
    expect(notice?.textContent).toContain('The mail account was connected successfully.');
    expect(notice?.textContent).not.toContain('result');
    expect(router.url).toBe('/mantenimiento/correo');
    expect(navigateSpy).toHaveBeenCalledWith([], {
      relativeTo: expect.anything(),
      queryParams: {},
      replaceUrl: true,
    });
  });

  it('shows an alert notice for result=DENIED without fetching a cause', async () => {
    const router = TestBed.inject(Router);
    const cleanupDone = firstValueFrom(
      router.events.pipe(
        filter(
          (event) =>
            event instanceof NavigationEnd && event.urlAfterRedirects === '/mantenimiento/correo',
        ),
      ),
    );
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/correo?result=DENIED');
    harness.detectChanges();

    httpMock.expectNone((request) => request.url.startsWith('/api/v1/mailbox/accounts/'));
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    await cleanupDone;
    harness.detectChanges();

    const element = harness.routeNativeElement as HTMLElement;
    const notice = element.querySelector('[role="alert"].app-mail-accounts-page__callback');
    expect(notice?.textContent).toContain(
      'Permission to connect the mail account with Google was denied.',
    );
    expect(router.url).toBe('/mantenimiento/correo');
  });

  it('loads the account for result=ERROR to show the translated cause and hint', async () => {
    const router = TestBed.inject(Router);
    const cleanupDone = firstValueFrom(
      router.events.pipe(
        filter(
          (event) =>
            event instanceof NavigationEnd && event.urlAfterRedirects === '/mantenimiento/correo',
        ),
      ),
    );
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/correo?result=ERROR&account=7');
    harness.detectChanges();

    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    const detail = httpMock.expectOne('/api/v1/mailbox/accounts/7');
    detail.flush(
      account({
        id: 7,
        status: 'ERROR',
        lastErrorMessage: 'MAIL_ACCOUNT_EMAIL_MISMATCH',
      }),
    );
    await cleanupDone;
    harness.detectChanges();

    const element = harness.routeNativeElement as HTMLElement;
    const notice = element.querySelector('.app-mail-accounts-page__callback');
    expect(notice?.getAttribute('role')).toBe('alert');
    expect(notice?.textContent).toContain(
      'The Gmail address returned does not match the one registered for the account.',
    );
    expect(notice?.textContent).toContain(
      'The selected Gmail account must match the registered account.',
    );
    expect(router.url).toBe('/mantenimiento/correo');
  });

  it('keeps the generic callback error when account id is invalid or detail lookup fails', async () => {
    const router = TestBed.inject(Router);
    const cleanupDone = firstValueFrom(
      router.events.pipe(
        filter(
          (event) =>
            event instanceof NavigationEnd && event.urlAfterRedirects === '/mantenimiento/correo',
        ),
      ),
    );
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/correo?result=ERROR&account=not-a-number');
    harness.detectChanges();

    httpMock.expectNone((request) => request.url.startsWith('/api/v1/mailbox/accounts/'));
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    await cleanupDone;
    harness.detectChanges();

    const element = harness.routeNativeElement as HTMLElement;
    const notice = element.querySelector('.app-mail-accounts-page__callback');
    expect(notice?.textContent).toContain(
      'The connection with Google could not be completed. Please try again.',
    );
    expect(notice?.textContent).not.toContain('not-a-number');
    expect(router.url).toBe('/mantenimiento/correo');
  });

  it('keeps the generic callback error when the account lookup fails', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/correo?result=ERROR&account=9');
    harness.detectChanges();

    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    httpMock
      .expectOne('/api/v1/mailbox/accounts/9')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    harness.detectChanges();

    const element = harness.routeNativeElement as HTMLElement;
    expect(element.querySelector('.app-mail-accounts-page__callback')?.textContent).toContain(
      'The connection with Google could not be completed. Please try again.',
    );
  });

  it('ignores unknown callback results and leaves the URL untouched', async () => {
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigate');
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/correo?result=WHATEVER&account=5');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    harness.detectChanges();
    expect(navigateSpy).not.toHaveBeenCalled();
    const element = harness.routeNativeElement as HTMLElement;
    expect(element.querySelector('.app-mail-accounts-page__callback')).toBeNull();
    expect(router.url).toContain('result=WHATEVER');
  });

  it('connects an account with POST authorize, disables the button and navigates to the https URL', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = element.querySelectorAll('table tr[mat-row]');
    const connectButton = buttonWithText(rows[1] as Element, 'Connect');
    connectButton.click();
    fixture.detectChanges();
    expect(connectButton.disabled).toBe(true);

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/6/authorize');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    request.flush({ authorizationUrl: 'https://accounts.google.com/o/oauth2/auth?state=abc' });
    fixture.detectChanges();

    expect(externalNavigator.navigate).toHaveBeenCalledWith(
      'https://accounts.google.com/o/oauth2/auth?state=abc',
    );
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
  });

  it('reconnects CONNECTED and ERROR accounts and hides connect for DISABLED', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = Array.from(element.querySelectorAll('table tr[mat-row]'));
    const labels = (row: Element) =>
      Array.from(row.querySelectorAll('button')).map((button) => button.textContent?.trim());
    expect(labels(rows[0] as Element)).toContain('Reconnect');
    expect(labels(rows[1] as Element)).toContain('Connect');
    expect(labels(rows[2] as Element)).toContain('Reconnect');
    expect(labels(rows[3] as Element)).not.toContain('Connect');
    expect(labels(rows[3] as Element)).not.toContain('Reconnect');

    buttonWithText(rows[0] as Element, 'Reconnect').click();
    fixture.detectChanges();
    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5/authorize');
    request.flush({ authorizationUrl: 'https://accounts.google.com/o/oauth2/auth' });
    expect(externalNavigator.navigate).toHaveBeenCalledWith(
      'https://accounts.google.com/o/oauth2/auth',
    );
  });

  it('warns instead of navigating when authorize returns an invalid URL and on authorize errors', () => {
    externalNavigator.navigate.mockReturnValueOnce(false);
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = element.querySelectorAll('table tr[mat-row]');
    const connectButton = buttonWithText(rows[1] as Element, 'Connect');
    connectButton.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/6/authorize')
      .flush({ authorizationUrl: 'http://insecure.example.com/auth' });
    fixture.detectChanges();
    expect(externalNavigator.navigate).toHaveBeenCalledWith('http://insecure.example.com/auth');
    expect(notifications.showErrorKey).toHaveBeenCalledWith(
      'mailbox.errors.invalidAuthorizationUrl',
    );
    expect(connectButton.disabled).toBe(false);

    externalNavigator.navigate.mockClear();
    connectButton.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/6/authorize')
      .flush(
        { code: 'MAIL_ACCOUNT_INVALID_STATE_TRANSITION' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();
    expect(externalNavigator.navigate).not.toHaveBeenCalled();
    expect(connectButton.disabled).toBe(false);
  });

  it('opens the create dialog with the group tree and refreshes list and groups when saved', () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(account({ id: 11, status: 'PENDING_AUTH' })) });
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonWithText(element, 'New account').click();
    fixture.detectChanges();
    expect(dialog.open).toHaveBeenCalledWith(MailAccountFormDialogComponent, {
      data: { mode: 'create', groups: TREE },
      width: 'min(36rem, 95vw)',
      autoFocus: 'dialog',
      restoreFocus: true,
    });

    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
  });

  it('opens the edit dialog for the account and refreshes when saved', () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(account()) });
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = element.querySelectorAll('table tr[mat-row]');
    buttonWithText(rows[0] as Element, 'Edit').click();
    fixture.detectChanges();
    expect(dialog.open).toHaveBeenCalledWith(
      MailAccountFormDialogComponent,
      expect.objectContaining({
        data: expect.objectContaining({ mode: 'edit', account: expect.objectContaining({ id: 5 }) }),
      }),
    );

    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
  });

  it('does nothing when the create dialog closes without result', () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(undefined) });
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonWithText(element, 'New account').click();
    fixture.detectChanges();
    expect(dialog.open).toHaveBeenCalledTimes(1);
    httpMock.expectNone('/api/v1/groups/tree');
    httpMock.expectNone('/api/v1/mailbox/accounts?page=0&size=20');
  });

  it('deletes after confirmation with silenced MAIL_ACCOUNT_HAS_DATA context and refreshes', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = element.querySelectorAll('table tr[mat-row]');
    buttonWithText(rows[0] as Element, 'Delete').click();
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenCalledWith({
      titleKey: 'mailbox.delete.confirmTitle',
      messageKey: 'mailbox.delete.confirmMessage',
      confirmKey: 'mailbox.delete.confirm',
      cancelKey: 'shared.actions.cancel',
      confirmTone: 'warn',
    });

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5');
    expect(request.request.method).toBe('DELETE');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(SILENCED_ERROR_CODES)).toEqual(['MAIL_ACCOUNT_HAS_DATA']);
    request.flush(null, { status: 204, statusText: 'No Content' });

    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    expect(TestBed.inject(EditVersionService).get('mail-account:5')).toBeNull();
  });

  it('does not delete when the confirmation is cancelled', () => {
    confirmDialog.confirm.mockReturnValue(of(false));
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = element.querySelectorAll('table tr[mat-row]');
    buttonWithText(rows[0] as Element, 'Delete').click();
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenCalledTimes(1);
    httpMock.expectNone('/api/v1/mailbox/accounts/5');
  });

  it('goes back one page when deleting the only row of a later page', () => {
    const { fixture, element } = create();
    flushInitial(fixture);
    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    paginator.page.emit({ pageIndex: 1, pageSize: 20, length: 21 } as PageEvent);
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mailbox/accounts?page=1&size=20').flush(
      pageResponse({
        content: [account({ id: 21, name: 'Only row' })],
        page: 1,
        size: 20,
        totalElements: 21,
        totalPages: 2,
      }),
    );
    fixture.detectChanges();

    buttonWithText(element, 'Delete').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/21')
      .flush(null, { status: 204, statusText: 'No Content' });

    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();
    expect(paginator.pageIndex).toBe(0);
    expect(element.textContent).toContain('Support');
  });

  it('offers disabling when delete returns 409 MAIL_ACCOUNT_HAS_DATA and sends PUT DISABLED', () => {
    confirmDialog.confirm.mockReturnValueOnce(of(true)).mockReturnValueOnce(of(true));
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = element.querySelectorAll('table tr[mat-row]');
    buttonWithText(rows[0] as Element, 'Delete').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5')
      .flush({ code: 'MAIL_ACCOUNT_HAS_DATA' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(confirmDialog.confirm).toHaveBeenCalledTimes(2);
    expect(confirmDialog.confirm).toHaveBeenLastCalledWith({
      titleKey: 'mailbox.delete.hasDataTitle',
      messageKey: 'mailbox.delete.hasDataMessage',
      confirmKey: 'mailbox.delete.disable',
      cancelKey: 'shared.actions.cancel',
      confirmTone: 'warn',
    });

    const update = httpMock.expectOne('/api/v1/mailbox/accounts/5');
    expect(update.request.method).toBe('PUT');
    expect(update.request.body).toEqual({
      name: 'Support',
      status: 'DISABLED',
      version: 2,
    });
    update.flush(
      account({ status: 'DISABLED', version: 3, connectedAt: undefined }),
    );

    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
    expect(TestBed.inject(EditVersionService).get('mail-account:5')).toBe(3);
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
  });

  it('does not disable when the second confirmation is cancelled', () => {
    confirmDialog.confirm.mockReturnValueOnce(of(true)).mockReturnValueOnce(of(false));
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = element.querySelectorAll('table tr[mat-row]');
    buttonWithText(rows[0] as Element, 'Delete').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5')
      .flush({ code: 'MAIL_ACCOUNT_HAS_DATA' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenCalledTimes(2);
    httpMock.expectNone('/api/v1/mailbox/accounts/5');
  });

  it('warns that a DISABLED account with data cannot be deleted or disabled again', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = element.querySelectorAll('table tr[mat-row]');
    buttonWithText(rows[3] as Element, 'Delete').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/8')
      .flush({ code: 'MAIL_ACCOUNT_HAS_DATA' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(confirmDialog.confirm).toHaveBeenCalledTimes(1);
    expect(notifications.showErrorKey).toHaveBeenCalledWith(
      'mailbox.delete.hasDataAlreadyDisabled',
    );
    httpMock.expectNone('/api/v1/mailbox/accounts/8');
  });

  it('loads the current account version before disabling when the row has no version', () => {
    confirmDialog.confirm.mockReturnValueOnce(of(true)).mockReturnValueOnce(of(true));
    viewport.setDesktop(false);
    const { fixture, element } = create();
    flushInitial(
      fixture,
      TREE,
      pageResponse({
        content: [account({ id: 12, name: 'No version', version: undefined })],
        totalElements: 1,
        totalPages: 1,
      }),
    );

    buttonWithText(element, 'Delete').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/12')
      .flush({ code: 'MAIL_ACCOUNT_HAS_DATA' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mailbox/accounts/12').flush(
      account({ id: 12, name: 'No version', version: 7 }),
    );
    fixture.detectChanges();

    const update = httpMock.expectOne('/api/v1/mailbox/accounts/12');
    expect(update.request.method).toBe('PUT');
    expect(update.request.body).toEqual({ name: 'No version', status: 'DISABLED', version: 7 });
    update.flush(account({ id: 12, name: 'No version', status: 'DISABLED', version: 8 }));
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush(pageResponse());
  });

  it('ignores non MAIL_ACCOUNT_HAS_DATA delete errors and leaves them to the interceptor', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    const rows = element.querySelectorAll('table tr[mat-row]');
    buttonWithText(rows[0] as Element, 'Delete').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5')
      .flush({ code: 'OTHER_CONFLICT' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenCalledTimes(1);
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
  });
});
