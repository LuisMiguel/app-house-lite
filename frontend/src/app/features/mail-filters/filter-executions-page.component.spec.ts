import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatPaginator } from '@angular/material/paginator';
import { MatSelect } from '@angular/material/select';
import { MatSlideToggle } from '@angular/material/slide-toggle';
import { MatTabGroup } from '@angular/material/tabs';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { MailFilterExecutionPageResponse } from '../../core/api/generated/models/mail-filter-execution-page-response';
import type { MailFilterExecutionResponse } from '../../core/api/generated/models/mail-filter-execution-response';
import type { MailFilterRunPageResponse } from '../../core/api/generated/models/mail-filter-run-page-response';
import type { MailFilterRunResponse } from '../../core/api/generated/models/mail-filter-run-response';
import type { MailFilterResponse } from '../../core/api/generated/models/mail-filter-response';
import type { MailFilterSummaryResponse } from '../../core/api/generated/models/mail-filter-summary-response';
import { AccessService } from '../../core/access.service';
import { SessionService } from '../../core/auth-session/session.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import { errorInterceptor } from '../../core/errors/error.interceptor';
import { NotificationService } from '../../core/errors/notification.service';
import { ViewportService } from '../../core/layout/viewport.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { FilterExecutionsPageComponent } from './filter-executions-page.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const FILTER: MailFilterResponse = {
  id: 7,
  name: 'Facturas',
  description: 'Invoices',
  accountId: 1,
  groupId: 2,
  criteria: { subject: { mode: 'CONTAINS', value: 'factura' } },
  processorCode: 'NOOP',
  periodicityMinutes: 60,
  active: true,
  createdAt: '2026-01-01T00:00:00Z',
  version: 1,
};

const SUMMARY: MailFilterSummaryResponse = {
  lastRunAt: '2026-12-27T09:00:00Z',
  running: false,
  pending: 2,
  processed: 5,
  error: 1,
  failed: 1,
};

function execution(
  overrides: Partial<MailFilterExecutionResponse> = {},
): MailFilterExecutionResponse {
  return {
    messageId: 101,
    filterId: 7,
    status: 'ERROR',
    attempts: 2,
    subject: 'Factura 101',
    sender: 'billing@example.com',
    lastError: 'SMTP timeout while delivering the processed invoice to the archive',
    receivedAt: '2026-12-27T08:00:00Z',
    processedAt: '2026-12-27T08:01:00Z',
    lastAttemptAt: '2026-12-27T08:01:00Z',
    nextAttemptAt: '2026-12-28T10:00:00Z',
    ...overrides,
  };
}

function executionPage(
  overrides: Partial<MailFilterExecutionPageResponse> = {},
): MailFilterExecutionPageResponse {
  return {
    content: [execution()],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    ...overrides,
  };
}

function run(overrides: Partial<MailFilterRunResponse> = {}): MailFilterRunResponse {
  return {
    id: 50,
    filterId: 7,
    trigger: 'MANUAL',
    result: 'SUCCESS',
    processedCount: 10,
    errorCount: 1,
    actorId: 3,
    startedAt: '2026-12-27T09:00:00Z',
    finishedAt: '2026-12-27T09:01:00Z',
    ...overrides,
  };
}

function runPage(overrides: Partial<MailFilterRunPageResponse> = {}): MailFilterRunPageResponse {
  return {
    content: [run()],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    ...overrides,
  };
}

function buttonByAria(scope: HTMLElement, label: string): HTMLButtonElement {
  const button = scope.querySelector<HTMLButtonElement>(`button[aria-label="${label}"]`);
  if (button === null) {
    throw new Error(`Missing button with aria-label "${label}"`);
  }
  return button;
}

function buttonByText(scope: HTMLElement, text: string): HTMLButtonElement {
  const button = Array.from(scope.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === text,
  );
  if (button === undefined) {
    throw new Error(`Missing button "${text}"`);
  }
  return button;
}

describe('FilterExecutionsPageComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;
  let canWrite: boolean;
  let access: { canWrite: ReturnType<typeof vi.fn> };
  let notifications: {
    showErrorCode: ReturnType<typeof vi.fn>;
    showErrorKey: ReturnType<typeof vi.fn>;
    showSuccessKey: ReturnType<typeof vi.fn>;
  };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };
  let routerSpy: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    viewport = new ViewportStub();
    canWrite = true;
    access = { canWrite: vi.fn(() => canWrite) };
    notifications = {
      showErrorCode: vi.fn(),
      showErrorKey: vi.fn(),
      showSuccessKey: vi.fn(),
    };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    TestBed.configureTestingModule({
      imports: [FilterExecutionsPageComponent],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: ViewportService, useValue: viewport },
        { provide: AccessService, useValue: access },
        { provide: NotificationService, useValue: notifications },
        { provide: ConfirmDialogService, useValue: confirmDialog },
        { provide: SessionService, useValue: { handleUnauthorized: vi.fn() } },
        { provide: CsrfTokenService, useValue: { getToken: () => 'csrf-token', refresh: () => of(undefined) } },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
    routerSpy = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  });

  afterEach(() => {
    vi.useRealTimers();
    httpMock.verify();
    document.querySelectorAll('.cdk-overlay-container').forEach((node) => node.remove());
  });

  function create(id = '7'): {
    fixture: ComponentFixture<FilterExecutionsPageComponent>;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(FilterExecutionsPageComponent);
    fixture.componentRef.setInput('id', id);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  function flushInitial(
    fixture: ComponentFixture<FilterExecutionsPageComponent>,
    filter: MailFilterResponse = FILTER,
    summary: MailFilterSummaryResponse = SUMMARY,
    executions: MailFilterExecutionPageResponse = executionPage(),
    id = '7',
  ): void {
    httpMock.expectOne(`/api/v1/mail-filters/${id}`).flush(filter);
    httpMock.expectOne(`/api/v1/mail-filters/${id}/summary`).flush(summary);
    httpMock
      .expectOne(`/api/v1/mail-filters/${id}/executions?page=0&size=20`)
      .flush(executions);
    fixture.detectChanges();
  }

  function selectTab(
    fixture: ComponentFixture<FilterExecutionsPageComponent>,
    index: number,
  ): void {
    const tabGroup = fixture.debugElement.query(By.directive(MatTabGroup));
    tabGroup.triggerEventHandler('selectedIndexChange', index);
    fixture.detectChanges();
  }

  function selectStatus(
    fixture: ComponentFixture<FilterExecutionsPageComponent>,
    value: unknown,
  ): void {
    const select = fixture.debugElement.query(By.directive(MatSelect));
    select.triggerEventHandler('selectionChange', { value });
    fixture.detectChanges();
  }

  function toggleAutoRefresh(
    fixture: ComponentFixture<FilterExecutionsPageComponent>,
    checked: boolean,
  ): void {
    const toggle = fixture.debugElement.query(By.directive(MatSlideToggle));
    toggle.triggerEventHandler('change', { checked });
    fixture.detectChanges();
  }

  function triggerPage(
    fixture: ComponentFixture<FilterExecutionsPageComponent>,
    label: string,
    pageIndex: number,
    pageSize: number,
  ): void {
    const paginators = fixture.debugElement.queryAll(By.directive(MatPaginator));
    const target =
      paginators.find(
        (paginator) => (paginator.nativeElement as HTMLElement).getAttribute('aria-label') === label,
      ) ?? paginators.at(-1);
    target?.triggerEventHandler('page', { pageIndex, pageSize });
    fixture.detectChanges();
  }

  it('redirects to /not-found and makes no requests when the route id is invalid', () => {
    const { fixture } = create('abc');

    expect(routerSpy).toHaveBeenCalledWith(['/not-found']);
    expect(fixture.componentInstance).toBeTruthy();
    httpMock.expectNone(() => true);
  });

  it('renders the summary, counters, desktop execution table and full error details', () => {
    const { fixture, element } = create();
    const longError = `${'Detalle completo del fallo '.repeat(8)}FIN`;
    flushInitial(fixture, FILTER, SUMMARY, executionPage({
      content: [
        execution({ lastError: longError, status: 'ERROR' }),
        execution({
          messageId: 102,
          status: 'PENDING',
          subject: '',
          sender: '',
          lastError: '',
          receivedAt: '',
          nextAttemptAt: '',
        }),
        execution({ messageId: 103, status: 'PROCESSED', attempts: 1 }),
        execution({ messageId: 104, status: 'FAILED', attempts: 4 }),
      ],
      totalElements: 4,
    }));

    expect(element.textContent).toContain('Filter executions');
    expect(element.textContent).toContain('Facturas');
    expect(element.textContent).toContain('Every hour');
    expect(element.textContent).toContain('No run in progress');
    expect(element.textContent).not.toContain('Never');

    const counters = element.querySelector<HTMLElement>(
      '.app-filter-executions-page__counters',
    );
    expect(counters?.textContent).toContain('Pending');
    expect(counters?.textContent).toContain('2');
    expect(counters?.textContent).toContain('Processed');
    expect(counters?.textContent).toContain('5');
    expect(counters?.textContent).toContain('With error');
    expect(counters?.textContent).toContain('1');
    expect(counters?.textContent).toContain('Failed');

    expect(element.querySelector('table[mat-table]')).not.toBeNull();
    expect(element.querySelector('.app-filter-executions-page__cards')).toBeNull();
    expect(element.textContent).toContain(longError);
    expect(element.textContent).toContain('Factura 101');
    expect(element.textContent).toContain('No subject');
    expect(element.textContent).toContain('No sender');
    expect(element.textContent).toContain('Error');
    expect(element.textContent).toContain('Pending');
    expect(element.textContent).toContain('Processed');
    expect(element.textContent).toContain('Failed');
    expect(element.textContent).toContain('2026');
    expect(element.querySelector('.app-filter-execution-status--error')).not.toBeNull();
    expect(element.querySelector('.app-filter-execution-status--warning')).not.toBeNull();
    expect(element.querySelector('.app-filter-execution-status--success')).not.toBeNull();
    expect(
      element.querySelector<HTMLTableHeaderCellElement>('th')?.getAttribute('scope'),
    ).toBe('col');
    expect(buttonByAria(element, 'Reprocess email Factura 101')).not.toBeNull();
  });

  it('uses fallbacks for filter name, periodicity and an empty last run', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      { ...FILTER, name: '', periodicityMinutes: undefined },
      { lastRunAt: undefined, running: false, pending: 0, processed: 0, error: 0, failed: 0 },
    );

    expect(element.textContent).toContain('Filter #7');
    expect(element.textContent).toContain('Never');
    expect(element.querySelector('.app-filter-executions-page__summary')?.textContent).toContain(
      '—',
    );
  });

  it('shows header load errors with retry and reloads filter and summary', () => {
    const { fixture, element } = create();
    httpMock
      .expectOne('/api/v1/mail-filters/7')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(SUMMARY);
    httpMock.expectOne('/api/v1/mail-filters/7/executions?page=0&size=20').flush(executionPage());
    fixture.detectChanges();

    expect(element.textContent).toContain('The filter could not be loaded.');
    expect(element.querySelector('app-error-state')).not.toBeNull();

    buttonByText(element, 'Retry').click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters/7').flush(FILTER);
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(SUMMARY);
    fixture.detectChanges();

    expect(element.textContent).not.toContain('The filter could not be loaded.');
    expect(element.textContent).toContain('Facturas');
  });

  it('shows a summary load error with retry when the summary request fails', () => {
    const { fixture, element } = create();
    httpMock.expectOne('/api/v1/mail-filters/7').flush(FILTER);
    httpMock
      .expectOne('/api/v1/mail-filters/7/summary')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    httpMock.expectOne('/api/v1/mail-filters/7/executions?page=0&size=20').flush(executionPage());
    fixture.detectChanges();

    expect(element.textContent).toContain('The filter summary could not be loaded.');
    buttonByText(element, 'Retry').click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters/7').flush(FILTER);
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(SUMMARY);
    fixture.detectChanges();

    expect(element.textContent).toContain('No run in progress');
  });

  it('shows a list load error with retry and reloads the execution page', () => {
    const { fixture, element } = create();
    httpMock.expectOne('/api/v1/mail-filters/7').flush(FILTER);
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(SUMMARY);
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=0&size=20')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(element.textContent).toContain('The processed emails could not be loaded.');
    buttonByText(element, 'Retry').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=0&size=20')
      .flush(executionPage());
    fixture.detectChanges();

    expect(element.textContent).toContain('Factura 101');
  });

  it('delegates 404 filter and list errors to the interceptor without local error states', () => {
    const first = create();
    httpMock
      .expectOne('/api/v1/mail-filters/7')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(SUMMARY);
    httpMock.expectOne('/api/v1/mail-filters/7/executions?page=0&size=20').flush(executionPage());
    first.fixture.detectChanges();
    expect(routerSpy).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
    expect(first.element.querySelector('app-error-state')).toBeNull();

    routerSpy.mockClear();
    first.fixture.destroy();

    const second = create();
    httpMock.expectOne('/api/v1/mail-filters/7').flush(FILTER);
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(SUMMARY);
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=0&size=20')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    second.fixture.detectChanges();

    expect(routerSpy).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
    expect(second.element.querySelector('app-error-state')).toBeNull();
  });

  it('filters by status, resets the page and distinguishes empty states', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      FILTER,
      SUMMARY,
      executionPage({ content: [], totalElements: 0, totalPages: 0 }),
    );

    expect(element.textContent).toContain('This filter has no processed emails yet.');

    selectStatus(fixture, 'ERROR');
    const filteredRequest = httpMock.expectOne(
      '/api/v1/mail-filters/7/executions?status=ERROR&page=0&size=20',
    );
    filteredRequest.flush(executionPage({ content: [], totalElements: 0, totalPages: 0 }));
    fixture.detectChanges();
    expect(element.textContent).toContain('There are no emails with the selected status.');

    selectStatus(fixture, 'bogus');
    httpMock.expectOne('/api/v1/mail-filters/7/executions?page=0&size=20').flush(executionPage());
    fixture.detectChanges();
    expect(element.textContent).toContain('Factura 101');
  });

  it('paginates executions with server page and size', () => {
    const { fixture, element } = create();
    flushInitial(fixture, FILTER, SUMMARY, executionPage({ totalElements: 40, totalPages: 2 }));

    triggerPage(fixture, 'Processed emails pagination', 1, 10);
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=1&size=10')
      .flush(
        executionPage({
          content: [execution({ messageId: 200, subject: 'Factura 200' })],
          page: 1,
          size: 10,
          totalElements: 40,
          totalPages: 4,
        }),
      );
    fixture.detectChanges();

    expect(element.textContent).toContain('Factura 200');
    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    expect(paginator.pageIndex).toBe(1);
    expect(paginator.pageSize).toBe(10);
  });

  it('renders mobile cards with the complete error text and reprocess action', () => {
    viewport.setDesktop(false);
    const { fixture, element } = create();
    const longError = `${'Error muy largo sin truncar '.repeat(10)}FIN`;
    flushInitial(fixture, FILTER, SUMMARY, executionPage({
      content: [execution({ lastError: longError })],
    }));

    expect(element.querySelector('table[mat-table]')).toBeNull();
    const cards = element.querySelector('.app-filter-executions-page__cards');
    expect(cards).not.toBeNull();
    expect(cards?.textContent).toContain(longError);
    expect(cards?.textContent).toContain('Factura 101');
    expect(cards?.querySelector('dl')).not.toBeNull();
    expect(buttonByAria(element, 'Reprocess email Factura 101')).not.toBeNull();
  });

  it('loads runs lazily, renders in-progress runs and paginates while keeping executions state', () => {
    const { fixture, element } = create();
    flushInitial(fixture, FILTER, SUMMARY, executionPage({ totalElements: 30, totalPages: 2 }));
    httpMock.expectNone('/api/v1/mail-filters/7/runs?page=0&size=20');

    selectStatus(fixture, 'ERROR');
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?status=ERROR&page=0&size=20')
      .flush(executionPage());
    fixture.detectChanges();

    selectTab(fixture, 1);
    const runsRequest = httpMock.expectOne('/api/v1/mail-filters/7/runs?page=0&size=20');
    runsRequest.flush(
      runPage({
        content: [
          run(),
          run({ id: 51, trigger: 'SCHEDULED', result: undefined, finishedAt: undefined, processedCount: 0 }),
        ],
        totalElements: 25,
        totalPages: 2,
      }),
    );
    fixture.detectChanges();

    expect(element.textContent).toContain('Manual');
    expect(element.textContent).toContain('Scheduled');
    expect(element.textContent).toContain('Successful');
    expect(element.querySelector('table[mat-table]')?.textContent).toContain('—');

    triggerPage(fixture, 'Execution history pagination', 1, 10);
    httpMock
      .expectOne('/api/v1/mail-filters/7/runs?page=1&size=10')
      .flush(
        runPage({
          content: [run({ id: 52, trigger: 'MANUAL', result: 'PARTIAL', processedCount: 3 })],
          page: 1,
          size: 10,
          totalElements: 25,
          totalPages: 3,
        }),
      );
    fixture.detectChanges();

    selectTab(fixture, 0);
    fixture.detectChanges();
    expect(element.textContent).toContain('Factura 101');
    expect(element.querySelector<HTMLElement>('mat-select')?.textContent).toContain('Error');

    selectTab(fixture, 1);
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters/7/runs?page=0&size=20');
  });

  it('shows runs load error with retry and empty state', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    selectTab(fixture, 1);
    httpMock
      .expectOne('/api/v1/mail-filters/7/runs?page=0&size=20')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(element.textContent).toContain('The execution history could not be loaded.');

    buttonByText(element, 'Retry').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7/runs?page=0&size=20')
      .flush(runPage({ content: [], totalElements: 0, totalPages: 0 }));
    fixture.detectChanges();
    expect(element.textContent).toContain('This filter has no recorded executions yet.');
  });

  it('renders runs as mobile cards with empty finished date and result', () => {
    viewport.setDesktop(false);
    const { fixture, element } = create();
    flushInitial(fixture);

    selectTab(fixture, 1);
    httpMock
      .expectOne('/api/v1/mail-filters/7/runs?page=0&size=20')
      .flush(
        runPage({
          content: [
            run({
              trigger: undefined,
              result: undefined,
              finishedAt: undefined,
              startedAt: undefined,
            }),
          ],
        }),
      );
    fixture.detectChanges();

    const cards = element.querySelector('.app-filter-executions-page__cards');
    expect(cards).not.toBeNull();
    expect(cards?.textContent).toContain('Start');
    expect(cards?.textContent).toContain('End');
    expect(cards?.textContent).toContain('—');
  });

  it('shows a read-only view for READER without write actions but keeps refresh', () => {
    canWrite = false;
    const { fixture, element } = create();
    flushInitial(fixture);

    const readOnly = element.querySelector('.app-filter-executions-page__readonly');
    expect(readOnly?.getAttribute('role')).toBe('status');
    expect(readOnly?.textContent).toContain('You have read-only access to filter executions.');
    expect(element.querySelector('button[aria-label="Launch a manual run of the filter"]')).toBeNull();
    expect(
      element.querySelector(
        'button[aria-label="Reprocess emails with error status for the filter"]',
      ),
    ).toBeNull();
    expect(element.querySelector('button[aria-label="Reprocess all emails for the filter"]')).toBeNull();
    expect(element.querySelector('button[aria-label^="Reprocess email"]')).toBeNull();
    expect(element.querySelector('th')?.textContent).not.toContain('Actions');
    expect(element.querySelector('button[aria-label="Refresh summary and list"]')).not.toBeNull();
    expect(element.querySelector('mat-slide-toggle')).not.toBeNull();
  });

  it('disables write actions and shows the running note while a run is in progress', () => {
    const { fixture, element } = create();
    flushInitial(fixture, FILTER, { ...SUMMARY, running: true });

    expect(element.textContent).toContain('Run in progress');
    expect(element.textContent).toContain(
      'A run is in progress. Write actions will be available when it finishes.',
    );
    expect(buttonByAria(element, 'Launch a manual run of the filter').disabled).toBe(true);
    expect(
      buttonByAria(element, 'Reprocess emails with error status for the filter').disabled,
    ).toBe(true);
    expect(buttonByAria(element, 'Reprocess all emails for the filter').disabled).toBe(true);
    expect(buttonByAria(element, 'Reprocess email Factura 101').disabled).toBe(true);
    expect(buttonByAria(element, 'Refresh summary and list').disabled).toBe(false);

    buttonByAria(element, 'Launch a manual run of the filter').click();
    expect(confirmDialog.confirm).not.toHaveBeenCalled();
  });

  it('asks for confirmation and does not send write requests when cancelled', () => {
    const { fixture, element } = create();
    flushInitial(fixture);
    confirmDialog.confirm.mockReturnValue(of(false));

    buttonByAria(element, 'Launch a manual run of the filter').click();
    buttonByAria(element, 'Reprocess emails with error status for the filter').click();
    buttonByAria(element, 'Reprocess all emails for the filter').click();
    buttonByAria(element, 'Reprocess email Factura 101').click();
    fixture.detectChanges();

    expect(confirmDialog.confirm).toHaveBeenCalledTimes(4);
    expect(confirmDialog.confirm).toHaveBeenNthCalledWith(1, {
      titleKey: 'mailFilters.executions.confirm.runTitle',
      messageKey: 'mailFilters.executions.confirm.runMessage',
      confirmKey: 'mailFilters.executions.confirm.runConfirm',
      cancelKey: 'mailFilters.executions.confirm.cancel',
      confirmTone: 'warn',
    });
    expect(confirmDialog.confirm).toHaveBeenNthCalledWith(2, {
      titleKey: 'mailFilters.executions.confirm.reprocessErrorsTitle',
      messageKey: 'mailFilters.executions.confirm.reprocessErrorsMessage',
      confirmKey: 'mailFilters.executions.confirm.reprocessErrorsConfirm',
      cancelKey: 'mailFilters.executions.confirm.cancel',
      confirmTone: 'warn',
    });
    expect(confirmDialog.confirm).toHaveBeenNthCalledWith(3, {
      titleKey: 'mailFilters.executions.confirm.reprocessAllTitle',
      messageKey: 'mailFilters.executions.confirm.reprocessAllMessage',
      confirmKey: 'mailFilters.executions.confirm.reprocessAllConfirm',
      cancelKey: 'mailFilters.executions.confirm.cancel',
      confirmTone: 'warn',
    });
    expect(confirmDialog.confirm).toHaveBeenNthCalledWith(4, {
      titleKey: 'mailFilters.executions.confirm.reprocessMessageTitle',
      messageKey: 'mailFilters.executions.confirm.reprocessMessageMessage',
      messageParams: { subject: 'Factura 101' },
      confirmKey: 'mailFilters.executions.confirm.reprocessMessageConfirm',
      cancelKey: 'mailFilters.executions.confirm.cancel',
      confirmTone: 'warn',
    });
    httpMock.expectNone((request) => request.method === 'POST');
    expect(notifications.showSuccessKey).not.toHaveBeenCalled();
  });

  it('runs the filter after confirmation with CSRF, disables while pending and reloads summary and tab', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    const runButton = buttonByAria(element, 'Launch a manual run of the filter');
    runButton.click();
    fixture.detectChanges();

    const post = httpMock.expectOne((request) =>
      request.method === 'POST' && request.url === '/api/v1/mail-filters/7/run',
    );
    expect(post.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(runButton.disabled).toBe(true);

    post.flush(run());
    fixture.detectChanges();
    expect(notifications.showSuccessKey).toHaveBeenCalledWith(
      'mailFilters.executions.notifications.runSuccess',
    );
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush({ ...SUMMARY, running: true });
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=0&size=20')
      .flush(executionPage());
    fixture.detectChanges();

    expect(runButton.disabled).toBe(true);
    expect(element.textContent).toContain('Run in progress');
  });

  it('reprocesses errors and all after confirmation with CSRF and notifications', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonByAria(element, 'Reprocess emails with error status for the filter').click();
    fixture.detectChanges();
    const errorsPost = httpMock.expectOne((request) =>
      request.method === 'POST' && request.url === '/api/v1/mail-filters/7/reprocess',
    );
    expect(errorsPost.request.params.get('all')).toBe('false');
    expect(errorsPost.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    errorsPost.flush(run());
    fixture.detectChanges();
    expect(notifications.showSuccessKey).toHaveBeenCalledWith(
      'mailFilters.executions.notifications.reprocessErrorsSuccess',
    );
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(SUMMARY);
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=0&size=20')
      .flush(executionPage());
    fixture.detectChanges();

    buttonByAria(element, 'Reprocess all emails for the filter').click();
    fixture.detectChanges();
    const allPost = httpMock.expectOne((request) =>
      request.method === 'POST' && request.url === '/api/v1/mail-filters/7/reprocess',
    );
    expect(allPost.request.params.get('all')).toBe('true');
    expect(allPost.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    allPost.flush(run());
    fixture.detectChanges();
    expect(notifications.showSuccessKey).toHaveBeenCalledWith(
      'mailFilters.executions.notifications.reprocessAllSuccess',
    );
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(SUMMARY);
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=0&size=20')
      .flush(executionPage());
    fixture.detectChanges();
  });

  it('reprocesses a single message and uses the no-subject confirmation when subject is missing', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      FILTER,
      SUMMARY,
      executionPage({
        content: [execution({ subject: '' })],
      }),
    );

    buttonByAria(element, 'Reprocess the selected email').click();
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenCalledWith({
      titleKey: 'mailFilters.executions.confirm.reprocessMessageTitle',
      messageKey: 'mailFilters.executions.confirm.reprocessMessageNoSubject',
      confirmKey: 'mailFilters.executions.confirm.reprocessMessageConfirm',
      cancelKey: 'mailFilters.executions.confirm.cancel',
      confirmTone: 'warn',
    });
    const post = httpMock.expectOne((request) =>
      request.method === 'POST' &&
      request.url === '/api/v1/mail-filters/7/executions/101/reprocess',
    );
    expect(post.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    post.flush(run());
    fixture.detectChanges();
    expect(notifications.showSuccessKey).toHaveBeenCalledWith(
      'mailFilters.executions.notifications.reprocessMessageSuccess',
    );
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(SUMMARY);
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=0&size=20')
      .flush(executionPage());
    fixture.detectChanges();
  });

  it('reloads the active runs tab after a successful action when it was already loaded', () => {
    const { fixture, element } = create();
    flushInitial(fixture);
    selectTab(fixture, 1);
    httpMock.expectOne('/api/v1/mail-filters/7/runs?page=0&size=20').flush(runPage());
    fixture.detectChanges();

    buttonByAria(element, 'Launch a manual run of the filter').click();
    fixture.detectChanges();
    httpMock
      .expectOne((request) => request.method === 'POST' && request.url === '/api/v1/mail-filters/7/run')
      .flush(run());
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush(SUMMARY);
    httpMock.expectOne('/api/v1/mail-filters/7/runs?page=0&size=20').flush(runPage());
    fixture.detectChanges();

    expect(notifications.showSuccessKey).toHaveBeenCalledWith(
      'mailFilters.executions.notifications.runSuccess',
    );
    expect(element.textContent).toContain('Manual');
  });

  it('reloads only the summary on 409 FILTER_RUN_IN_PROGRESS without a success notice', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonByAria(element, 'Launch a manual run of the filter').click();
    fixture.detectChanges();
    httpMock
      .expectOne((request) => request.method === 'POST' && request.url === '/api/v1/mail-filters/7/run')
      .flush({ code: 'FILTER_RUN_IN_PROGRESS' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(notifications.showErrorCode).toHaveBeenCalledWith('FILTER_RUN_IN_PROGRESS');
    expect(notifications.showSuccessKey).not.toHaveBeenCalled();
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush({ ...SUMMARY, running: true });
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters/7/executions?page=0&size=20');
    expect(element.textContent).toContain('Run in progress');
    expect(buttonByAria(element, 'Launch a manual run of the filter').disabled).toBe(true);
  });

  it('does not reload summary or notify success for other action errors', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonByAria(element, 'Launch a manual run of the filter').click();
    fixture.detectChanges();
    httpMock
      .expectOne((request) => request.method === 'POST' && request.url === '/api/v1/mail-filters/7/run')
      .flush({ code: 'INVALID_FILTER' }, { status: 422, statusText: 'Unprocessable Entity' });
    fixture.detectChanges();

    expect(notifications.showSuccessKey).not.toHaveBeenCalled();
    expect(notifications.showErrorCode).toHaveBeenCalledWith('INVALID_FILTER');
    httpMock.expectNone('/api/v1/mail-filters/7/summary');
    expect(buttonByAria(element, 'Launch a manual run of the filter').disabled).toBe(false);
  });

  it('shows a summary error if the reload after an action fails', () => {
    const { fixture, element } = create();
    flushInitial(fixture);

    buttonByAria(element, 'Launch a manual run of the filter').click();
    fixture.detectChanges();
    httpMock
      .expectOne((request) => request.method === 'POST' && request.url === '/api/v1/mail-filters/7/run')
      .flush(run());
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7/summary')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=0&size=20')
      .flush(executionPage());
    fixture.detectChanges();

    expect(element.textContent).toContain('The filter summary could not be loaded.');
  });

  it('refreshes manually without losing status filter or page and prevents overlapping refreshes', () => {
    const { fixture, element } = create();
    flushInitial(fixture, FILTER, SUMMARY, executionPage({ totalElements: 40, totalPages: 2 }));
    selectStatus(fixture, 'ERROR');
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?status=ERROR&page=0&size=20')
      .flush(executionPage());
    fixture.detectChanges();
    triggerPage(fixture, 'Processed emails pagination', 1, 10);
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?status=ERROR&page=1&size=10')
      .flush(executionPage());
    fixture.detectChanges();

    const refreshButton = buttonByAria(element, 'Refresh summary and list');
    refreshButton.click();
    fixture.detectChanges();
    expect(refreshButton.disabled).toBe(true);
    expect(element.textContent).toContain('Refreshing…');
    refreshButton.click();
    fixture.detectChanges();

    const summaryRequest = httpMock.expectOne('/api/v1/mail-filters/7/summary');
    const executionsRequest = httpMock.expectOne(
      '/api/v1/mail-filters/7/executions?status=ERROR&page=1&size=10',
    );
    httpMock.expectNone('/api/v1/mail-filters/7/summary');
    httpMock.expectNone('/api/v1/mail-filters/7/executions?status=ERROR&page=1&size=10');

    summaryRequest.flush(SUMMARY);
    executionsRequest.flush(
      executionPage({
        content: [execution({ messageId: 300, subject: 'Factura 300' })],
        page: 1,
        size: 10,
      }),
    );
    fixture.detectChanges();

    expect(element.textContent).toContain('Factura 300');
    expect(refreshButton.disabled).toBe(false);
    expect(element.textContent).not.toContain('Refreshing…');
  });

  it('refreshes the loaded runs tab and ignores refresh errors while keeping data', () => {
    const { fixture, element } = create();
    flushInitial(fixture);
    selectTab(fixture, 1);
    httpMock.expectOne('/api/v1/mail-filters/7/runs?page=0&size=20').flush(runPage());
    fixture.detectChanges();

    buttonByAria(element, 'Refresh summary and list').click();
    fixture.detectChanges();
    const summaryRequest = httpMock.expectOne('/api/v1/mail-filters/7/summary');
    const runsRequest = httpMock.expectOne('/api/v1/mail-filters/7/runs?page=0&size=20');
    httpMock.expectNone('/api/v1/mail-filters/7/executions?page=0&size=20');
    summaryRequest.flush(SUMMARY);
    runsRequest.flush(runPage({ content: [run({ id: 60, processedCount: 7 })] }));
    fixture.detectChanges();

    expect(element.textContent).toContain('7');

    buttonByAria(element, 'Refresh summary and list').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7/summary')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    httpMock
      .expectOne('/api/v1/mail-filters/7/runs?page=0&size=20')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(element.textContent).not.toContain('The execution history could not be loaded.');
    expect(element.textContent).toContain('Manual');
  });

  it('auto-refreshes only while running, avoids overlap, stops when running becomes false', () => {
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    const { fixture, element } = create();
    flushInitial(fixture, FILTER, { ...SUMMARY, running: true });

    vi.advanceTimersByTime(4999);
    httpMock.expectNone('/api/v1/mail-filters/7/summary');

    vi.advanceTimersByTime(1);
    const summaryRequest = httpMock.expectOne('/api/v1/mail-filters/7/summary');
    const executionsRequest = httpMock.expectOne(
      '/api/v1/mail-filters/7/executions?page=0&size=20',
    );
    vi.advanceTimersByTime(5000);
    httpMock.expectNone('/api/v1/mail-filters/7/summary');
    httpMock.expectNone('/api/v1/mail-filters/7/executions?page=0&size=20');

    summaryRequest.flush({ ...SUMMARY, running: true });
    executionsRequest.flush(executionPage());
    fixture.detectChanges();

    vi.advanceTimersByTime(5000);
    const nextSummary = httpMock.expectOne('/api/v1/mail-filters/7/summary');
    const nextExecutions = httpMock.expectOne('/api/v1/mail-filters/7/executions?page=0&size=20');
    nextSummary.flush({ ...SUMMARY, running: false });
    nextExecutions.flush(executionPage());
    fixture.detectChanges();

    vi.advanceTimersByTime(5000);
    httpMock.expectNone('/api/v1/mail-filters/7/summary');
    httpMock.expectNone('/api/v1/mail-filters/7/executions?page=0&size=20');
    expect(element.textContent).not.toContain('Run in progress');
  });

  it('does not auto-refresh when no run is in progress', () => {
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    const { fixture, element } = create();
    flushInitial(fixture, FILTER, { ...SUMMARY, running: false });

    vi.advanceTimersByTime(15000);

    httpMock.expectNone('/api/v1/mail-filters/7/summary');
    httpMock.expectNone('/api/v1/mail-filters/7/executions?page=0&size=20');
    expect(element.textContent).toContain('No run in progress');
  });

  it('stops auto-refresh when toggled off, restarts when toggled on and reschedules on manual refresh', () => {
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    const { fixture, element } = create();
    flushInitial(fixture, FILTER, { ...SUMMARY, running: true });

    toggleAutoRefresh(fixture, false);
    vi.advanceTimersByTime(6000);
    httpMock.expectNone('/api/v1/mail-filters/7/summary');

    toggleAutoRefresh(fixture, true);
    vi.advanceTimersByTime(4000);
    buttonByAria(fixture.nativeElement as HTMLElement, 'Refresh summary and list').click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush({ ...SUMMARY, running: true });
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=0&size=20')
      .flush(executionPage());
    fixture.detectChanges();

    vi.advanceTimersByTime(4999);
    httpMock.expectNone('/api/v1/mail-filters/7/summary');
    vi.advanceTimersByTime(1);
    httpMock.expectOne('/api/v1/mail-filters/7/summary').flush({ ...SUMMARY, running: true });
    httpMock
      .expectOne('/api/v1/mail-filters/7/executions?page=0&size=20')
      .flush(executionPage());
    fixture.detectChanges();
    expect(element.textContent).toContain('Factura 101');
  });

  it('clears the auto-refresh timer on destroy', () => {
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    const clearTimeoutSpy = vi.spyOn(globalThis, 'clearTimeout');
    const { fixture } = create();
    flushInitial(fixture, FILTER, { ...SUMMARY, running: true });

    fixture.destroy();
    expect(clearTimeoutSpy).toHaveBeenCalled();
    vi.advanceTimersByTime(10000);

    httpMock.expectNone('/api/v1/mail-filters/7/summary');
    httpMock.expectNone('/api/v1/mail-filters/7/executions?page=0&size=20');
  });
});
