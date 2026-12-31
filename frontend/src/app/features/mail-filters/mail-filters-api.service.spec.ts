import { DOCUMENT } from '@angular/common';
import { HttpContext, HttpContextToken, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { CreateMailFilterRequest } from '../../core/api/generated/models/create-mail-filter-request';
import type { MailFilterAccountOptionResponse } from '../../core/api/generated/models/mail-filter-account-option-response';
import type { MailFilterExecutionPageResponse } from '../../core/api/generated/models/mail-filter-execution-page-response';
import type { MailFilterLimitsResponse } from '../../core/api/generated/models/mail-filter-limits-response';
import type { MailFilterMatchPageResponse } from '../../core/api/generated/models/mail-filter-match-page-response';
import type { MailFilterPageResponse } from '../../core/api/generated/models/mail-filter-page-response';
import type { MailFilterResponse } from '../../core/api/generated/models/mail-filter-response';
import type { MailFilterRunPageResponse } from '../../core/api/generated/models/mail-filter-run-page-response';
import type { MailFilterRunResponse } from '../../core/api/generated/models/mail-filter-run-response';
import type { MailFilterSummaryResponse } from '../../core/api/generated/models/mail-filter-summary-response';
import type { ProcessorResponse } from '../../core/api/generated/models/processor-response';
import type { UpdateMailFilterRequest } from '../../core/api/generated/models/update-mail-filter-request';
import { MailFiltersApiService } from './mail-filters-api.service';

const CONTEXT_TOKEN = new HttpContextToken<string>(() => 'default');

const FILTER: MailFilterResponse = {
  id: 7,
  name: 'Invoice filter',
  description: 'Keeps invoices',
  accountId: 5,
  groupId: 2,
  criteria: {
    sender: { mode: 'CONTAINS', value: 'billing@example.com' },
    hasAttachment: true,
  },
  processorCode: 'INVOICE',
  hasProcessorPassword: true,
  periodicityMinutes: 60,
  active: true,
  createdAt: '2026-01-15T10:00:00.000Z',
  version: 3,
};

const PAGE: MailFilterPageResponse = {
  content: [FILTER],
  page: 1,
  size: 10,
  totalElements: 11,
  totalPages: 2,
};

const MATCHES: MailFilterMatchPageResponse = {
  content: [
    {
      id: 11,
      accountId: 5,
      sender: 'billing@example.com',
      subject: 'Invoice 42',
      receivedAt: '2026-01-15T10:30:00.000Z',
      hasAttachments: true,
    },
  ],
  page: 2,
  size: 50,
  totalElements: 51,
  totalPages: 2,
};

const ACCOUNT_OPTIONS: MailFilterAccountOptionResponse[] = [
  { id: 5, name: 'Support', groupId: 2, groupName: 'Ops' },
];

const LIMITS: MailFilterLimitsResponse = {
  minPeriodicityMinutes: 15,
  regexMaxLength: 120,
};

const PROCESSORS: ProcessorResponse[] = [{ code: 'INVOICE' }];

const SUMMARY: MailFilterSummaryResponse = {
  lastRunAt: '2026-01-15T10:00:00.000Z',
  running: false,
  pending: 0,
  processed: 2,
  error: 0,
  failed: 0,
};

const EXECUTION_PAGE: MailFilterExecutionPageResponse = {
  content: [
    {
      messageId: 42,
      filterId: 7,
      status: 'ERROR',
      attempts: 2,
      subject: 'Invoice 42',
      sender: 'billing@example.com',
      lastError: 'SMTP timeout',
      receivedAt: '2026-01-15T10:00:00.000Z',
      nextAttemptAt: '2026-01-15T10:15:00.000Z',
    },
  ],
  page: 1,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

const RUN_PAGE: MailFilterRunPageResponse = {
  content: [
    {
      id: 99,
      filterId: 7,
      trigger: 'MANUAL',
      result: 'SUCCESS',
      processedCount: 2,
      errorCount: 0,
      actorId: 3,
      startedAt: '2026-01-15T10:00:00.000Z',
      finishedAt: '2026-01-15T10:01:00.000Z',
    },
  ],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

const RUN: MailFilterRunResponse = {
  id: 100,
  filterId: 7,
  trigger: 'MANUAL',
  result: 'PARTIAL',
  processedCount: 3,
  errorCount: 1,
  actorId: 3,
  startedAt: '2026-01-15T11:00:00.000Z',
};

const CREATE_BODY: CreateMailFilterRequest = {
  name: 'New filter',
  accountId: 5,
  criteria: { subject: { mode: 'CONTAINS', value: 'invoice' } },
  processorCode: 'INVOICE',
  periodicityMinutes: 60,
};

const UPDATE_BODY: UpdateMailFilterRequest = {
  ...CREATE_BODY,
  version: 3,
};

function clearCsrfCookie(document: Document): void {
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
}

describe('MailFiltersApiService', () => {
  let service: MailFiltersApiService;
  let httpMock: HttpTestingController;
  let document: Document;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
      ],
    });
    service = TestBed.inject(MailFiltersApiService);
    httpMock = TestBed.inject(HttpTestingController);
    document = TestBed.inject(DOCUMENT);
    clearCsrfCookie(document);
  });

  afterEach(() => {
    httpMock.verify();
    clearCsrfCookie(document);
  });

  it('lists filters with page and size and forwards the HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'list');
    let result: MailFilterPageResponse | undefined;

    service.list({ page: 1, size: 10 }, context).subscribe((page) => (result = page));

    const request = httpMock.expectOne('/api/v1/mail-filters?page=1&size=10');
    expect(request.request.method).toBe('GET');
    expect(request.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('list');
    request.flush(PAGE);

    expect(result).toEqual(PAGE);
  });

  it('forwards accountId and active filters and omits null values', () => {
    service.list({ page: 0, size: 20, accountId: 5, active: true }).subscribe();
    const filtered = httpMock.expectOne('/api/v1/mail-filters?page=0&size=20&accountId=5&active=true');
    expect(filtered.request.method).toBe('GET');
    filtered.flush(PAGE);

    service
      .list({ page: 0, size: 20, accountId: null, active: null })
      .subscribe();
    const unfiltered = httpMock.expectOne('/api/v1/mail-filters?page=0&size=20');
    unfiltered.flush(PAGE);
  });

  it('gets one filter by id and forwards the HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'get');
    let result: MailFilterResponse | undefined;

    service.get(7, context).subscribe((filter) => (result = filter));

    const request = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('get');
    request.flush(FILTER);

    expect(result).toEqual(FILTER);
  });

  it('creates a filter with POST, CSRF header, body and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'create');
    let result: MailFilterResponse | undefined;

    service.create(CREATE_BODY, context).subscribe((filter) => (result = filter));

    const request = httpMock.expectOne('/api/v1/mail-filters');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(CREATE_BODY);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('create');
    request.flush(FILTER);

    expect(result).toEqual(FILTER);
  });

  it('updates a filter with PUT, CSRF header, body and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'update');
    let result: MailFilterResponse | undefined;

    service.update(7, UPDATE_BODY, context).subscribe((filter) => (result = filter));

    const request = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(UPDATE_BODY);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('update');
    request.flush(FILTER);

    expect(result).toEqual(FILTER);
  });

  it('forwards processor password fields on create and update', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    let created: MailFilterResponse | undefined;
    let updated: MailFilterResponse | undefined;

    service
      .create({ ...CREATE_BODY, processorPassword: 'secret-pass' })
      .subscribe((filter) => (created = filter));
    const createRequest = httpMock.expectOne('/api/v1/mail-filters');
    expect(createRequest.request.body).toEqual({
      ...CREATE_BODY,
      processorPassword: 'secret-pass',
    });
    createRequest.flush(FILTER);

    service
      .update(7, { ...UPDATE_BODY, clearProcessorPassword: true })
      .subscribe((filter) => (updated = filter));
    const updateRequest = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(updateRequest.request.body).toEqual({
      ...UPDATE_BODY,
      clearProcessorPassword: true,
    });
    updateRequest.flush(FILTER);

    expect(created).toEqual(FILTER);
    expect(updated).toEqual(FILTER);
  });

  it('removes a filter with DELETE and the CSRF header', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'remove');
    let completed = false;

    service.remove(7, context).subscribe({ complete: () => (completed = true) });

    const request = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(request.request.method).toBe('DELETE');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('remove');
    request.flush(null);

    expect(completed).toBe(true);
  });

  it('activates a filter with POST and the CSRF header', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'activate');
    let result: MailFilterResponse | undefined;

    service.activate(7, context).subscribe((filter) => (result = filter));

    const request = httpMock.expectOne('/api/v1/mail-filters/7/activate');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('activate');
    request.flush({ ...FILTER, active: true });

    expect(result?.active).toBe(true);
  });

  it('deactivates a filter with POST and the CSRF header', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    let result: MailFilterResponse | undefined;

    service.deactivate(7).subscribe((filter) => (result = filter));

    const request = httpMock.expectOne('/api/v1/mail-filters/7/deactivate');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    request.flush({ ...FILTER, active: false });

    expect(result?.active).toBe(false);
  });

  it('loads paginated matches and forwards the HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'matches');
    let result: MailFilterMatchPageResponse | undefined;

    service.matches(7, 2, 50, context).subscribe((page) => (result = page));

    const request = httpMock.expectOne('/api/v1/mail-filters/7/matches?page=2&size=50');
    expect(request.request.method).toBe('GET');
    expect(request.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('matches');
    request.flush(MATCHES);

    expect(result).toEqual(MATCHES);
  });

  it('loads processors, account options and limits', () => {
    let processors: ProcessorResponse[] | undefined;
    service.processors().subscribe((result) => (processors = result));
    const processorsRequest = httpMock.expectOne('/api/v1/mail-filters/processors');
    expect(processorsRequest.request.method).toBe('GET');
    processorsRequest.flush(PROCESSORS);
    expect(processors).toEqual(PROCESSORS);

    let accounts: MailFilterAccountOptionResponse[] | undefined;
    service.accountOptions().subscribe((result) => (accounts = result));
    const accountsRequest = httpMock.expectOne('/api/v1/mail-filters/accounts');
    expect(accountsRequest.request.method).toBe('GET');
    accountsRequest.flush(ACCOUNT_OPTIONS);
    expect(accounts).toEqual(ACCOUNT_OPTIONS);

    let limits: MailFilterLimitsResponse | undefined;
    const context = new HttpContext().set(CONTEXT_TOKEN, 'limits');
    service.limits(context).subscribe((result) => (limits = result));
    const limitsRequest = httpMock.expectOne('/api/v1/mail-filters/settings');
    expect(limitsRequest.request.method).toBe('GET');
    expect(limitsRequest.request.context.get(CONTEXT_TOKEN)).toBe('limits');
    limitsRequest.flush(LIMITS);
    expect(limits).toEqual(LIMITS);
  });

  it('loads a filter summary with HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'summary');
    let result: MailFilterSummaryResponse | undefined;

    service.summary(7, context).subscribe((summary) => (result = summary));

    const request = httpMock.expectOne('/api/v1/mail-filters/7/summary');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('summary');
    request.flush(SUMMARY);

    expect(result).toEqual(SUMMARY);
  });

  it('refreshes the CSRF token with /api/v1/ping when the cookie is missing before a mutation', () => {
    let result: MailFilterResponse | undefined;
    service.create(CREATE_BODY).subscribe((filter) => (result = filter));

    const ping = httpMock.expectOne('/api/v1/ping');
    expect(ping.request.method).toBe('GET');
    httpMock.expectNone('/api/v1/mail-filters');

    document.cookie = 'XSRF-TOKEN=refreshed-token; path=/';
    ping.flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/mail-filters');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('refreshed-token');
    request.flush(FILTER);

    expect(result).toEqual(FILTER);
  });

  it('sends an empty token header when the cookie is still missing after the refresh', () => {
    service.activate(7).subscribe();

    httpMock.expectOne('/api/v1/ping').flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/mail-filters/7/activate');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('');
    request.flush(FILTER);
  });

  it('does not send the mutation when the CSRF refresh fails', () => {
    const errors: unknown[] = [];
    service.remove(7).subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne('/api/v1/ping')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });

    httpMock.expectNone('/api/v1/mail-filters/7');
    expect(errors).toHaveLength(1);
  });

  it('propagates read request errors', () => {
    const errors: unknown[] = [];
    service.matches(7, 0, 20).subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne('/api/v1/mail-filters/7/matches?page=0&size=20')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });

    expect(errors).toHaveLength(1);
  });

  it('lists executions with status, pagination and HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'executions');
    let result: MailFilterExecutionPageResponse | undefined;

    service
      .executions(7, { page: 1, size: 20, status: 'ERROR' }, context)
      .subscribe((page) => (result = page));

    const request = httpMock.expectOne(
      '/api/v1/mail-filters/7/executions?status=ERROR&page=1&size=20',
    );
    expect(request.request.method).toBe('GET');
    expect(request.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('executions');
    request.flush(EXECUTION_PAGE);

    expect(result).toEqual(EXECUTION_PAGE);
  });

  it('lists executions without status when the status is null or missing', () => {
    service.executions(7, { page: 0, size: 10, status: null }).subscribe();
    const nullStatus = httpMock.expectOne('/api/v1/mail-filters/7/executions?page=0&size=10');
    expect(nullStatus.request.method).toBe('GET');
    nullStatus.flush(EXECUTION_PAGE);

    service.executions(7, { page: 2, size: 50 }).subscribe();
    const missingStatus = httpMock.expectOne('/api/v1/mail-filters/7/executions?page=2&size=50');
    missingStatus.flush(EXECUTION_PAGE);
  });

  it('lists runs with pagination and HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'runs');
    let result: MailFilterRunPageResponse | undefined;

    service.runs(7, { page: 0, size: 20 }, context).subscribe((page) => (result = page));

    const request = httpMock.expectOne('/api/v1/mail-filters/7/runs?page=0&size=20');
    expect(request.request.method).toBe('GET');
    expect(request.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('runs');
    request.flush(RUN_PAGE);

    expect(result).toEqual(RUN_PAGE);
  });

  it('runs a filter with POST, CSRF header and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'run');
    let result: MailFilterRunResponse | undefined;

    service.run(7, context).subscribe((run) => (result = run));

    const request = httpMock.expectOne('/api/v1/mail-filters/7/run');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('run');
    request.flush(RUN);

    expect(result).toEqual(RUN);
  });

  it('reprocesses a filter with all true and false, CSRF header and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'reprocess');
    let result: MailFilterRunResponse | undefined;

    service.reprocess(7, true, context).subscribe((run) => (result = run));

    const allRequest = httpMock.expectOne('/api/v1/mail-filters/7/reprocess?all=true');
    expect(allRequest.request.method).toBe('POST');
    expect(allRequest.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(allRequest.request.context.get(CONTEXT_TOKEN)).toBe('reprocess');
    allRequest.flush(RUN);

    expect(result).toEqual(RUN);

    service.reprocess(7, false).subscribe();
    const errorsOnlyRequest = httpMock.expectOne('/api/v1/mail-filters/7/reprocess?all=false');
    expect(errorsOnlyRequest.request.method).toBe('POST');
    expect(errorsOnlyRequest.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    errorsOnlyRequest.flush(RUN);
  });

  it('reprocesses a single message with POST, CSRF header and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'reprocessMessage');
    let result: MailFilterRunResponse | undefined;

    service.reprocessMessage(7, 42, context).subscribe((run) => (result = run));

    const request = httpMock.expectOne('/api/v1/mail-filters/7/executions/42/reprocess');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('reprocessMessage');
    request.flush(RUN);

    expect(result).toEqual(RUN);
  });

  it('refreshes the CSRF token with /api/v1/ping before running a filter', () => {
    let result: MailFilterRunResponse | undefined;
    service.run(7).subscribe((run) => (result = run));

    const ping = httpMock.expectOne('/api/v1/ping');
    expect(ping.request.method).toBe('GET');
    httpMock.expectNone('/api/v1/mail-filters/7/run');

    document.cookie = 'XSRF-TOKEN=refreshed-token; path=/';
    ping.flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/mail-filters/7/run');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('refreshed-token');
    request.flush(RUN);

    expect(result).toEqual(RUN);
  });

  it('propagates execution action errors such as FILTER_RUN_IN_PROGRESS', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const errors: unknown[] = [];

    service.run(7).subscribe({ error: (error: unknown) => errors.push(error) });

    const request = httpMock.expectOne('/api/v1/mail-filters/7/run');
    request.flush(
      { code: 'FILTER_RUN_IN_PROGRESS' },
      { status: 409, statusText: 'Conflict' },
    );

    expect(errors).toHaveLength(1);
  });
});
