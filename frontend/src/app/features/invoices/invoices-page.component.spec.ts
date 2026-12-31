import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { type FormControl, type FormGroup } from '@angular/forms';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatPaginator, type PageEvent } from '@angular/material/paginator';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { InvoicePageResponse } from '../../core/api/generated/models/invoice-page-response';
import type { InvoiceSummaryResponse } from '../../core/api/generated/models/invoice-summary-response';
import { SessionService } from '../../core/auth-session/session.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import { errorInterceptor } from '../../core/errors/error.interceptor';
import { ViewportService } from '../../core/layout/viewport.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { InvoicesPageComponent } from './invoices-page.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

type InvoicesForm = FormGroup<{
  supplier: FormControl<string | null>;
  invoiceNumber: FormControl<string>;
  documentNumber: FormControl<string>;
  from: FormControl<string>;
  to: FormControl<string>;
}>;

function invoiceResponse(overrides: Partial<InvoiceSummaryResponse> = {}): InvoiceSummaryResponse {
  return {
    id: 7,
    supplierCode: 'IBERDROLA',
    invoiceType: 'ELECTRICITY',
    invoiceNumber: '2026-0001',
    issueDate: '2026-01-15',
    billingPeriodStart: '2025-12-01',
    billingPeriodEnd: '2025-12-31',
    totalAmount: 123.45,
    currency: 'EUR',
    ...overrides,
  };
}

function pageResponse(overrides: Partial<InvoicePageResponse> = {}): InvoicePageResponse {
  return {
    content: [invoiceResponse()],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    ...overrides,
  };
}

function formattedDate(value: string): string {
  return new Intl.DateTimeFormat('es-ES', { dateStyle: 'medium' }).format(new Date(value));
}

function formattedMoney(amount: number, currency: string): string {
  return new Intl.NumberFormat('es-ES', { style: 'currency', currency }).format(amount);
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

describe('InvoicesPageComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;

  beforeEach(() => {
    viewport = new ViewportStub();
    TestBed.configureTestingModule({
      imports: [InvoicesPageComponent],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter([{ path: 'mantenimiento/facturas', component: InvoicesPageComponent }]),
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: ViewportService, useValue: viewport },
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

  function create(): { fixture: ComponentFixture<InvoicesPageComponent>; element: HTMLElement } {
    const fixture = TestBed.createComponent(InvoicesPageComponent);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  function formOf(fixture: ComponentFixture<InvoicesPageComponent>): InvoicesForm {
    return (fixture.componentInstance as unknown as { form: InvoicesForm }).form;
  }

  function flushInitial(
    fixture: ComponentFixture<InvoicesPageComponent>,
    page: InvoicePageResponse = pageResponse(),
  ): void {
    httpMock.expectOne('/api/v1/invoices?page=0&size=20').flush(page);
    fixture.detectChanges();
  }

  it('loads invoices and renders the desktop table with accessible detail links', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      pageResponse({
        content: [
          invoiceResponse(),
          invoiceResponse({
            id: 8,
            invoiceNumber: '',
            supplierCode: 'OTHER',
            issueDate: undefined,
            billingPeriodStart: undefined,
            billingPeriodEnd: undefined,
            totalAmount: undefined,
            currency: undefined,
          }),
        ],
        totalElements: 2,
      }),
    );

    const table = element.querySelector('table[mat-table]');
    expect(table).not.toBeNull();
    expect(table?.getAttribute('aria-label')).toBe('Invoices list');
    const headers = Array.from(table?.querySelectorAll('th') ?? []).map((th) =>
      th.textContent?.trim(),
    );
    expect(headers).toEqual([
      'Document / Invoice number',
      'Supplier',
      'Invoice type',
      'Issue date',
      'Billing period',
      'Total amount',
      'Total to pay',
      'Actions',
    ]);

    const rows = Array.from(table?.querySelectorAll('tr[mat-row]') ?? []);
    expect(rows).toHaveLength(2);
    expect(rows[0]?.textContent).toContain('2026-0001');
    expect(rows[0]?.textContent).toContain('Iberdrola');
    expect(rows[0]?.textContent).toContain(formattedDate('2026-01-15'));
    expect(rows[0]?.textContent).toContain(formattedDate('2025-12-01'));
    expect(rows[0]?.textContent).toContain(formattedDate('2025-12-31'));
    expect(rows[0]?.textContent).toContain(formattedMoney(123.45, 'EUR'));

    expect(rows[1]?.textContent).toContain('#8');
    expect(rows[1]?.textContent).toContain('Unknown supplier');
    expect(rows[1]?.textContent).toContain('—');

    const links = Array.from(table?.querySelectorAll('a[href]') ?? []);
    expect(links.map((link) => link.getAttribute('href'))).toEqual([
      '/mantenimiento/facturas/7',
      '/mantenimiento/facturas/8',
    ]);
    expect(links[0]?.getAttribute('aria-label')).toBe('View details of invoice 2026-0001');
    expect(links[1]?.getAttribute('aria-label')).toBe('View details of invoice #8');
    expect(element.querySelector('.app-invoices-page__paginator')).not.toBeNull();
  });

  it('renders cards instead of a table on mobile', () => {
    viewport.setDesktop(false);
    const { fixture, element } = create();
    flushInitial(fixture);

    expect(element.querySelector('table[mat-table]')).toBeNull();
    const list = element.querySelector('ul.app-invoices-page__cards');
    expect(list?.getAttribute('aria-label')).toBe('Invoices');
    const cards = element.querySelectorAll('.app-invoices-page__card');
    expect(cards).toHaveLength(1);
    expect(cards[0]?.textContent).toContain('2026-0001');
    expect(cards[0]?.textContent).toContain('Iberdrola');
    expect(cards[0]?.textContent).toContain(formattedMoney(123.45, 'EUR'));
    const link = cards[0]?.querySelector('a[href]');
    expect(link?.getAttribute('href')).toBe('/mantenimiento/facturas/7');
    expect(link?.getAttribute('aria-label')).toBe('View details of invoice 2026-0001');
  });

  it('lists Aqualia water and waste invoices by document number, type and payment total', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      pageResponse({
        content: [
          invoiceResponse({
            id: 10,
            supplierCode: 'AQUALIA',
            invoiceType: 'WATER',
            invoiceNumber: 'AGUA-1',
            documentNumber: 'DOC-001',
            totalAmount: 40,
            paymentTotalAmount: 55.5,
          }),
          invoiceResponse({
            id: 11,
            supplierCode: 'AQUALIA',
            invoiceType: 'WASTE',
            invoiceNumber: 'BASURA-1',
            documentNumber: 'DOC-001',
            totalAmount: 15.5,
            paymentTotalAmount: 55.5,
          }),
        ],
        totalElements: 2,
      }),
    );

    const rows = Array.from(element.querySelectorAll('tr[mat-row]'));
    expect(rows).toHaveLength(2);
    expect(rows[0]?.textContent).toContain('DOC-001');
    expect(rows[0]?.textContent).not.toContain('AGUA-1');
    expect(rows[0]?.textContent).toContain('Aqualia');
    expect(rows[0]?.textContent).toContain('Water');
    expect(rows[0]?.textContent).toContain(formattedMoney(55.5, 'EUR'));
    expect(rows[1]?.textContent).toContain('DOC-001');
    expect(rows[1]?.textContent).toContain('Waste');
    const links = Array.from(element.querySelectorAll('a[href]'));
    expect(links[0]?.getAttribute('aria-label')).toBe('View details of invoice DOC-001');
    expect(links[0]?.getAttribute('href')).toBe('/mantenimiento/facturas/10');
  });

  it('shows loading state while the request is pending', () => {
    const { fixture, element } = create();
    expect(element.querySelector('app-loading-state')?.textContent).toContain('Loading invoices…');
    httpMock.expectOne('/api/v1/invoices?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();
    expect(element.querySelector('app-loading-state')).toBeNull();
  });

  it('applies filters with trimmed values, resets the page and sends the query', () => {
    const { fixture, element } = create();
    httpMock.expectOne('/api/v1/invoices?page=0&size=20').flush(
      pageResponse({
        content: [invoiceResponse()],
        totalElements: 30,
        totalPages: 2,
      }),
    );
    fixture.detectChanges();

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    paginator.page.emit({ pageIndex: 1, pageSize: 10, length: 30 } as PageEvent);
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/invoices?page=1&size=10')
      .flush(pageResponse({ page: 1, size: 10, totalElements: 30, totalPages: 3 }));
    fixture.detectChanges();

    const form = formOf(fixture);
    form.controls.supplier.setValue('AQUALIA');
    form.controls.invoiceNumber.setValue('  2026-0001  ');
    form.controls.documentNumber.setValue('  DOC-2026  ');
    form.controls.from.setValue('2026-01-01');
    form.controls.to.setValue('2026-01-31');
    buttonWithText(element, 'Apply').click();
    fixture.detectChanges();

    httpMock
      .expectOne(
        '/api/v1/invoices?page=0&size=10&supplier=AQUALIA&invoiceNumber=2026-0001&documentNumber=DOC-2026&from=2026-01-01&to=2026-01-31',
      )
      .flush(pageResponse({ content: [], totalElements: 0, totalPages: 0 }));
    fixture.detectChanges();
    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no invoices matching the selected filters.',
    );

    buttonWithText(element, 'Clear').click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/invoices?page=0&size=10')
      .flush(pageResponse({ content: [], totalElements: 0, totalPages: 0 }));
    fixture.detectChanges();
    expect(form.controls.supplier.value).toBeNull();
    expect(form.controls.invoiceNumber.value).toBe('');
    expect(form.controls.documentNumber.value).toBe('');
    expect(form.controls.from.value).toBe('');
    expect(form.controls.to.value).toBe('');
    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no invoices to display.',
    );
  });

  it('rejects invalid filters without issuing a request', () => {
    const { fixture, element } = create();
    flushInitial(fixture);
    const form = formOf(fixture);

    form.controls.invoiceNumber.setValue('x'.repeat(65));
    buttonWithText(element, 'Apply').click();
    fixture.detectChanges();
    expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'The invoice number cannot exceed 64 characters.',
    );
    httpMock.expectNone((request) => request.url.includes('/api/v1/invoices'));

    form.controls.invoiceNumber.setValue('');
    form.controls.documentNumber.setValue('x'.repeat(65));
    buttonWithText(element, 'Apply').click();
    fixture.detectChanges();
    expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'The document number cannot exceed 64 characters.',
    );
    httpMock.expectNone((request) => request.url.includes('/api/v1/invoices'));

    form.controls.documentNumber.setValue('');
    form.controls.from.setValue('2026-02-01');
    form.controls.to.setValue('2026-01-01');
    buttonWithText(element, 'Apply').click();
    fixture.detectChanges();
    expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'The start date cannot be later than the end date.',
    );
    httpMock.expectNone((request) => request.url.includes('/api/v1/invoices'));
  });

  it('shows an empty state without filters', () => {
    const { fixture, element } = create();
    flushInitial(fixture, pageResponse({ content: [], totalElements: 0, totalPages: 0 }));

    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no invoices to display.',
    );
  });

  it('shows an error state with retry when the list fails', () => {
    const { fixture, element } = create();
    httpMock
      .expectOne('/api/v1/invoices?page=0&size=20')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The invoices could not be loaded.',
    );
    buttonWithText(element, 'Retry').click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/invoices?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();
    expect(element.querySelector('table')?.textContent).toContain('2026-0001');
  });

  it('discards invalid rows and falls back to the returned row count', () => {
    const { fixture, element } = create();
    flushInitial(
      fixture,
      pageResponse({
        content: [
          invoiceResponse(),
          { invoiceNumber: 'No id' } as unknown as InvoiceSummaryResponse,
          null as unknown as InvoiceSummaryResponse,
        ],
        totalElements: undefined as unknown as number,
      }),
    );

    const rows = element.querySelectorAll('tr[mat-row]');
    expect(rows).toHaveLength(1);
    expect(rows[0]?.textContent).toContain('2026-0001');
  });
});
