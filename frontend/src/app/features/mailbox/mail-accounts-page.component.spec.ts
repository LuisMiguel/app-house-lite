import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { MatPaginator, type PageEvent } from '@angular/material/paginator';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { MailAccountPageResponse } from '../../core/api/generated/models/mail-account-page-response';
import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';
import { AccessService } from '../../core/access.service';
import { ViewportService } from '../../core/layout/viewport.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { MailAccountDetailDialogComponent } from './mail-account-detail-dialog.component';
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

  beforeEach(() => {
    viewport = new ViewportStub();
    access = { writable: true, canWrite: vi.fn(() => access.writable) };
    dialog = { open: vi.fn() };
    TestBed.configureTestingModule({
      imports: [MailAccountsPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: ViewportService, useValue: viewport },
        { provide: AccessService, useValue: access },
        { provide: MatDialog, useValue: dialog },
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
    expect(cards[0]?.querySelectorAll('button')).toHaveLength(1);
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

    const rowButtons = element.querySelectorAll('table tr[mat-row] button');
    (rowButtons[1] as HTMLButtonElement | undefined)?.click();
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
});
