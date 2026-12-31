import { HttpContext, HttpContextToken, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { InvoiceDetailResponse } from '../../core/api/generated/models/invoice-detail-response';
import type { InvoicePageResponse } from '../../core/api/generated/models/invoice-page-response';
import { InvoicesApiService } from './invoices-api.service';

const CONTEXT_TOKEN = new HttpContextToken<string>(() => 'default');

const PAGE: InvoicePageResponse = {
  content: [
    {
      id: 7,
      supplierCode: 'IBERDROLA',
      invoiceType: 'ELECTRICITY',
      invoiceNumber: '2026-0001',
      documentNumber: 'DOC-2026',
      issueDate: '2026-01-15',
      billingPeriodStart: '2025-12-01',
      billingPeriodEnd: '2025-12-31',
      totalAmount: 123.45,
      paymentTotalAmount: 130.5,
      currency: 'EUR',
    },
  ],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

const DETAIL: InvoiceDetailResponse = {
  ...PAGE.content?.[0],
  holderName: 'Ana',
  lines: [],
};

describe('InvoicesApiService', () => {
  let service: InvoicesApiService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
      ],
    });
    service = TestBed.inject(InvoicesApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('lists invoices with only page and size when filters are empty', () => {
    let received: InvoicePageResponse | undefined;
    service
      .list({
        page: 0,
        size: 20,
        supplier: null,
        invoiceNumber: '   ',
        documentNumber: '  ',
        from: '',
        to: undefined,
      })
      .subscribe((page) => {
        received = page;
      });

    const request = httpMock.expectOne('/api/v1/invoices?page=0&size=20');
    expect(request.request.method).toBe('GET');
    request.flush(PAGE);
    expect(received).toEqual(PAGE);
  });

  it('sends trimmed filters and forwards the HTTP context', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'request');
    service
      .list(
        {
          page: 2,
          size: 50,
          supplier: ' AQUALIA ',
          invoiceNumber: ' 2026-0001 ',
          documentNumber: ' DOC-2026 ',
          from: ' 2026-01-01 ',
          to: ' 2026-01-31 ',
        },
        context,
      )
      .subscribe();

    const request = httpMock.expectOne(
      '/api/v1/invoices?page=2&size=50&supplier=AQUALIA&invoiceNumber=2026-0001&documentNumber=DOC-2026&from=2026-01-01&to=2026-01-31',
    );
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('request');
    request.flush(PAGE);
  });

  it('gets an invoice detail by id and forwards the HTTP context', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'detail');
    let received: InvoiceDetailResponse | undefined;
    service.get(7, context).subscribe((detail) => {
      received = detail;
    });

    const request = httpMock.expectOne('/api/v1/invoices/7');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('detail');
    request.flush(DETAIL);
    expect(received).toEqual(DETAIL);
  });

  it('propagates HTTP errors', () => {
    let status: number | undefined;
    service.get(99).subscribe({
      error: (error: { status?: number }) => {
        status = error.status;
      },
    });

    httpMock
      .expectOne('/api/v1/invoices/99')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    expect(status).toBe(404);
  });
});
