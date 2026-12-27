import { type DebugElement, signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatDialog } from '@angular/material/dialog';
import { MatPaginator } from '@angular/material/paginator';
import { MatTabGroup } from '@angular/material/tabs';
import { By } from '@angular/platform-browser';
import { NavigationEnd, provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { filter, firstValueFrom } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { AccessLogPageResponse } from '../../core/api/generated/models/access-log-page-response';
import type { AuditLogPageResponse } from '../../core/api/generated/models/audit-log-page-response';
import { ViewportService } from '../../core/layout/viewport.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { AuditDetailDialogComponent } from './audit-detail-dialog.component';
import { LogsFiltersComponent } from './logs-filters.component';
import { LogsPageComponent } from './logs-page.component';
import type { LogsFilters } from './logs-query';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const FROM = '2026-01-15T10:00:00.000Z';
const TO = '2026-01-15T11:00:00.000Z';
const OCCURRED_AT = '2026-01-15T10:30:00.000Z';

const ACCESS_PAGE: AccessLogPageResponse = {
  content: [
    {
      id: 2,
      userId: 5,
      email: 'ada@example.com',
      type: 'LOGIN_OK',
      occurredAt: OCCURRED_AT,
      ip: '10.0.0.1',
      userAgent: 'Mozilla/5.0 Test Agent',
    },
    {
      id: 1,
      type: 'FUTURE_TYPE',
    },
  ],
  page: 0,
  size: 20,
  totalElements: 25,
  totalPages: 2,
};

const AUDIT_PAGE: AuditLogPageResponse = {
  content: [
    {
      id: 20,
      actorId: 7,
      action: 'MAIL_ATTACHMENT_DOWNLOADED',
      entityType: 'MAIL_ATTACHMENT',
      entityId: 3,
      groupId: 1,
      occurredAt: OCCURRED_AT,
      previousValue: { name: 'old' },
      newValue: { name: 'new' },
    },
    {
      id: 19,
      action: 'FUTURE_ACTION',
      entityType: 'FUTURE_ENTITY',
    },
  ],
  page: 1,
  size: 10,
  totalElements: 12,
  totalPages: 2,
};

function formattedDate(iso: string): string {
  return new Intl.DateTimeFormat('es-ES', {
    dateStyle: 'medium',
    timeStyle: 'medium',
  }).format(new Date(iso));
}

interface Opened {
  readonly harness: RouterTestingHarness;
  readonly element: HTMLElement;
  readonly debug: DebugElement;
}

describe('LogsPageComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;
  let dialog: { open: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    localStorage.clear();
    viewport = new ViewportStub();
    dialog = { open: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'mantenimiento/registros', component: LogsPageComponent }]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
        { provide: ViewportService, useValue: viewport },
        { provide: MatDialog, useValue: dialog },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  async function open(url = '/mantenimiento/registros'): Promise<Opened> {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url);
    harness.detectChanges();
    const element = harness.routeNativeElement as HTMLElement;
    return { harness, element, debug: harness.fixture.debugElement };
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

  async function settle(harness: RouterTestingHarness): Promise<void> {
    await Promise.resolve();
    harness.detectChanges();
    await Promise.resolve();
    harness.detectChanges();
  }

  function tabDebug(debug: DebugElement): DebugElement {
    return debug.query(By.directive(MatTabGroup));
  }

  function filtersDebug(debug: DebugElement): DebugElement {
    return debug.query(By.directive(LogsFiltersComponent));
  }

  function paginatorOf(debug: DebugElement): MatPaginator {
    return debug.query(By.directive(MatPaginator)).componentInstance as MatPaginator;
  }

  it('loads the active access tab with loading state, server pagination and a desktop table', async () => {
    const { harness, element } = await open();

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    expect(element.querySelector('h1')?.textContent).toContain('Logs');
    expect(element.textContent).toContain('Read-only view of the access and audit logs.');
    expect(element.querySelector('app-logs-filters')).not.toBeNull();
    const tabLabels = Array.from(element.querySelectorAll('.mat-mdc-tab')).map((tab) =>
      tab.textContent?.trim(),
    );
    expect(tabLabels).toEqual(['Access', 'Audit']);

    const request = httpMock.expectOne('/api/v1/access-logs?page=0&size=20');
    expect(request.request.method).toBe('GET');
    request.flush(ACCESS_PAGE);
    harness.detectChanges();
    await harness.fixture.whenStable();

    expect(element.querySelector('app-loading-state')).toBeNull();
    expect(element.querySelector('table[aria-label="Audit log list"]')).toBeNull();
    const table = element.querySelector('table');
    expect(table?.getAttribute('aria-label')).toBe('Access events list');
    const headers = Array.from(table?.querySelectorAll('th') ?? []).map((th) =>
      th.textContent?.trim(),
    );
    expect(headers).toEqual(['Date and time', 'Email', 'Event type', 'IP', 'User agent']);
    const rows = Array.from(table?.querySelectorAll('tbody tr') ?? []);
    expect(rows).toHaveLength(2);
    expect(rows[0]?.textContent).toContain(formattedDate(OCCURRED_AT));
    expect(rows[0]?.textContent).toContain('ada@example.com');
    expect(rows[0]?.textContent).toContain('Successful sign-in');
    expect(rows[0]?.textContent).toContain('10.0.0.1');
    expect(rows[0]?.textContent).toContain('Mozilla/5.0 Test Agent');
    expect(rows[0]?.textContent).not.toContain('FUTURE_TYPE');
    expect(rows[1]?.textContent).toContain('FUTURE_TYPE');
    expect(rows[1]?.textContent).not.toContain('ada@example.com');
    expect(rows[1]?.querySelectorAll('td')[0]?.textContent?.trim()).toBe('—');
    expect(rows[1]?.querySelectorAll('td')[1]?.textContent?.trim()).toBe('—');
    expect(rows[1]?.querySelectorAll('td')[3]?.textContent?.trim()).toBe('—');
    expect(rows[1]?.querySelectorAll('td')[4]?.textContent?.trim()).toBe('—');

    const paginator = paginatorOf(harness.fixture.debugElement);
    expect(paginator.length).toBe(25);
    expect(paginator.pageIndex).toBe(0);
    expect(paginator.pageSize).toBe(20);
    expect(paginator.pageSizeOptions).toEqual([10, 20, 50, 100]);
    expect(element.querySelector('mat-paginator')?.getAttribute('aria-label')).toBe(
      'Log pagination',
    );
  });

  it('renders access cards and collapsed filters on mobile', async () => {
    viewport.setDesktop(false);
    const { harness, element } = await open();
    httpMock.expectOne('/api/v1/access-logs?page=0&size=20').flush(ACCESS_PAGE);
    harness.detectChanges();

    expect(element.querySelector('table')).toBeNull();
    expect(element.querySelector('mat-paginator')).not.toBeNull();
    expect(element.querySelector('.app-logs-filters__toggle')).not.toBeNull();
    expect(element.querySelector('form')).toBeNull();

    const list = element.querySelector('ul');
    expect(list?.getAttribute('aria-label')).toBe('Access events');
    const cards = Array.from(list?.querySelectorAll('li') ?? []);
    expect(cards).toHaveLength(2);
    expect(cards[0]?.textContent).toContain('Date and time');
    expect(cards[0]?.textContent).toContain(formattedDate(OCCURRED_AT));
    expect(cards[0]?.textContent).toContain('ada@example.com');
    expect(cards[0]?.textContent).toContain('Successful sign-in');
    expect(cards[0]?.textContent).toContain('10.0.0.1');
    expect(cards[0]?.textContent).toContain('Mozilla/5.0 Test Agent');
    expect(cards[1]?.textContent).toContain('FUTURE_TYPE');
    expect(cards[1]?.textContent?.match(/—/g)?.length).toBeGreaterThanOrEqual(3);
  });

  it('renders the audit tab from the URL with translated labels, unknown codes and detail dialog', async () => {
    const { harness, element } = await open(
      '/mantenimiento/registros?tab=audit&action=MAIL_FILTER_RUN_MANUAL&page=1&size=10',
    );
    const request = httpMock.expectOne(
      (req) =>
        req.url === '/api/v1/audit-logs' &&
        req.params.get('action') === 'MAIL_FILTER_RUN_MANUAL' &&
        req.params.get('page') === '1' &&
        req.params.get('size') === '10',
    );
    expect(request.request.method).toBe('GET');
    request.flush(AUDIT_PAGE);
    harness.detectChanges();
    await harness.fixture.whenStable();

    const tabs = tabDebug(harness.fixture.debugElement).componentInstance as MatTabGroup;
    expect(tabs.selectedIndex).toBe(1);
    const table = element.querySelector('table');
    expect(table?.getAttribute('aria-label')).toBe('Audit log list');
    const headers = Array.from(table?.querySelectorAll('th') ?? []).map((th) =>
      th.textContent?.trim(),
    );
    expect(headers).toEqual(['Date and time', 'Actor', 'Action', 'Entity', 'Entity ID', 'Actions']);

    const rows = Array.from(table?.querySelectorAll('tbody tr') ?? []);
    expect(rows).toHaveLength(2);
    expect(rows[0]?.textContent).toContain(formattedDate(OCCURRED_AT));
    expect(rows[0]?.textContent).toContain('7');
    expect(rows[0]?.textContent).toContain('Download a mail attachment on demand');
    expect(rows[0]?.textContent).toContain('Mail attachment');
    expect(rows[0]?.textContent).toContain('3');
    expect(rows[1]?.querySelector('.app-logs-page__unknown-action')?.textContent?.trim()).toBe(
      'FUTURE_ACTION',
    );
    expect(rows[1]?.textContent).toContain('FUTURE_ENTITY');
    expect(rows[1]?.querySelectorAll('td')[1]?.textContent?.trim()).toBe('—');
    expect(rows[1]?.querySelectorAll('td')[4]?.textContent?.trim()).toBe('—');

    const buttons = Array.from(table?.querySelectorAll('button') ?? []);
    expect(buttons).toHaveLength(2);
    expect(buttons[0]?.getAttribute('aria-label')).toBe(
      'View details of action Download a mail attachment on demand',
    );
    expect(buttons[1]?.getAttribute('aria-label')).toBe('View details of action FUTURE_ACTION');

    const paginator = paginatorOf(harness.fixture.debugElement);
    expect(paginator.length).toBe(12);
    expect(paginator.pageIndex).toBe(1);
    expect(paginator.pageSize).toBe(10);

    buttons[0]?.click();
    expect(dialog.open).toHaveBeenCalledWith(AuditDetailDialogComponent, {
      data: AUDIT_PAGE.content?.[0],
      width: 'min(48rem, 95vw)',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
  });

  it('renders audit cards on mobile and opens the detail for the selected entry', async () => {
    viewport.setDesktop(false);
    const { harness, element } = await open('/mantenimiento/registros?tab=audit');
    httpMock.expectOne('/api/v1/audit-logs?page=0&size=20').flush(AUDIT_PAGE);
    harness.detectChanges();

    expect(element.querySelector('table')).toBeNull();
    const list = element.querySelector('ul');
    expect(list?.getAttribute('aria-label')).toBe('Audit logs');
    const cards = Array.from(list?.querySelectorAll('li') ?? []);
    expect(cards).toHaveLength(2);
    expect(cards[0]?.textContent).toContain('Download a mail attachment on demand');
    expect(cards[0]?.textContent).toContain('Mail attachment');
    expect(cards[1]?.querySelector('.app-logs-page__unknown-action')?.textContent?.trim()).toBe(
      'FUTURE_ACTION',
    );
    const detailButtons = Array.from(list?.querySelectorAll('button') ?? []);
    expect(detailButtons).toHaveLength(2);
    detailButtons[1]?.click();
    expect(dialog.open).toHaveBeenCalledWith(AuditDetailDialogComponent, {
      data: AUDIT_PAGE.content?.[1],
      width: 'min(48rem, 95vw)',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
  });

  it('writes applied and cleared filters to the URL and requests the canonical query', async () => {
    const { harness, element } = await open();
    httpMock.expectOne('/api/v1/access-logs?page=0&size=20').flush(ACCESS_PAGE);
    harness.detectChanges();

    const router = TestBed.inject(Router);
    const filters = filtersDebug(harness.fixture.debugElement).componentInstance;
    const applied: LogsFilters = {
      userId: 5,
      type: 'LOGIN_DENIED_DOMAIN',
      action: null,
      from: FROM,
      to: TO,
    };
    await navigateWhile(harness, () => filters.applyFilters.emit(applied));

    const params = router.parseUrl(router.url).queryParamMap;
    expect(params.get('userId')).toBe('5');
    expect(params.get('type')).toBe('LOGIN_DENIED_DOMAIN');
    expect(params.get('from')).toBe(FROM);
    expect(params.get('to')).toBe(TO);
    expect(params.get('page')).toBeNull();
    expect(params.get('size')).toBeNull();
    expect(params.get('tab')).toBeNull();
    const filtered = httpMock.expectOne((req) => req.url === '/api/v1/access-logs');
    expect(filtered.request.params.get('userId')).toBe('5');
    expect(filtered.request.params.get('type')).toBe('LOGIN_DENIED_DOMAIN');
    expect(filtered.request.params.get('from')).toBe(FROM);
    expect(filtered.request.params.get('to')).toBe(TO);
    expect(filtered.request.params.get('page')).toBe('0');
    expect(filtered.request.params.get('size')).toBe('20');
    filtered.flush(ACCESS_PAGE);
    harness.detectChanges();

    await navigateWhile(harness, () => filters.clearFilters.emit());
    expect(router.url).toBe('/mantenimiento/registros');
    expect(router.parseUrl(router.url).queryParamMap.keys).toEqual([]);
    const cleared = httpMock.expectOne('/api/v1/access-logs?page=0&size=20');
    cleared.flush({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
    harness.detectChanges();
    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no access events to display.',
    );
  });

  it('updates page and size in the URL with server pagination and resets page on size change', async () => {
    const { harness } = await open();
    httpMock.expectOne('/api/v1/access-logs?page=0&size=20').flush(ACCESS_PAGE);
    harness.detectChanges();
    const router = TestBed.inject(Router);

    const paginator = paginatorOf(harness.fixture.debugElement);
    await navigateWhile(harness, () =>
      paginator.page.emit({ pageIndex: 1, pageSize: 20, length: 25 }),
    );
    expect(router.parseUrl(router.url).queryParamMap.get('page')).toBe('1');
    expect(router.parseUrl(router.url).queryParamMap.get('size')).toBeNull();
    const secondPage = httpMock.expectOne('/api/v1/access-logs?page=1&size=20');
    secondPage.flush(ACCESS_PAGE);
    harness.detectChanges();

    const currentPaginator = paginatorOf(harness.fixture.debugElement);
    await navigateWhile(harness, () =>
      currentPaginator.page.emit({ pageIndex: 1, pageSize: 50, length: 25 }),
    );
    expect(router.parseUrl(router.url).queryParamMap.get('page')).toBeNull();
    expect(router.parseUrl(router.url).queryParamMap.get('size')).toBe('50');
    const resized = httpMock.expectOne('/api/v1/access-logs?page=0&size=50');
    resized.flush(ACCESS_PAGE);
    harness.detectChanges();
    expect(paginatorOf(harness.fixture.debugElement).pageSize).toBe(50);
  });

  it('switches tabs preserving common filters, discarding specific filters and resetting page', async () => {
    const { harness, element } = await open(
      '/mantenimiento/registros?userId=5&type=LOGIN_OK&page=2&size=10',
    );
    httpMock
      .expectOne('/api/v1/access-logs?userId=5&type=LOGIN_OK&page=2&size=10')
      .flush(ACCESS_PAGE);
    harness.detectChanges();
    const router = TestBed.inject(Router);

    const tabsDebug = tabDebug(harness.fixture.debugElement);
    await navigateWhile(harness, () => tabsDebug.triggerEventHandler('selectedIndexChange', 1));

    const params = router.parseUrl(router.url).queryParamMap;
    expect(params.get('tab')).toBe('audit');
    expect(params.get('userId')).toBe('5');
    expect(params.get('size')).toBe('10');
    expect(params.get('type')).toBeNull();
    expect(params.get('action')).toBeNull();
    expect(params.get('page')).toBeNull();
    const auditRequest = httpMock.expectOne((req) => req.url === '/api/v1/audit-logs');
    expect(auditRequest.request.params.get('userId')).toBe('5');
    expect(auditRequest.request.params.get('page')).toBe('0');
    expect(auditRequest.request.params.get('size')).toBe('10');
    auditRequest.flush(AUDIT_PAGE);
    harness.detectChanges();
    expect(element.querySelector('table')?.getAttribute('aria-label')).toBe('Audit log list');

    tabsDebug.triggerEventHandler('selectedIndexChange', 1);
    await settle(harness);
    httpMock.expectNone((req) => req.url === '/api/v1/audit-logs');
    expect(router.parseUrl(router.url).queryParamMap.get('tab')).toBe('audit');

    await navigateWhile(harness, () => tabsDebug.triggerEventHandler('selectedIndexChange', 0));
    expect(router.parseUrl(router.url).queryParamMap.get('tab')).toBeNull();
    expect(router.parseUrl(router.url).queryParamMap.get('userId')).toBe('5');
    const backToAccess = httpMock.expectOne((req) => req.url === '/api/v1/access-logs');
    expect(backToAccess.request.params.get('type')).toBeNull();
    backToAccess.flush(ACCESS_PAGE);
    harness.detectChanges();
  });

  it('restores tab, filters and pagination from an external URL change', async () => {
    const { harness, element } = await open();
    httpMock.expectOne('/api/v1/access-logs?page=0&size=20').flush(ACCESS_PAGE);
    harness.detectChanges();
    const router = TestBed.inject(Router);

    const navigation = firstValueFrom(
      router.events.pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      ),
    );
    await harness.navigateByUrl(
      '/mantenimiento/registros?tab=audit&action=USER_UPDATED&page=3&size=50',
    );
    await navigation;
    await settle(harness);

    const request = httpMock.expectOne((req) => req.url === '/api/v1/audit-logs');
    expect(request.request.params.get('action')).toBe('USER_UPDATED');
    expect(request.request.params.get('page')).toBe('3');
    expect(request.request.params.get('size')).toBe('50');
    request.flush(AUDIT_PAGE);
    await settle(harness);
    await harness.fixture.whenStable();

    const tabs = tabDebug(harness.fixture.debugElement).componentInstance as MatTabGroup;
    expect(tabs.selectedIndex).toBe(1);
    expect(element.querySelector('table')?.getAttribute('aria-label')).toBe('Audit log list');
    const paginator = paginatorOf(harness.fixture.debugElement);
    expect(paginator.pageIndex).toBe(3);
    expect(paginator.pageSize).toBe(50);
  });

  it('discards stale successful responses that arrive after a newer request', async () => {
    const { harness, element } = await open();
    const first = httpMock.expectOne('/api/v1/access-logs?page=0&size=20');

    const filters = filtersDebug(harness.fixture.debugElement).componentInstance;
    await navigateWhile(harness, () =>
      filters.applyFilters.emit({
        userId: 5,
        type: null,
        action: null,
        from: null,
        to: null,
      }),
    );
    const second = httpMock.expectOne('/api/v1/access-logs?userId=5&page=0&size=20');
    second.flush({
      content: [
        {
          id: 99,
          email: 'new@example.com',
          type: 'LOGIN_OK',
          occurredAt: OCCURRED_AT,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    harness.detectChanges();

    first.flush(ACCESS_PAGE);
    harness.detectChanges();

    expect(element.querySelector('table')?.textContent).toContain('new@example.com');
    expect(element.querySelector('table')?.textContent).not.toContain('ada@example.com');
    expect(paginatorOf(harness.fixture.debugElement).length).toBe(1);
    expect(element.querySelector('app-loading-state')).toBeNull();
    expect(element.querySelector('app-error-state')).toBeNull();
  });

  it('discards stale errors so they do not replace the newest result', async () => {
    const { harness, element } = await open();
    const first = httpMock.expectOne('/api/v1/access-logs?page=0&size=20');

    const filters = filtersDebug(harness.fixture.debugElement).componentInstance;
    await navigateWhile(harness, () =>
      filters.applyFilters.emit({
        userId: 5,
        type: null,
        action: null,
        from: null,
        to: null,
      }),
    );
    const second = httpMock.expectOne('/api/v1/access-logs?userId=5&page=0&size=20');
    second.flush({
      content: [
        {
          id: 99,
          email: 'new@example.com',
          type: 'LOGIN_OK',
          occurredAt: OCCURRED_AT,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
    });
    harness.detectChanges();

    first.flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    harness.detectChanges();

    expect(element.querySelector('table')?.textContent).toContain('new@example.com');
    expect(element.querySelector('app-error-state')).toBeNull();
  });

  it('shows error state with retry and then empty states for access and audit', async () => {
    const { harness, element } = await open();
    httpMock
      .expectOne('/api/v1/access-logs?page=0&size=20')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    harness.detectChanges();

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The access events could not be loaded.',
    );
    expect(element.querySelector('table')).toBeNull();
    const retry = element.querySelector<HTMLButtonElement>('app-error-state button');
    retry?.click();
    httpMock
      .expectOne('/api/v1/access-logs?page=0&size=20')
      .flush({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
    harness.detectChanges();
    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no access events to display.',
    );
    expect(element.querySelector('mat-paginator')).toBeNull();

    const router = TestBed.inject(Router);
    const navigation = firstValueFrom(
      router.events.pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      ),
    );
    await harness.navigateByUrl('/mantenimiento/registros?tab=audit');
    await navigation;
    await settle(harness);
    httpMock
      .expectOne('/api/v1/audit-logs?page=0&size=20')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    await settle(harness);
    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The audit logs could not be loaded.',
    );
    element.querySelector<HTMLButtonElement>('app-error-state button')?.click();
    httpMock
      .expectOne('/api/v1/audit-logs?page=0&size=20')
      .flush({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
    await settle(harness);
    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no audit logs to display.',
    );
  });

  it('remains read-only and only issues GET requests for list, tabs and detail', async () => {
    const { harness } = await open();
    const accessRequest = httpMock.expectOne('/api/v1/access-logs?page=0&size=20');
    expect(accessRequest.request.method).toBe('GET');
    accessRequest.flush(ACCESS_PAGE);
    harness.detectChanges();

    const filters = filtersDebug(harness.fixture.debugElement).componentInstance;
    await navigateWhile(harness, () =>
      filters.applyFilters.emit({
        userId: 5,
        type: null,
        action: null,
        from: null,
        to: null,
      }),
    );
    const filtered = httpMock.expectOne((req) => req.url === '/api/v1/access-logs');
    expect(filtered.request.method).toBe('GET');
    filtered.flush(ACCESS_PAGE);
    harness.detectChanges();

    const tabsDebug = tabDebug(harness.fixture.debugElement);
    await navigateWhile(harness, () => tabsDebug.triggerEventHandler('selectedIndexChange', 1));
    const auditRequest = httpMock.expectOne((req) => req.url === '/api/v1/audit-logs');
    expect(auditRequest.request.method).toBe('GET');
    auditRequest.flush(AUDIT_PAGE);
    harness.detectChanges();

    const detailButton = (harness.routeNativeElement as HTMLElement).querySelector(
      'tbody button',
    ) as HTMLButtonElement | null;
    detailButton?.click();
    expect(dialog.open).toHaveBeenCalledTimes(1);
    expect(httpMock.match((req) => req.method !== 'GET')).toEqual([]);
  });
});
