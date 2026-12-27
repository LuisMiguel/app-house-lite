import { DOCUMENT } from '@angular/common';
import { HttpContext, HttpContextToken, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { CreateGroupRequest } from '../../core/api/generated/models/create-group-request';
import type { GroupResponse } from '../../core/api/generated/models/group-response';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { GroupUserPageResponse } from '../../core/api/generated/models/group-user-page-response';
import type { MoveGroupRequest } from '../../core/api/generated/models/move-group-request';
import type { UpdateGroupRequest } from '../../core/api/generated/models/update-group-request';
import { GroupsApiService } from './groups-api.service';

const CONTEXT_TOKEN = new HttpContextToken<string>(() => 'default');

const TREE: readonly GroupTreeNodeResponse[] = [
  { id: 1, name: 'Root', description: 'Root group', version: 1, children: [] },
];

const GROUP: GroupResponse = { id: 2, name: 'Child', version: 3 };

const CREATE_BODY: CreateGroupRequest = { name: 'Child', description: 'Child group', parentId: 1 };
const UPDATE_BODY: UpdateGroupRequest = { name: 'Child', description: 'Renamed', version: 3 };
const MOVE_BODY: MoveGroupRequest = { parentId: 1, version: 4 };

const USERS_PAGE: GroupUserPageResponse = {
  content: [{ id: 7, email: 'ada@example.com', firstName: 'Ada', lastName: 'Lovelace', status: 'APPROVED' }],
  page: 2,
  size: 20,
  totalElements: 21,
  totalPages: 2,
};

function clearCsrfCookie(document: Document): void {
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
}

describe('GroupsApiService', () => {
  let service: GroupsApiService;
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
    service = TestBed.inject(GroupsApiService);
    httpMock = TestBed.inject(HttpTestingController);
    document = TestBed.inject(DOCUMENT);
    clearCsrfCookie(document);
  });

  afterEach(() => {
    httpMock.verify();
    clearCsrfCookie(document);
  });

  it('loads the tree with GET /api/v1/groups/tree and forwards the HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'tree');
    let result: readonly GroupTreeNodeResponse[] | undefined;
    service.tree(context).subscribe((tree) => (result = tree));

    const request = httpMock.expectOne('/api/v1/groups/tree');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('tree');
    request.flush(TREE);

    expect(result).toEqual(TREE);
  });

  it('propagates tree request errors', () => {
    const errors: unknown[] = [];
    service.tree().subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne('/api/v1/groups/tree')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });

    expect(errors).toHaveLength(1);
  });

  it('creates a group with POST, the CSRF cookie header, body and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'create');
    let result: GroupResponse | undefined;
    service.create(CREATE_BODY, context).subscribe((group) => (result = group));

    const request = httpMock.expectOne('/api/v1/groups');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(CREATE_BODY);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('create');
    request.flush(GROUP);

    expect(result).toEqual(GROUP);
  });

  it('updates a group with PUT, the CSRF header, body and HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const context = new HttpContext().set(CONTEXT_TOKEN, 'update');
    let result: GroupResponse | undefined;
    service.update(2, UPDATE_BODY, context).subscribe((group) => (result = group));

    const request = httpMock.expectOne('/api/v1/groups/2');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(UPDATE_BODY);
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('update');
    request.flush(GROUP);

    expect(result).toEqual(GROUP);
  });

  it('moves a group with PUT /api/v1/groups/{id}/parent and the CSRF header', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    let result: GroupResponse | undefined;
    service.move(2, MOVE_BODY).subscribe((group) => (result = group));

    const request = httpMock.expectOne('/api/v1/groups/2/parent');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(MOVE_BODY);
    request.flush(GROUP);

    expect(result).toEqual(GROUP);
  });

  it('removes a group with DELETE and the CSRF header', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    let completed = false;
    service.remove(2).subscribe({ complete: () => (completed = true) });

    const request = httpMock.expectOne('/api/v1/groups/2');
    expect(request.request.method).toBe('DELETE');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    request.flush(null);

    expect(completed).toBe(true);
  });

  it('lists group users with page and size query parameters and forwards the HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'users');
    let result: GroupUserPageResponse | undefined;
    service.users(2, 2, 20, context).subscribe((page) => (result = page));

    const request = httpMock.expectOne('/api/v1/groups/2/users?page=2&size=20');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('users');
    request.flush(USERS_PAGE);

    expect(result).toEqual(USERS_PAGE);
  });

  it('reads the group version with GET /api/v1/groups/{id}', () => {
    let version: number | undefined;
    service.getVersion(2).subscribe((value) => (version = value));

    const request = httpMock.expectOne('/api/v1/groups/2');
    expect(request.request.method).toBe('GET');
    request.flush({ id: 2, name: 'Child', version: 7 });

    expect(version).toBe(7);
  });

  it('errors when the group version is missing or invalid', () => {
    const errors: unknown[] = [];
    service.getVersion(2).subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock.expectOne('/api/v1/groups/2').flush({ id: 2, name: 'Child' });

    expect(errors).toHaveLength(1);
  });

  it('refreshes the CSRF token with /api/v1/ping when the cookie is missing before a mutation', () => {
    let result: GroupResponse | undefined;
    service.create(CREATE_BODY).subscribe((group) => (result = group));

    const ping = httpMock.expectOne('/api/v1/ping');
    expect(ping.request.method).toBe('GET');
    httpMock.expectNone('/api/v1/groups');

    document.cookie = 'XSRF-TOKEN=refreshed-token; path=/';
    ping.flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/groups');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('refreshed-token');
    request.flush(GROUP);

    expect(result).toEqual(GROUP);
  });

  it('sends an empty token header when the cookie is still missing after the refresh', () => {
    service.remove(2).subscribe();

    httpMock.expectOne('/api/v1/ping').flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/groups/2');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('');
    request.flush(null);
  });

  it('does not send the mutation when the CSRF refresh fails', () => {
    const errors: unknown[] = [];
    service.create(CREATE_BODY).subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne('/api/v1/ping')
      .flush({ message: 'failure' }, { status: 500, statusText: 'Server Error' });

    httpMock.expectNone('/api/v1/groups');
    expect(errors).toHaveLength(1);
  });
});
