import { DOCUMENT } from '@angular/common';
import { HttpContext, HttpContextToken, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { ApproveUserRequest } from '../../core/api/generated/models/approve-user-request';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { UpdateUserGroupRequest } from '../../core/api/generated/models/update-user-group-request';
import type { UpdateUserRequest } from '../../core/api/generated/models/update-user-request';
import type { UserDetailResponse } from '../../core/api/generated/models/user-detail-response';
import type { UserPageResponse } from '../../core/api/generated/models/user-page-response';
import { UsersApiService } from './users-api.service';

const CONTEXT_TOKEN = new HttpContextToken<string>(() => 'default');

const PAGE: UserPageResponse = {
  content: [
    {
      id: 7,
      email: 'ada@example.com',
      firstName: 'Ada',
      lastName: 'Lovelace',
      status: 'PENDING',
      groupId: 2,
      version: 1,
    },
  ],
  page: 1,
  size: 10,
  totalElements: 11,
  totalPages: 2,
};

const DETAIL: UserDetailResponse = {
  id: 7,
  email: 'ada@example.com',
  firstName: 'Ada',
  lastName: 'Lovelace',
  status: 'PENDING',
  version: 1,
  modules: [{ code: 'users', name: 'Users', role: 'NO_ACCESS' }],
};

const TREE: readonly GroupTreeNodeResponse[] = [
  { id: 1, name: 'Root', description: 'Root group', version: 1, children: [] },
];

const UPDATE_BODY: UpdateUserRequest = { firstName: 'Ada', lastName: 'Byron', version: 1 };
const GROUP_BODY: UpdateUserGroupRequest = { groupId: 3, version: 2 };
const APPROVE_BODY: ApproveUserRequest = { groupId: 3, modules: { users: 'READER' } };

function clearCsrfCookie(document: Document): void {
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
}

describe('UsersApiService', () => {
  let service: UsersApiService;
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
    service = TestBed.inject(UsersApiService);
    httpMock = TestBed.inject(HttpTestingController);
    document = TestBed.inject(DOCUMENT);
    clearCsrfCookie(document);
  });

  afterEach(() => {
    httpMock.verify();
    clearCsrfCookie(document);
  });

  it('lists users with default pagination and no filters', () => {
    let result: UserPageResponse | undefined;
    service.list().subscribe((page) => (result = page));

    const request = httpMock.expectOne('/api/v1/users?page=0&size=20');
    expect(request.request.method).toBe('GET');
    request.flush(PAGE);

    expect(result).toEqual(PAGE);
  });

  it('lists users with status, group, pagination and HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'list');
    service.list('PENDING', 5, 1, 10, context).subscribe();

    const request = httpMock.expectOne('/api/v1/users?status=PENDING&groupId=5&page=1&size=10');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('list');
    request.flush(PAGE);
  });

  it('propagates list errors', () => {
    const errors: unknown[] = [];
    service.list().subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne('/api/v1/users?page=0&size=20')
      .flush({ code: 'FORBIDDEN' }, { status: 403, statusText: 'Forbidden' });

    expect(errors).toHaveLength(1);
  });

  it('reads the pending count and normalizes missing or invalid values to zero', () => {
    const counts: number[] = [];
    service.pendingCount().subscribe((count) => counts.push(count));
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 4 });
    service.pendingCount().subscribe((count) => counts.push(count));
    httpMock.expectOne('/api/v1/users/pending-count').flush({});
    service.pendingCount().subscribe((count) => counts.push(count));
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: -2 });

    expect(counts).toEqual([4, 0, 0]);
  });

  it('gets a user detail and propagates not found errors', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'detail');
    let result: UserDetailResponse | undefined;
    service.detail(7, context).subscribe((detail) => (result = detail));

    const request = httpMock.expectOne('/api/v1/users/7');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('detail');
    request.flush(DETAIL);

    expect(result).toEqual(DETAIL);

    const errors: unknown[] = [];
    service.detail(99).subscribe({ error: (error: unknown) => errors.push(error) });
    httpMock
      .expectOne('/api/v1/users/99')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    expect(errors).toHaveLength(1);
  });

  it('updates a user with PATCH, CSRF cookie header, body and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'update');
    let result: UserDetailResponse | undefined;
    service.update(7, UPDATE_BODY, context).subscribe((detail) => (result = detail));

    const request = httpMock.expectOne('/api/v1/users/7');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(UPDATE_BODY);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('update');
    request.flush(DETAIL);

    expect(result).toEqual(DETAIL);
  });

  it('refreshes the CSRF token once with /api/v1/ping when the cookie is missing', () => {
    let result: UserDetailResponse | undefined;
    service.update(7, UPDATE_BODY).subscribe((detail) => (result = detail));

    const ping = httpMock.expectOne('/api/v1/ping');
    expect(ping.request.method).toBe('GET');
    httpMock.expectNone('/api/v1/users/7');

    document.cookie = 'XSRF-TOKEN=refreshed-token; path=/';
    ping.flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/users/7');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('refreshed-token');
    request.flush(DETAIL);

    expect(result).toEqual(DETAIL);
  });

  it('changes the group with PUT /api/v1/users/{id}/group', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'group');
    service.changeGroup(7, GROUP_BODY, context).subscribe();

    const request = httpMock.expectOne('/api/v1/users/7/group');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(GROUP_BODY);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('group');
    request.flush(DETAIL);
  });

  it('changes a module role with PUT /api/v1/users/{id}/modules/{moduleCode}/role', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    service.changeModuleRole(7, 'groups', 'ADMIN').subscribe();

    const request = httpMock.expectOne('/api/v1/users/7/modules/groups/role');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual({ role: 'ADMIN' });
    request.flush(DETAIL);
  });

  it('approves a user with POST /api/v1/users/{id}/approve and the request body', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'approve');
    service.approve(7, APPROVE_BODY, context).subscribe();

    const request = httpMock.expectOne('/api/v1/users/7/approve');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(APPROVE_BODY);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('approve');
    request.flush(DETAIL);
  });

  it.each([
    ['reject', '/api/v1/users/7/reject'],
    ['reopen', '/api/v1/users/7/reopen'],
    ['disable', '/api/v1/users/7/disable'],
    ['enable', '/api/v1/users/7/enable'],
  ] as const)('calls %s with POST %s and the CSRF header', (method, url) => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const results: UserDetailResponse[] = [];
    service[method](7).subscribe((detail) => results.push(detail));

    const request = httpMock.expectOne(url);
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toBeNull();
    request.flush(DETAIL);

    expect(results).toEqual([DETAIL]);
  });

  it('loads visible groups with GET /api/v1/groups/tree and forwards the HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'tree');
    let result: readonly GroupTreeNodeResponse[] | undefined;
    service.visibleGroups(context).subscribe((tree) => (result = tree));

    const request = httpMock.expectOne('/api/v1/groups/tree');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('tree');
    request.flush(TREE);

    expect(result).toEqual(TREE);
  });

  it('propagates mutation errors to the caller', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const errors: unknown[] = [];
    service.reject(7).subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne('/api/v1/users/7/reject')
      .flush({ code: 'INVALID_STATE_TRANSITION' }, { status: 409, statusText: 'Conflict' });

    expect(errors).toHaveLength(1);
  });

  it('sends an empty CSRF header when the token is still unavailable after refresh', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    clearCsrfCookie(document);
    service.disable(7).subscribe();
    const ping = httpMock.expectOne('/api/v1/ping');
    ping.flush({ status: 'ok' });
    const request = httpMock.expectOne('/api/v1/users/7/disable');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('');
    request.flush(DETAIL);
  });
});
