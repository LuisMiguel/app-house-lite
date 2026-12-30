import { DOCUMENT } from '@angular/common';
import { HttpContext, HttpContextToken, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { AuthorizationUrlResponse } from '../../core/api/generated/models/authorization-url-response';
import type { CreateMailAccountRequest } from '../../core/api/generated/models/create-mail-account-request';
import type { MailAccountPageResponse } from '../../core/api/generated/models/mail-account-page-response';
import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';
import type { MailMessageDetailResponse } from '../../core/api/generated/models/mail-message-detail-response';
import type { MailMessagePageResponse } from '../../core/api/generated/models/mail-message-page-response';
import type { MailSyncStateResponse } from '../../core/api/generated/models/mail-sync-state-response';
import type { UpdateMailAccountRequest } from '../../core/api/generated/models/update-mail-account-request';
import type { MailMessagesApiQuery } from './mail-messages-query';
import { MailboxApiService } from './mailbox-api.service';

const CONTEXT_TOKEN = new HttpContextToken<string>(() => 'default');

const ACCOUNT: MailAccountResponse = {
  id: 5,
  name: 'Support',
  email: 'support@example.com',
  description: 'Support mailbox',
  groupId: 2,
  status: 'CONNECTED',
  version: 3,
};

const ACCOUNT_2: MailAccountResponse = {
  id: 6,
  name: 'Billing',
  email: 'billing@example.com',
  description: 'Billing mailbox',
  groupId: 2,
  status: 'CONNECTED',
  version: 1,
};

const PAGE: MailAccountPageResponse = {
  content: [ACCOUNT],
  page: 1,
  size: 10,
  totalElements: 11,
  totalPages: 2,
};

const CREATE_BODY: CreateMailAccountRequest = {
  name: 'Support',
  email: 'support@example.com',
  description: 'Support mailbox',
  groupId: 2,
};
const UPDATE_BODY: UpdateMailAccountRequest = {
  name: 'Support 2',
  description: 'Updated description',
  status: 'DISABLED',
  version: 3,
};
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

  it('collects every visible account page sequentially until totalElements', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'list-all');
    let result: MailAccountResponse[] | undefined;
    service.listAllAccounts(context).subscribe((accounts) => (result = accounts));

    const first = httpMock.expectOne(
      (request) =>
        request.url === '/api/v1/mailbox/accounts' &&
        request.params.get('page') === '0' &&
        request.params.get('size') === '100',
    );
    expect(first.request.method).toBe('GET');
    expect(first.request.context.get(CONTEXT_TOKEN)).toBe('list-all');
    first.flush({
      content: [ACCOUNT],
      page: 0,
      size: 100,
      totalElements: 2,
      totalPages: 2,
    });

    const second = httpMock.expectOne(
      (request) =>
        request.url === '/api/v1/mailbox/accounts' &&
        request.params.get('page') === '1' &&
        request.params.get('size') === '100',
    );
    expect(second.request.context.get(CONTEXT_TOKEN)).toBe('list-all');
    second.flush({
      content: [ACCOUNT_2],
      page: 1,
      size: 100,
      totalElements: 2,
      totalPages: 2,
    });

    expect(result).toEqual([ACCOUNT, ACCOUNT_2]);
  });

  it('stops collecting accounts when the reported total is reached', () => {
    let result: MailAccountResponse[] | undefined;
    service.listAllAccounts().subscribe((accounts) => (result = accounts));

    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=100').flush({
      content: [ACCOUNT],
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 3,
    });

    expect(result).toEqual([ACCOUNT]);
    httpMock.verify();
  });

  it('stops collecting accounts on an empty page or short page without metadata', () => {
    let result: MailAccountResponse[] | undefined;
    service.listAllAccounts().subscribe((accounts) => (result = accounts));
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=100').flush({
      content: [],
      page: 0,
      size: 100,
      totalElements: 10,
      totalPages: 1,
    });
    expect(result).toEqual([]);

    result = undefined;
    service.listAllAccounts().subscribe((accounts) => (result = accounts));
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=100').flush({
      content: [ACCOUNT],
      page: 0,
      size: 100,
    });
    expect(result).toEqual([ACCOUNT]);
  });

  it('caps account pagination at 20 pages and 2000 accounts', () => {
    let result: MailAccountResponse[] | undefined;
    service.listAllAccounts().subscribe((accounts) => (result = accounts));

    for (let page = 0; page < 20; page++) {
      const request = httpMock.expectOne(
        (candidate) =>
          candidate.url === '/api/v1/mailbox/accounts' &&
          candidate.params.get('page') === String(page) &&
          candidate.params.get('size') === '100',
      );
      request.flush({
        content: Array.from({ length: 100 }, (_, index) => ({
          ...ACCOUNT,
          id: page * 100 + index + 1,
        })),
        page,
        size: 100,
        totalElements: 5000,
        totalPages: 50,
      });
    }

    expect(result).toHaveLength(2000);
    httpMock.expectNone(
      (request) =>
        request.url === '/api/v1/mailbox/accounts' && request.params.get('page') === '20',
    );
  });

  it('propagates an error from any account page', () => {
    const errors: unknown[] = [];
    service.listAllAccounts().subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=100').flush({
      content: [ACCOUNT],
      page: 0,
      size: 100,
      totalElements: 200,
      totalPages: 2,
    });
    httpMock
      .expectOne('/api/v1/mailbox/accounts?page=1&size=100')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });

    expect(errors).toHaveLength(1);
  });

  it('lists messages with page, size and only the present filters', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'messages');
    const query: MailMessagesApiQuery = {
      page: 2,
      size: 50,
      sender: 'ada',
      from: '2026-01-15T08:00:00.000Z',
    };
    let result: MailMessagePageResponse | undefined;
    service
      .listMessages(5, query, context)
      .subscribe((page) => (result = page));

    const request = httpMock.expectOne(
      (candidate) => candidate.url === '/api/v1/mailbox/accounts/5/messages',
    );
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('50');
    expect(request.request.params.get('sender')).toBe('ada');
    expect(request.request.params.get('from')).toBe('2026-01-15T08:00:00.000Z');
    expect(request.request.params.has('subject')).toBe(false);
    expect(request.request.params.has('to')).toBe(false);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('messages');
    const page: MailMessagePageResponse = {
      content: [],
      page: 2,
      size: 50,
      totalElements: 0,
      totalPages: 0,
    };
    request.flush(page);

    expect(result).toEqual(page);
  });

  it('gets message details and sync state by id with the HttpContext', () => {
    const detailContext = new HttpContext().set(CONTEXT_TOKEN, 'detail');
    let detail: MailMessageDetailResponse | undefined;
    service.getMessage(10, detailContext).subscribe((value) => (detail = value));
    const detailRequest = httpMock.expectOne('/api/v1/mailbox/messages/10');
    expect(detailRequest.request.method).toBe('GET');
    expect(detailRequest.request.context.get(CONTEXT_TOKEN)).toBe('detail');
    const detailPayload: MailMessageDetailResponse = { id: 10, attachments: [] };
    detailRequest.flush(detailPayload);
    expect(detail).toEqual(detailPayload);

    const syncContext = new HttpContext().set(CONTEXT_TOKEN, 'sync-state');
    let syncState: MailSyncStateResponse | undefined;
    service.getSyncState(5, syncContext).subscribe((value) => (syncState = value));
    const syncRequest = httpMock.expectOne('/api/v1/mailbox/accounts/5/sync-state');
    expect(syncRequest.request.method).toBe('GET');
    expect(syncRequest.request.context.get(CONTEXT_TOKEN)).toBe('sync-state');
    const syncPayload: MailSyncStateResponse = {
      accountId: 5,
      inProgress: true,
      result: 'SUCCESS',
      newMessagesCount: 2,
    };
    syncRequest.flush(syncPayload);
    expect(syncState).toEqual(syncPayload);
  });

  it('triggers a manual synchronization with POST, CSRF header and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'sync');
    let completed = false;
    service.triggerSync(5, context).subscribe({ complete: () => (completed = true) });

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5/sync');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('sync');
    request.flush(null, { status: 202, statusText: 'Accepted' });

    expect(completed).toBe(true);
  });

  it('downloads an attachment with POST, CSRF header and HttpContext returning the response body', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'download');
    let downloaded: Blob | undefined;
    service.downloadAttachment(9, context).subscribe((blob) => (downloaded = blob));

    const request = httpMock.expectOne('/api/v1/mailbox/attachments/9/download');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('download');
    const responseBlob = new Blob(['file-content'], { type: 'application/pdf' });
    request.flush(responseBlob);

    expect(downloaded).toBeInstanceOf(Blob);
    expect(downloaded?.size).toBe(responseBlob.size);
  });

  it('refreshes the CSRF token before triggering a synchronization when the cookie is missing', () => {
    let completed = false;
    service.triggerSync(5).subscribe({ complete: () => (completed = true) });

    const ping = httpMock.expectOne('/api/v1/ping');
    expect(ping.request.method).toBe('GET');
    httpMock.expectNone('/api/v1/mailbox/accounts/5/sync');
    document.cookie = 'XSRF-TOKEN=refreshed-token; path=/';
    ping.flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5/sync');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('refreshed-token');
    request.flush(null, { status: 202, statusText: 'Accepted' });

    expect(completed).toBe(true);
  });

  it('propagates errors from attachment downloads', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const errors: unknown[] = [];
    service.downloadAttachment(9).subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne('/api/v1/mailbox/attachments/9/download')
      .flush(new Blob(['{"code":"MAIL_ACCOUNT_NOT_AVAILABLE"}']), {
        status: 409,
        statusText: 'Conflict',
      });

    expect(errors).toHaveLength(1);
  });
});
