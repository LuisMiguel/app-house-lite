import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatDialog } from '@angular/material/dialog';
import { MatPaginator, type PageEvent } from '@angular/material/paginator';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { MailFilterAccountOptionResponse } from '../../core/api/generated/models/mail-filter-account-option-response';
import type { MailFilterPageResponse } from '../../core/api/generated/models/mail-filter-page-response';
import type { MailFilterResponse } from '../../core/api/generated/models/mail-filter-response';
import type { MailFilterSummaryResponse } from '../../core/api/generated/models/mail-filter-summary-response';
import { AccessService } from '../../core/access.service';
import { SessionService } from '../../core/auth-session/session.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import { errorInterceptor } from '../../core/errors/error.interceptor';
import { NotificationService } from '../../core/errors/notification.service';
import { ViewportService } from '../../core/layout/viewport.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import {
  MailFilterFormDialogComponent,
  MAIL_FILTER_FORM_DIALOG_WIDTH,
} from './mail-filter-form-dialog.component';
import {
  MailFilterPreviewDialogComponent,
  MAIL_FILTER_PREVIEW_DIALOG_WIDTH,
  type MailFilterPreviewDialogData,
} from './mail-filter-preview-dialog.component';
import { MailFiltersPageComponent } from './mail-filters-page.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const ACCOUNTS: readonly MailFilterAccountOptionResponse[] = [
  { id: 5, name: 'Support', groupId: 2, groupName: 'Operaciones' },
  { id: 6, name: '', groupId: 3 },
  { id: 8, name: 'No group' },
];

function filterResponse(overrides: Partial<MailFilterResponse> = {}): MailFilterResponse {
  return {
    id: 7,
    name: 'Facturas',
    description: 'Invoices',
    accountId: 5,
    groupId: 2,
    criteria: { sender: { mode: 'CONTAINS', value: 'factura' } },
    processorCode: 'EXAMPLE_LIGHT_INVOICE',
    periodicityMinutes: 60,
    active: true,
    createdAt: '2026-01-01T00:00:00Z',
    version: 3,
    ...overrides,
  };
}

function pageResponse(overrides: Partial<MailFilterPageResponse> = {}): MailFilterPageResponse {
  return {
    content: [filterResponse()],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    ...overrides,
  };
}

function buttonWithText(scope: Element, text: string): HTMLButtonElement {
  const found = Array.from(scope.querySelectorAll('button')).find(
    (button) => button.textContent?.trim() === text,
  );
  if (!found) {
    throw new Error(`Missing button "${text}"`);
  }
  return found as HTMLButtonElement;
}

async function chooseOption(
  fixture: ComponentFixture<MailFiltersPageComponent>,
  selectIndex: number,
  optionText: string,
): Promise<void> {
  const element = fixture.nativeElement as HTMLElement;
  const select = element.querySelectorAll('mat-select')[selectIndex];
  const trigger = select?.querySelector('.mat-mdc-select-trigger') as HTMLElement | null;
  trigger?.click();
  fixture.detectChanges();
  await fixture.whenStable();
  const panes = document.querySelectorAll('.cdk-overlay-pane');
  const pane = panes[panes.length - 1];
  const options = Array.from(pane?.querySelectorAll('mat-option') ?? []);
  const option = options.find((candidate) => candidate.textContent?.trim() === optionText);
  expect(option, `option "${optionText}"`).toBeTruthy();
  (option as HTMLElement).click();
  fixture.detectChanges();
  await fixture.whenStable();
  fixture.detectChanges();
}

describe('MailFiltersPageComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;
  let access: { writable: boolean; canWrite: ReturnType<typeof vi.fn> };
  let dialog: { open: ReturnType<typeof vi.fn> };
  let notifications: {
    showSuccessKey: ReturnType<typeof vi.fn>;
    showErrorKey: ReturnType<typeof vi.fn>;
    showErrorCode: ReturnType<typeof vi.fn>;
  };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    viewport = new ViewportStub();
    access = { writable: true, canWrite: vi.fn(() => access.writable) };
    dialog = { open: vi.fn() };
    notifications = {
      showSuccessKey: vi.fn(),
      showErrorKey: vi.fn(),
      showErrorCode: vi.fn(),
    };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    TestBed.configureTestingModule({
      imports: [MailFiltersPageComponent],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter([{ path: 'mantenimiento/filtros', component: MailFiltersPageComponent }]),
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: ViewportService, useValue: viewport },
        { provide: AccessService, useValue: access },
        { provide: MatDialog, useValue: dialog },
        { provide: NotificationService, useValue: notifications },
        { provide: ConfirmDialogService, useValue: confirmDialog },
        { provide: SessionService, useValue: { handleUnauthorized: vi.fn() } },
        { provide: CsrfTokenService, useValue: { getToken: () => 'csrf-token' } },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    document.querySelectorAll('.cdk-overlay-container').forEach((node) => node.remove());
  });

  function create(): { fixture: ComponentFixture<MailFiltersPageComponent>; element: HTMLElement } {
    const fixture = TestBed.createComponent(MailFiltersPageComponent);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  function flushInitial(
    fixture: ComponentFixture<MailFiltersPageComponent>,
    options: readonly MailFilterAccountOptionResponse[] = ACCOUNTS,
    page: MailFilterPageResponse = pageResponse(),
  ): void {
    httpMock.expectOne('/api/v1/mail-filters/accounts').flush([...options]);
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush(page);
    fixture.detectChanges();
  }

  it('loads accounts and filters in parallel and renders the desktop table', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      ACCOUNTS,
      pageResponse({
        content: [
          filterResponse(),
          filterResponse({
            id: 9,
            name: '',
            accountId: 6,
            groupId: 3,
            processorCode: '',
            periodicityMinutes: 1,
            active: false,
          }),
          filterResponse({
            id: 10,
            name: 'No group filter',
            accountId: 8,
            periodicityMinutes: 2880,
            active: true,
          }),
          filterResponse({
            id: 11,
            name: 'Unknown account',
            accountId: 99,
            groupId: 42,
            periodicityMinutes: null as unknown as number,
          }),
        ],
        totalElements: 4,
      }),
    );

    expect(buttonWithText(element, 'New filter')).toBeTruthy();
    expect(element.querySelector('.app-mail-filters-page__readonly')).toBeNull();
    const table = element.querySelector('table[mat-table]');
    expect(table).not.toBeNull();
    expect(table?.getAttribute('aria-label')).toBe('Mail filters list');
    const headers = Array.from(table?.querySelectorAll('th') ?? []).map((th) =>
      th.textContent?.trim(),
    );
    expect(headers).toEqual([
      'Name',
      'Account',
      'Group',
      'Processor',
      'Periodicity',
      'Status',
      'Actions',
    ]);

    const rows = Array.from(table?.querySelectorAll('tr[mat-row]') ?? []);
    expect(rows).toHaveLength(4);
    expect(rows[0]?.textContent).toContain('Facturas');
    expect(rows[0]?.textContent).toContain('Support');
    expect(rows[0]?.textContent).toContain('Operaciones');
    expect(rows[0]?.textContent).toContain('EXAMPLE_LIGHT_INVOICE');
    expect(rows[0]?.textContent).toContain('Every hour');
    expect(rows[0]?.textContent).toContain('Active');
    expect(rows[0]?.querySelector('.app-mail-filter-status')?.className).toContain(
      'app-mail-filter-status--success',
    );

    expect(rows[1]?.textContent).toContain('Account #6');
    expect(rows[1]?.textContent).toContain('Group #3');
    expect(rows[1]?.textContent).toContain('Every minute');
    expect(rows[1]?.textContent).toContain('Inactive');
    expect(rows[1]?.querySelector('.app-mail-filter-status')?.className).toContain(
      'app-mail-filter-status--muted',
    );

    expect(rows[2]?.textContent).toContain('No group filter');
    expect(rows[2]?.textContent).toContain('Every 2 days');
    expect(rows[2]?.textContent).toContain('No group');

    expect(rows[3]?.textContent).toContain('Account #99');
    expect(rows[3]?.textContent).toContain('Group #42');

    const links = Array.from(table?.querySelectorAll('a[href]') ?? []).map((link) =>
      link.getAttribute('href'),
    );
    expect(links[0]).toBe('/mantenimiento/filtros/7/ejecuciones');
    expect(links).toHaveLength(4);

    const toggles = table?.querySelectorAll('mat-slide-toggle') ?? [];
    expect(toggles).toHaveLength(4);
    expect(table?.querySelectorAll('.app-mail-filters-page__actions button').length).toBe(12);
  });

  it('translates known processor labels in the table and falls back to raw code or empty', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      ACCOUNTS,
      pageResponse({
        content: [
          filterResponse({ id: 1, name: 'Luz', processorCode: 'IBERDROLA_ELECTRICITY_BILL' }),
          filterResponse({ id: 2, name: 'Agua', processorCode: 'AQUALIA_WATER_BILL' }),
          filterResponse({ id: 3, name: 'Desconocido', processorCode: 'EXAMPLE_LIGHT_INVOICE' }),
          filterResponse({ id: 4, name: 'Vacío', processorCode: '' }),
        ],
        totalElements: 4,
      }),
    );

    const rows = Array.from(element.querySelectorAll('tr[mat-row]'));
    expect(rows).toHaveLength(4);
    expect(rows[0]?.textContent).toContain('Iberdrola electricity bills');
    expect(rows[0]?.textContent).not.toContain('IBERDROLA_ELECTRICITY_BILL');
    expect(rows[1]?.textContent).toContain('Aqualia water bills');
    expect(rows[1]?.textContent).not.toContain('AQUALIA_WATER_BILL');
    expect(rows[2]?.textContent).toContain('EXAMPLE_LIGHT_INVOICE');
    expect(rows[3]?.textContent).toContain('—');
  });

  it('translates known processor labels in cards and falls back to raw code or empty', () => {
    viewport.setDesktop(false);
    const { fixture, element } = create();
    flushInitial(
      fixture,
      ACCOUNTS,
      pageResponse({
        content: [
          filterResponse({ id: 1, name: 'Luz', processorCode: 'IBERDROLA_ELECTRICITY_BILL' }),
          filterResponse({ id: 2, name: 'Agua', processorCode: 'AQUALIA_WATER_BILL' }),
          filterResponse({ id: 3, name: 'Desconocido', processorCode: 'EXAMPLE_LIGHT_INVOICE' }),
          filterResponse({ id: 4, name: 'Vacío', processorCode: '' }),
        ],
        totalElements: 4,
      }),
    );

    const cards = Array.from(element.querySelectorAll('.app-mail-filters-page__card'));
    expect(cards).toHaveLength(4);
    expect(cards[0]?.textContent).toContain('Iberdrola electricity bills');
    expect(cards[0]?.textContent).not.toContain('IBERDROLA_ELECTRICITY_BILL');
    expect(cards[1]?.textContent).toContain('Aqualia water bills');
    expect(cards[1]?.textContent).not.toContain('AQUALIA_WATER_BILL');
    expect(cards[2]?.textContent).toContain('EXAMPLE_LIGHT_INVOICE');
    expect(cards[3]?.textContent).toContain('—');
  });

  it('renders cards instead of a table on mobile', () => {
    viewport.setDesktop(false);
    const { fixture, element } = create();
    flushInitial(fixture);

    expect(element.querySelector('table[mat-table]')).toBeNull();
    const list = element.querySelector('ul.app-mail-filters-page__cards');
    expect(list?.getAttribute('aria-label')).toBe('Mail filters');
    const cards = element.querySelectorAll('.app-mail-filters-page__card');
    expect(cards).toHaveLength(1);
    expect(cards[0]?.textContent).toContain('Facturas');
    expect(cards[0]?.textContent).toContain('Support');
    expect(cards[0]?.textContent).toContain('Operaciones');
    expect(cards[0]?.textContent).toContain('EXAMPLE_LIGHT_INVOICE');
    expect(cards[0]?.textContent).toContain('Every hour');
    expect(cards[0]?.textContent).toContain('Active');
    expect(cards[0]?.querySelector('dl')?.querySelectorAll('dt').length).toBe(6);
    expect(cards[0]?.querySelector('a')?.getAttribute('href')).toBe(
      '/mantenimiento/filtros/7/ejecuciones',
    );
    expect(cards[0]?.querySelectorAll('button').length).toBe(4);
    expect(cards[0]?.querySelector('mat-slide-toggle')).not.toBeNull();
  });

  it('shows a read-only notice and hides write actions for READER users', () => {
    access.writable = false;
    const { fixture, element } = create();
    flushInitial(fixture);

    const notice = element.querySelector('.app-mail-filters-page__readonly');
    expect(notice?.getAttribute('role')).toBe('status');
    expect(notice?.textContent?.trim()).toBe('You have read-only access to mail filters.');
    expect(
      Array.from(element.querySelectorAll('button')).some(
        (button) => button.textContent?.trim() === 'New filter',
      ),
    ).toBe(false);
    expect(element.querySelectorAll('mat-slide-toggle')).toHaveLength(0);
    const actions = Array.from(
      element.querySelectorAll('.app-mail-filters-page__actions button'),
    ).map((button) => button.textContent?.trim());
    expect(actions).toEqual(['Preview']);
    expect(element.querySelector('.app-mail-filters-page__actions a')?.textContent?.trim()).toBe(
      'Executions',
    );
  });

  it('queries the server when filters and pagination change and resets the page', async () => {
    const { fixture, element } = create();
    flushInitial(fixture, ACCOUNTS, pageResponse({ totalElements: 30, totalPages: 2 }));

    await chooseOption(fixture, 0, 'Support');
    const filteredByAccount = httpMock.expectOne(
      '/api/v1/mail-filters?page=0&size=20&accountId=5',
    );
    filteredByAccount.flush(pageResponse());
    fixture.detectChanges();

    await chooseOption(fixture, 1, 'Active');
    const filteredByStatus = httpMock.expectOne(
      '/api/v1/mail-filters?page=0&size=20&accountId=5&active=true',
    );
    filteredByStatus.flush(pageResponse());
    fixture.detectChanges();

    await chooseOption(fixture, 1, 'Inactive');
    const inactive = httpMock.expectOne(
      '/api/v1/mail-filters?page=0&size=20&accountId=5&active=false',
    );
    inactive.flush(pageResponse());
    fixture.detectChanges();

    await chooseOption(fixture, 1, 'All');
    const allStatuses = httpMock.expectOne('/api/v1/mail-filters?page=0&size=20&accountId=5');
    allStatuses.flush(pageResponse({ totalElements: 30, totalPages: 2 }));
    fixture.detectChanges();

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    paginator.page.emit({ pageIndex: 1, pageSize: 10, length: 30 } as PageEvent);
    fixture.detectChanges();
    const secondPage = httpMock.expectOne(
      '/api/v1/mail-filters?page=1&size=10&accountId=5',
    );
    secondPage.flush(
      pageResponse({
        content: [filterResponse({ id: 20, name: 'Second page' })],
        page: 1,
        size: 10,
        totalElements: 30,
        totalPages: 3,
      }),
    );
    fixture.detectChanges();
    expect(element.querySelector('table')?.textContent).toContain('Second page');

    await chooseOption(fixture, 0, 'All accounts');
    const resetPage = httpMock.expectOne('/api/v1/mail-filters?page=0&size=10');
    resetPage.flush(pageResponse());
    fixture.detectChanges();
  });

  it('shows the empty state with and without active filters', async () => {
    const { fixture, element } = create();
    flushInitial(fixture, ACCOUNTS, pageResponse({ content: [], totalElements: 0, totalPages: 0 }));

    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no mail filters to display.',
    );

    await chooseOption(fixture, 1, 'Active');
    httpMock
      .expectOne('/api/v1/mail-filters?page=0&size=20&active=true')
      .flush(pageResponse({ content: [], totalElements: 0, totalPages: 0 }));
    fixture.detectChanges();
    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no filters matching the selected filters.',
    );
  });

  it('shows an error state with retry when the list fails', () => {
    const { fixture, element } = create();
    httpMock.expectOne('/api/v1/mail-filters/accounts').flush([...ACCOUNTS]);
    httpMock
      .expectOne('/api/v1/mail-filters?page=0&size=20')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The mail filters could not be loaded.',
    );
    const retry = buttonWithText(element, 'Retry');
    retry.click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();
    expect(element.querySelector('table')?.textContent).toContain('Facturas');
  });

  it('keeps the listing when the accounts catalog fails and uses fallback labels', () => {
    const { fixture, element } = create();
    httpMock
      .expectOne('/api/v1/mail-filters/accounts')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush(
      pageResponse({
        content: [filterResponse(), filterResponse({ id: 9, groupId: undefined })],
      }),
    );
    fixture.detectChanges();

    const table = element.querySelector('table');
    expect(table?.textContent).toContain('Account #5');
    expect(table?.textContent).toContain('Group #2');
    expect(element.querySelector('app-error-state')).toBeNull();
  });

  it('discards invalid filters and falls back to the returned row count', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      ACCOUNTS,
      pageResponse({
        content: [
          filterResponse(),
          { name: 'No id' } as unknown as MailFilterResponse,
          null as unknown as MailFilterResponse,
        ],
        totalElements: undefined as unknown as number,
      }),
    );

    expect(element.querySelectorAll('tr[mat-row]')).toHaveLength(1);
    expect(element.querySelector('table')?.textContent).not.toContain('No id');
  });

  it('activates and deactivates without optimistic updates and refreshes the list', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      ACCOUNTS,
      pageResponse({ content: [filterResponse({ active: true }), filterResponse({ id: 8 })] }),
    );
    const editVersion = TestBed.inject(EditVersionService);
    editVersion.set('mail-filter:7', 3);

    const switches = element.querySelectorAll('button[role="switch"]');
    const first = switches[0] as HTMLButtonElement;
    expect(first.getAttribute('aria-checked')).toBe('true');
    first.click();
    fixture.detectChanges();

    expect(first.disabled).toBe(true);
    expect(first.getAttribute('aria-checked')).toBe('true');
    const deactivateRequest = httpMock.expectOne('/api/v1/mail-filters/7/deactivate');
    expect(deactivateRequest.request.method).toBe('POST');
    expect(deactivateRequest.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');

    const second = element.querySelectorAll('button[role="switch"]')[1] as HTMLButtonElement;
    second.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters/8/deactivate');

    deactivateRequest.flush(filterResponse({ active: false, version: 4 }));
    fixture.detectChanges();
    expect(editVersion.get('mail-filter:7')).toBe(4);
    expect(notifications.showSuccessKey).toHaveBeenCalledWith(
      'mailFilters.notifications.deactivated',
    );
    httpMock
      .expectOne('/api/v1/mail-filters?page=0&size=20')
      .flush(pageResponse({ content: [filterResponse({ active: false })] }));
    fixture.detectChanges();
    expect(element.querySelector('table')?.textContent).toContain('Inactive');

    const activateSwitch = element.querySelector('button[role="switch"]') as HTMLButtonElement;
    expect(activateSwitch.disabled).toBe(false);
    activateSwitch.click();
    fixture.detectChanges();
    const activateRequest = httpMock.expectOne('/api/v1/mail-filters/7/activate');
    expect(activateRequest.request.method).toBe('POST');
    activateRequest.flush(filterResponse({ active: true, version: 5 }));
    expect(notifications.showSuccessKey).toHaveBeenCalledWith(
      'mailFilters.notifications.activated',
    );
    httpMock
      .expectOne('/api/v1/mail-filters?page=0&size=20')
      .flush(pageResponse({ content: [filterResponse({ active: true })] }));
    fixture.detectChanges();
    expect(element.querySelector('table')?.textContent).toContain('Active');
  });

  it('keeps the previous status when activation fails', () => {
    const { fixture, element } = create();
    flushInitial(fixture, ACCOUNTS, pageResponse({ content: [filterResponse({ active: true })] }));
    const editVersion = TestBed.inject(EditVersionService);
    editVersion.set('mail-filter:7', 3);

    const first = element.querySelector('button[role="switch"]') as HTMLButtonElement;
    first.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7/deactivate')
      .flush(
        { code: 'MAIL_FILTER_ACCOUNT_DISABLED' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(first.disabled).toBe(false);
    expect(first.getAttribute('aria-checked')).toBe('true');
    expect(element.querySelector('table')?.textContent).toContain('Active');
    expect(notifications.showSuccessKey).not.toHaveBeenCalled();
    expect(editVersion.get('mail-filter:7')).toBe(3);
    expect(notifications.showErrorCode).toHaveBeenCalledWith('MAIL_FILTER_ACCOUNT_DISABLED');
  });

  it('does not update the stored version when the toggle response has an invalid version', () => {
    const { fixture, element } = create();
    flushInitial(fixture, ACCOUNTS, pageResponse({ content: [filterResponse({ active: true })] }));
    const editVersion = TestBed.inject(EditVersionService);
    editVersion.set('mail-filter:7', 3);

    const first = element.querySelector('button[role="switch"]') as HTMLButtonElement;
    first.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7/deactivate')
      .flush(filterResponse({ active: false, version: -1 }));
    expect(editVersion.get('mail-filter:7')).toBe(3);
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();
  });

  function summaryResponse(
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

  it('confirms deletion with the no-history message and refreshes the listing', () => {
    const { fixture, element } = create();
    flushInitial(fixture);
    TestBed.inject(EditVersionService).set('mail-filter:7', 3);

    buttonWithText(element, 'Delete').click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(summaryResponse());
    expect(confirmDialog.confirm).toHaveBeenCalledWith({
      titleKey: 'mailFilters.delete.confirmTitle',
      messageKey: 'mailFilters.delete.confirmNoHistory',
      confirmKey: 'mailFilters.delete.confirm',
      cancelKey: 'mailFilters.delete.cancel',
      confirmTone: 'warn',
    });

    const request = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(request.request.method).toBe('DELETE');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    request.flush(null, { status: 204, statusText: 'No Content' });

    expect(notifications.showSuccessKey).toHaveBeenCalledWith('mailFilters.notifications.deleted');
    expect(TestBed.inject(EditVersionService).get('mail-filter:7')).toBeNull();
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();
  });

  it('confirms deletion with the with-history message when the summary reports history', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonWithText(element, 'Delete').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7/summary')
      .flush(summaryResponse({ lastRunAt: '2026-01-01T00:00:00Z', processed: 3 }));
    expect(confirmDialog.confirm).toHaveBeenCalledWith(
      expect.objectContaining({ messageKey: 'mailFilters.delete.confirmWithHistory' }),
    );
    httpMock
      .expectOne('/api/v1/mail-filters/7')
      .flush(null, { status: 204, statusText: 'No Content' });
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush(pageResponse());
  });

  it('uses the generic delete message when the summary fails', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonWithText(element, 'Delete').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7/summary')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    expect(confirmDialog.confirm).toHaveBeenCalledWith(
      expect.objectContaining({ messageKey: 'mailFilters.delete.confirmUnknown' }),
    );
    httpMock
      .expectOne('/api/v1/mail-filters/7')
      .flush(null, { status: 204, statusText: 'No Content' });
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush(pageResponse());
  });

  it('navigates to not found and skips confirmation when the summary returns 404', () => {
    const { fixture, element } = create();
    flushInitial(fixture);
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    buttonWithText(element, 'Delete').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7/summary')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(confirmDialog.confirm).not.toHaveBeenCalled();
    expect(navigateSpy).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
    httpMock.expectNone('/api/v1/mail-filters/7');
  });

  it('does not delete when confirmation is cancelled', () => {
    confirmDialog.confirm.mockReturnValue(of(false));
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonWithText(element, 'Delete').click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(summaryResponse());
    httpMock.expectNone({ method: 'DELETE', url: '/api/v1/mail-filters/7' });
    expect(confirmDialog.confirm).toHaveBeenCalledTimes(1);
    expect(notifications.showSuccessKey).not.toHaveBeenCalled();
  });

  it('handles a delete failure without refreshing the listing', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonWithText(element, 'Delete').click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(summaryResponse());
    httpMock
      .expectOne('/api/v1/mail-filters/7')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    expect(notifications.showSuccessKey).not.toHaveBeenCalled();
    httpMock.expectNone('/api/v1/mail-filters?page=0&size=20');
    expect(notifications.showErrorKey).toHaveBeenCalledWith('errors.SERVER_ERROR');
  });

  it('goes back one page when deleting the only row of a later page', () => {
    const { fixture, element } = create();
    flushInitial(fixture);
    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    paginator.page.emit({ pageIndex: 1, pageSize: 20, length: 21 } as PageEvent);
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters?page=1&size=20').flush(
      pageResponse({
        content: [filterResponse({ id: 21, name: 'Only row' })],
        page: 1,
        totalElements: 21,
        totalPages: 2,
      }),
    );
    fixture.detectChanges();

    buttonWithText(element, 'Delete').click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters/21/summary').flush(summaryResponse());
    httpMock
      .expectOne('/api/v1/mail-filters/21')
      .flush(null, { status: 204, statusText: 'No Content' });
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();
    expect(paginator.pageIndex).toBe(0);
  });

  it('opens the create dialog and refreshes only when a filter is saved', () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(filterResponse({ id: 12 })) });
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonWithText(element, 'New filter').click();
    fixture.detectChanges();
    expect(dialog.open).toHaveBeenCalledWith(MailFilterFormDialogComponent, {
      data: { mode: 'create' },
      width: MAIL_FILTER_FORM_DIALOG_WIDTH,
      maxWidth: '95vw',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
    expect(notifications.showSuccessKey).toHaveBeenCalledWith('mailFilters.notifications.created');
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush(pageResponse());
  });

  it('opens the edit dialog with the filter and refreshes when saved', () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(filterResponse({ id: 7 })) });
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonWithText(element, 'Edit').click();
    fixture.detectChanges();
    expect(dialog.open).toHaveBeenCalledWith(
      MailFilterFormDialogComponent,
      expect.objectContaining({
        data: expect.objectContaining({
          mode: 'edit',
          filter: expect.objectContaining({ id: 7, name: 'Facturas' }),
        }),
      }),
    );
    expect(notifications.showSuccessKey).toHaveBeenCalledWith('mailFilters.notifications.updated');
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush(pageResponse());
  });

  it('does not refresh when the create or edit dialog closes without a result', () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(undefined) });
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonWithText(element, 'New filter').click();
    buttonWithText(element, 'Edit').click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters?page=0&size=20');
    expect(notifications.showSuccessKey).not.toHaveBeenCalled();
  });

  it('opens the preview dialog with the filter id and name', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonWithText(element, 'Preview').click();
    expect(dialog.open).toHaveBeenCalledWith(MailFilterPreviewDialogComponent, {
      data: { filterId: 7, filterName: 'Facturas' },
      width: MAIL_FILTER_PREVIEW_DIALOG_WIDTH,
      maxWidth: '95vw',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
    const data = dialog.open.mock.calls[0]?.[1].data as MailFilterPreviewDialogData;
    expect(data.filterName).toBe('Facturas');
  });

  it('navigates to not found when the listing returns 404', () => {
    const { fixture } = create();
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    httpMock.expectOne('/api/v1/mail-filters/accounts').flush([...ACCOUNTS]);
    httpMock
      .expectOne('/api/v1/mail-filters?page=0&size=20')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(navigateSpy).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
  });

  it('ignores write actions invoked without permission', () => {
    access.writable = false;
    const { fixture } = create();
    flushInitial(fixture);

    const component = fixture.componentInstance as unknown as {
      createFilter: () => void;
      editFilter: (filter: unknown) => void;
      deleteFilter: (filter: unknown) => void;
      onToggle: (filter: unknown, event: unknown) => void;
    };
    const event = { checked: true, source: { checked: false } };
    component.createFilter();
    component.editFilter({ id: 7 });
    component.deleteFilter({ id: 7 });
    component.onToggle({ id: 7, active: false }, event);
    fixture.detectChanges();

    expect(dialog.open).not.toHaveBeenCalled();
    httpMock.expectNone('/api/v1/mail-filters/7/summary');
    expect(confirmDialog.confirm).not.toHaveBeenCalled();
    expect(event.source.checked).toBe(false);
  });
});
