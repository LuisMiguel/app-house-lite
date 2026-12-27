import { HttpContext, HttpContextToken, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { AccessLogPageResponse } from '../../core/api/generated/models/access-log-page-response';
import type { AuditLogPageResponse } from '../../core/api/generated/models/audit-log-page-response';
import { LogsApiService } from './logs-api.service';

const CONTEXT_TOKEN = new HttpContextToken<string>(() => 'default');
const FROM = '2026-01-15T10:00:00.000Z';
const TO = '2026-01-15T11:00:00.000Z';

const ACCESS_PAGE: AccessLogPageResponse = {
  content: [
    {
      id: 1,
      userId: 5,
      email: 'ada@example.com',
      type: 'LOGIN_OK',
      occurredAt: FROM,
      ip: '127.0.0.1',
      userAgent: 'Test agent',
    },
  ],
  page: 2,
  size: 50,
  totalElements: 101,
  totalPages: 3,
};

const AUDIT_PAGE: AuditLogPageResponse = {
  content: [
    {
      id: 10,
      actorId: 7,
      action: 'MAIL_FILTER_RUN_MANUAL',
      entityType: 'MAIL_FILTER',
      entityId: 3,
      groupId: 1,
      occurredAt: FROM,
      previousValue: {},
      newValue: { runId: 9 },
    },
  ],
  page: 1,
  size: 10,
  totalElements: 11,
  totalPages: 2,
};

describe('LogsApiService', () => {
  let service: LogsApiService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
      ],
    });
    service = TestBed.inject(LogsApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('requests access logs with GET, filters, pagination and HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'access');
    let result: AccessLogPageResponse | undefined;

    service
      .access({ userId: 5, type: 'LOGIN_OK', from: FROM, to: TO, page: 2, size: 50 }, context)
      .subscribe((page) => (result = page));

    const url =
      `/api/v1/access-logs?userId=5&type=LOGIN_OK` +
      `&from=${encodeURIComponent(FROM)}&to=${encodeURIComponent(TO)}&page=2&size=50`;
    const request = httpMock.expectOne(url);
    expect(request.request.method).toBe('GET');
    expect(request.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('access');
    request.flush(ACCESS_PAGE);

    expect(result).toEqual(ACCESS_PAGE);
  });

  it('omits null access filters and still sends pagination', () => {
    service
      .access({ userId: null, type: null, from: null, to: null, page: 0, size: 20 })
      .subscribe();

    const request = httpMock.expectOne('/api/v1/access-logs?page=0&size=20');
    expect(request.request.method).toBe('GET');
    expect(request.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    request.flush(ACCESS_PAGE);
  });

  it('requests audit logs with GET, filters, pagination and HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'audit');
    let result: AuditLogPageResponse | undefined;

    service
      .audit(
        { userId: 7, action: 'MAIL_FILTER_RUN_MANUAL', from: FROM, to: TO, page: 1, size: 10 },
        context,
      )
      .subscribe((page) => (result = page));

    const url =
      `/api/v1/audit-logs?userId=7&action=MAIL_FILTER_RUN_MANUAL` +
      `&from=${encodeURIComponent(FROM)}&to=${encodeURIComponent(TO)}&page=1&size=10`;
    const request = httpMock.expectOne(url);
    expect(request.request.method).toBe('GET');
    expect(request.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('audit');
    request.flush(AUDIT_PAGE);

    expect(result).toEqual(AUDIT_PAGE);
  });

  it('omits undefined audit filters and still sends pagination', () => {
    service.audit({ page: 0, size: 20 }).subscribe();

    const request = httpMock.expectOne('/api/v1/audit-logs?page=0&size=20');
    expect(request.request.method).toBe('GET');
    expect(request.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    request.flush(AUDIT_PAGE);
  });

  it('propagates errors from both endpoints', () => {
    const errors: unknown[] = [];
    service.access({ page: 0, size: 20 }).subscribe({ error: (error: unknown) => errors.push(error) });
    httpMock
      .expectOne('/api/v1/access-logs?page=0&size=20')
      .flush({ code: 'FORBIDDEN' }, { status: 403, statusText: 'Forbidden' });

    service.audit({ page: 0, size: 20 }).subscribe({ error: (error: unknown) => errors.push(error) });
    httpMock
      .expectOne('/api/v1/audit-logs?page=0&size=20')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });

    expect(errors).toHaveLength(2);
  });
});
