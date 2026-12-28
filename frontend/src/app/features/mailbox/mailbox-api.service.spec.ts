import { DOCUMENT } from '@angular/common';
import { HttpContext, HttpContextToken, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { AuthorizationUrlResponse } from '../../core/api/generated/models/authorization-url-response';
import type { CreateMailAccountRequest } from '../../core/api/generated/models/create-mail-account-request';
import type { MailAccountPageResponse } from '../../core/api/generated/models/mail-account-page-response';
import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';
import type { UpdateMailAccountRequest } from '../../core/api/generated/models/update-mail-account-request';
import { MailboxApiService } from './mailbox-api.service';

const CONTEXT_TOKEN = new HttpContextToken<string>(() => 'default');

const ACCOUNT: MailAccountResponse = {
  id: 5,
  name: 'Support',
  email: 'support@example.com',
  groupId: 2,
  status: 'CONNECTED',
  version: 3,
};

const PAGE: MailAccountPageResponse = {
  content: [ACCOUNT],
  page: 1,
  size: 10,
  totalElements: 11,
  totalPages: 2,
};

const CREATE_BODY: CreateMailAccountRequest = { name: 'Support', groupId: 2 };
const UPDATE_BODY: UpdateMailAccountRequest = { name: 'Support 2', status: 'DISABLED', version: 3 };
const AUTHORIZATION: AuthorizationUrlResponse = {
  authorizationUrl: 'https://accounts.google.com/o/oauth2/v2/auth?state=abc',
};

function clearCsrfCookie(document: Document): void {
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
}

describe('MailboxApiService', () => {
  let service: MailboxApiService;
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
    service = TestBed.inject(MailboxApiService);
    httpMock = TestBed.inject(HttpTestingController);
    document = TestBed.inject(DOCUMENT);
    clearCsrfCookie(document);
  });

  afterEach(() => {
    httpMock.verify();
    clearCsrfCookie(document);
  });

  it('lists accounts with page and size query parameters and forwards the HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'list');
    let result: MailAccountPageResponse | undefined;
    service.list(1, 10, context).subscribe((page) => (result = page));

    const request = httpMock.expectOne('/api/v1/mailbox/accounts?page=1&size=10');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('list');
    request.flush(PAGE);

    expect(result).toEqual(PAGE);
  });

  it('gets one account by id and forwards the HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'get');
    let result: MailAccountResponse | undefined;
    service.get(5, context).subscribe((account) => (result = account));

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('get');
    request.flush(ACCOUNT);

    expect(result).toEqual(ACCOUNT);
  });

  it('creates an account with POST, the CSRF cookie header, body and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'create');
    let result: MailAccountResponse | undefined;
    service.create(CREATE_BODY, context).subscribe((account) => (result = account));

    const request = httpMock.expectOne('/api/v1/mailbox/accounts');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(CREATE_BODY);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('create');
    request.flush(ACCOUNT);

    expect(result).toEqual(ACCOUNT);
  });

  it('updates an account with PUT, the CSRF header, body and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'update');
    let result: MailAccountResponse | undefined;
    service.update(5, UPDATE_BODY, context).subscribe((account) => (result = account));

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(UPDATE_BODY);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('update');
    request.flush(ACCOUNT);

    expect(result).toEqual(ACCOUNT);
  });

  it('removes an account with DELETE and the CSRF header', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'remove');
    let completed = false;
    service.remove(5, context).subscribe({ complete: () => (completed = true) });

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5');
    expect(request.request.method).toBe('DELETE');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('remove');
    request.flush(null);

    expect(completed).toBe(true);
  });

  it('authorizes an account with POST and the CSRF header', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'authorize');
    let result: AuthorizationUrlResponse | undefined;
    service.authorize(5, context).subscribe((response) => (result = response));

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5/authorize');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('authorize');
    request.flush(AUTHORIZATION);

    expect(result).toEqual(AUTHORIZATION);
  });

  it('refreshes the CSRF token with /api/v1/ping when the cookie is missing before a mutation', () => {
    let result: MailAccountResponse | undefined;
    service.create(CREATE_BODY).subscribe((account) => (result = account));

    const ping = httpMock.expectOne('/api/v1/ping');
    expect(ping.request.method).toBe('GET');
    httpMock.expectNone('/api/v1/mailbox/accounts');

    document.cookie = 'XSRF-TOKEN=refreshed-token; path=/';
    ping.flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/mailbox/accounts');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('refreshed-token');
    request.flush(ACCOUNT);

    expect(result).toEqual(ACCOUNT);
  });

  it('sends an empty token header when the cookie is still missing after the refresh', () => {
    service.authorize(5).subscribe();

    httpMock.expectOne('/api/v1/ping').flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5/authorize');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('');
    request.flush(AUTHORIZATION);
  });

  it('does not send the mutation when the CSRF refresh fails', () => {
    const errors: unknown[] = [];
    service.remove(5).subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne('/api/v1/ping')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });

    httpMock.expectNone('/api/v1/mailbox/accounts/5');
    expect(errors).toHaveLength(1);
  });

  it('propagates errors from read requests', () => {
    const errors: unknown[] = [];
    service.get(99).subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne('/api/v1/mailbox/accounts/99')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });

    expect(errors).toHaveLength(1);
  });
});
