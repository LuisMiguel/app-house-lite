import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { provideRouter } from '@angular/router';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { InvoiceDetailResponse } from '../../core/api/generated/models/invoice-detail-response';
import type { InvoiceLineResponse } from '../../core/api/generated/models/invoice-line-response';
import { SessionService } from '../../core/auth-session/session.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import { SKIP_ERROR_INTERCEPTOR } from '../../core/errors/error-context';
import { errorInterceptor } from '../../core/errors/error.interceptor';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { InvoiceDetailPageComponent } from './invoice-detail-page.component';

function line(overrides: Partial<InvoiceLineResponse> = {}): InvoiceLineResponse {
  return {
    id: 1,
    lineType: 'POWER_PEAK',
    concept: 'Potencia punta',
    quantity: 3.45,
    unit: 'kW',
    unitPrice: 2.5,
    discountPercent: 0,
    amount: 8.63,
    periodEndDate: '2025-12-31',
    sortOrder: 0,
    ...overrides,
  };
}

function detail(overrides: Partial<InvoiceDetailResponse> = {}): InvoiceDetailResponse {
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
    holderName: 'Ana Pérez',
    supplyAddress: 'Calle Mayor 1, Madrid',
    contractedPlan: 'Plan 2.0TD',
    contractNumber: 'C-123',
    peakPowerKw: 3.45,
    valleyPowerKw: 2.3,
    billedDays: 31,
    expectedPaymentDate: '2026-02-05',
    energyAmount: 80,
    energyDiscountAmount: -5,
    regulatedChargesAmount: 10,
    servicesOtherAmount: 1.5,
    vatAmount: 20,
    ownerGroupId: 3,
    createdAt: '2026-01-15T10:00:00Z',
    lines: [line()],
    ...overrides,
  };
}

function formattedDate(value: string): string {
  return new Intl.DateTimeFormat('es-ES', { dateStyle: 'medium' }).format(new Date(value));
}

function formattedDateTime(value: string): string {
  return new Intl.DateTimeFormat('es-ES', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value));
}

function formattedMoney(amount: number, currency: string): string {
  return new Intl.NumberFormat('es-ES', { style: 'currency', currency }).format(amount);
}

function formattedNumber(value: number, options?: Intl.NumberFormatOptions): string {
  return new Intl.NumberFormat('es-ES', options).format(value);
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

describe('InvoiceDetailPageComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [InvoiceDetailPageComponent],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'mantenimiento/facturas/:id', component: InvoiceDetailPageComponent },
        ]),
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: SessionService, useValue: { handleUnauthorized: vi.fn() } },
        { provide: CsrfTokenService, useValue: { getToken: () => 'csrf-token' } },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  function create(id: string): {
    fixture: ComponentFixture<InvoiceDetailPageComponent>;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(InvoiceDetailPageComponent);
    fixture.componentRef.setInput('id', id);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  it('shows loading, then renders the full header and grouped line breakdown', () => {
    const { fixture, element } = create('7');
    expect(element.querySelector('app-loading-state')?.textContent).toContain(
      'Loading invoice…',
    );

    httpMock.expectOne('/api/v1/invoices/7').flush(detail());
    fixture.detectChanges();

    expect(element.querySelector('app-loading-state')).toBeNull();
    expect(element.textContent).toContain('Invoice details');
    expect(element.textContent).toContain('2026-0001');
    expect(element.textContent).toContain('Iberdrola');
    expect(element.textContent).toContain('Electricity');
    expect(element.textContent).toContain(formattedDate('2026-01-15'));
    expect(element.textContent).toContain(formattedDate('2026-02-05'));
    expect(element.textContent).toContain(formattedDate('2025-12-01'));
    expect(element.textContent).toContain(formattedDate('2025-12-31'));
    expect(element.textContent).toContain('31');
    expect(element.textContent).toContain('Ana Pérez');
    expect(element.textContent).toContain('Calle Mayor 1, Madrid');
    expect(element.textContent).toContain('Plan 2.0TD');
    expect(element.textContent).toContain('C-123');
    expect(element.textContent).toContain(`${formattedNumber(3.45, { maximumFractionDigits: 3 })} kW`);
    expect(element.textContent).toContain(`${formattedNumber(2.3, { maximumFractionDigits: 3 })} kW`);
    expect(element.textContent).toContain(formattedMoney(80, 'EUR'));
    expect(element.textContent).toContain(formattedMoney(-5, 'EUR'));
    expect(element.textContent).toContain(formattedMoney(10, 'EUR'));
    expect(element.textContent).toContain(formattedMoney(1.5, 'EUR'));
    expect(element.textContent).toContain(formattedMoney(20, 'EUR'));
    expect(element.textContent).toContain(formattedMoney(123.45, 'EUR'));
    expect(element.textContent).toContain(formattedDateTime('2026-01-15T10:00:00Z'));

    const backLink = element.querySelector('a[href]');
    expect(backLink?.getAttribute('href')).toBe('/mantenimiento/facturas');
    expect(backLink?.getAttribute('aria-label')).toBe('Back to the invoices list');

    const headers = Array.from(element.querySelectorAll('h2')).map((heading) =>
      heading.textContent?.trim(),
    );
    expect(headers).toEqual(['Invoice header', 'Line breakdown']);
    expect(element.querySelector('h3')?.textContent?.trim()).toBe('Power');

    const row = element.querySelector('tr[mat-row]');
    expect(row?.textContent).toContain('Potencia punta');
    expect(row?.textContent).toContain('Peak power');
    expect(row?.textContent).toContain(formattedNumber(3.45, { maximumFractionDigits: 3 }));
    expect(row?.textContent).toContain('kW');
    expect(row?.textContent).toContain(formattedNumber(2.5, { maximumFractionDigits: 6 }));
    expect(row?.textContent).toContain('0%');
    expect(row?.textContent).toContain(formattedDate('2025-12-31'));
    expect(row?.textContent).toContain(formattedMoney(8.63, 'EUR'));
  });

  it('groups lines into power, energy, services, totals and other sections', () => {
    const { fixture, element } = create('7');
    httpMock.expectOne('/api/v1/invoices/7').flush(
      detail({
        lines: [
          line({ id: 1, lineType: 'SUBTOTAL', concept: 'Subtotal', sortOrder: 3 }),
          line({ id: 2, lineType: 'POWER_PEAK', concept: 'Potencia', sortOrder: 0 }),
          line({ id: 3, lineType: 'UNKNOWN_TYPE', concept: '', sortOrder: 5 }),
          line({ id: 4, lineType: 'ENERGY_CONSUMPTION', concept: 'Energía', sortOrder: 1 }),
          line({ id: 5, lineType: 'SERVICES_TOTAL', concept: 'Servicios', sortOrder: 2 }),
          line({ id: 6, lineType: 'VAT', concept: 'IVA', sortOrder: 4 }),
        ],
      }),
    );
    fixture.detectChanges();

    const groups = Array.from(element.querySelectorAll('h3')).map((heading) =>
      heading.textContent?.trim(),
    );
    expect(groups).toEqual(['Power', 'Energy', 'Services', 'Totals', 'Other']);

    const tables = element.querySelectorAll('table[mat-table]');
    expect(tables).toHaveLength(5);
    expect(tables[0]?.querySelector('tr[mat-row]')?.textContent).toContain('Potencia');
    expect(tables[4]?.querySelector('tr[mat-row]')?.textContent).toContain('Other concept');
    expect(tables[4]?.querySelector('tr[mat-row]')?.textContent).toContain('—');
  });

  it('renders fallbacks for lines with missing optional values', () => {
    const { fixture, element } = create('7');
    httpMock.expectOne('/api/v1/invoices/7').flush(
      detail({
        lines: [
          line({
            id: 1,
            concept: '',
            unit: undefined,
            quantity: undefined,
            unitPrice: undefined,
            discountPercent: undefined,
            periodEndDate: undefined,
            amount: undefined,
          }),
        ],
      }),
    );
    fixture.detectChanges();

    const row = element.querySelector('tr[mat-row]');
    expect(row?.textContent).toContain('—');
    expect(row?.querySelectorAll('td')).toHaveLength(8);
    expect(
      Array.from(row?.querySelectorAll('td') ?? []).filter(
        (cell) => cell.textContent?.trim() === '—',
      ),
    ).toHaveLength(7);
  });

  it('shows an empty state when the invoice has no lines', () => {
    const { fixture, element } = create('7');
    httpMock.expectOne('/api/v1/invoices/7').flush(detail({ lines: [] }));
    fixture.detectChanges();

    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'This invoice has no detail lines.',
    );
  });

  it('renders fallbacks for missing header fields and unknown supplier and type', () => {
    const { fixture, element } = create('7');
    httpMock.expectOne('/api/v1/invoices/7').flush(
      detail({
        supplierCode: 'OTHER',
        invoiceType: 'OTHER',
        billingPeriodStart: undefined,
        billingPeriodEnd: undefined,
        billedDays: undefined,
        holderName: undefined,
        supplyAddress: undefined,
        contractedPlan: undefined,
        contractNumber: undefined,
        peakPowerKw: undefined,
        valleyPowerKw: undefined,
        energyAmount: undefined,
        energyDiscountAmount: undefined,
        regulatedChargesAmount: undefined,
        servicesOtherAmount: undefined,
        vatAmount: undefined,
        totalAmount: undefined,
        currency: undefined,
        issueDate: undefined,
        expectedPaymentDate: undefined,
        createdAt: undefined,
        ownerGroupId: undefined,
        lines: [],
      }),
    );
    fixture.detectChanges();

    expect(element.textContent).toContain('Unknown supplier');
    expect(element.textContent).toContain('Unknown type');
    expect(
      Array.from(element.querySelectorAll('.app-invoice-detail-page__field dd')).filter(
        (value) => value.textContent?.trim() === '—',
      ).length,
    ).toBeGreaterThan(10);
  });

  it('shows the not found state with a back link on 404 without leaking the error body', () => {
    const { fixture, element } = create('7');
    const request = httpMock.expectOne('/api/v1/invoices/7');
    expect(request.request.context.get(SKIP_ERROR_INTERCEPTOR)).toBe(true);
    request.flush(
      { code: 'RESOURCE_NOT_FOUND', message: 'sensitive internal detail' },
      { status: 404, statusText: 'Not Found' },
    );
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')).toBeNull();
    expect(element.textContent).toContain('Invoice not found');
    expect(element.textContent).toContain(
      'The invoice does not exist or is not available to your group.',
    );
    expect(element.textContent).not.toContain('sensitive internal detail');
    const links = Array.from(element.querySelectorAll('a[href]'));
    expect(links.map((link) => link.getAttribute('href'))).toEqual([
      '/mantenimiento/facturas',
      '/mantenimiento/facturas',
    ]);
  });

  it('shows an error state with retry for non-404 failures', () => {
    const { fixture, element } = create('7');
    httpMock
      .expectOne('/api/v1/invoices/7')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The invoice could not be loaded.',
    );
    buttonWithText(element, 'Retry').click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/invoices/7').flush(detail());
    fixture.detectChanges();
    expect(element.querySelector('app-error-state')).toBeNull();
    expect(element.textContent).toContain('2026-0001');
  });

  it('shows the not found state for invalid route ids without requesting the API', () => {
    for (const id of ['abc', '0', '-1', '1.5', '999999999999999999999']) {
      const fixture = TestBed.createComponent(InvoiceDetailPageComponent);
      fixture.componentRef.setInput('id', id);
      fixture.detectChanges();
      const element = fixture.nativeElement as HTMLElement;
      expect(element.textContent).toContain('Invoice not found');
      httpMock.expectNone((request) => request.url.startsWith('/api/v1/invoices/'));
    }
  });

  it('shows the not found state when the API returns an unusable payload', () => {
    const { fixture, element } = create('7');
    httpMock.expectOne('/api/v1/invoices/7').flush({ invoiceNumber: 'No id' });
    fixture.detectChanges();

    expect(element.textContent).toContain('Invoice not found');
  });
});
