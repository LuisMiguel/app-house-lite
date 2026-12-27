import { DOCUMENT } from '@angular/common';
import { HttpContext, HttpContextToken, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { ModuleResponse } from '../../core/api/generated/models/module-response';
import type { UpdateModuleRequest } from '../../core/api/generated/models/update-module-request';
import { FIELD_ERRORS_CONTROL } from '../../core/errors/error-context';
import { FormControl } from '@angular/forms';
import { ModulesApiService } from './modules-api.service';

const CONTEXT_TOKEN = new HttpContextToken<string>(() => 'default');

const MODULE: ModuleResponse = {
  id: 1,
  code: 'users',
  name: 'Users',
  description: 'User management',
  active: true,
  version: 2,
};

const UPDATE_BODY: UpdateModuleRequest = {
  name: 'Users',
  description: 'Updated description',
  active: false,
  version: 2,
};

function clearCsrfCookie(document: Document): void {
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
}

describe('ModulesApiService', () => {
  let service: ModulesApiService;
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
    service = TestBed.inject(ModulesApiService);
    httpMock = TestBed.inject(HttpTestingController);
    document = TestBed.inject(DOCUMENT);
    clearCsrfCookie(document);
  });

  afterEach(() => {
    httpMock.verify();
    clearCsrfCookie(document);
  });

  it('lists modules with GET /api/v1/modules and forwards the HttpContext', () => {
    const context = new HttpContext().set(CONTEXT_TOKEN, 'list');
    let result: ModuleResponse[] | undefined;
    service.list(context).subscribe((modules) => (result = modules));

    const request = httpMock.expectOne('/api/v1/modules');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('list');
    request.flush([MODULE]);

    expect(result).toEqual([MODULE]);
  });

  it('gets a module by code with GET /api/v1/modules/{code}', () => {
    let result: ModuleResponse | undefined;
    service.get('access-logs').subscribe((module) => (result = module));

    const request = httpMock.expectOne('/api/v1/modules/access-logs');
    expect(request.request.method).toBe('GET');
    request.flush(MODULE);

    expect(result).toEqual(MODULE);
  });

  it('updates a module with PUT, the CSRF cookie header and the HttpContext', () => {
    document.cookie = 'XSRF-TOKEN=csrf-token; path=/';
    const form = new FormControl('');
    const context = new HttpContext()
      .set(CONTEXT_TOKEN, 'update')
      .set(FIELD_ERRORS_CONTROL, form);
    let result: ModuleResponse | undefined;
    service.update('users', UPDATE_BODY, context).subscribe((module) => (result = module));

    const request = httpMock.expectOne('/api/v1/modules/users');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual(UPDATE_BODY);
    expect(request.request.body).not.toHaveProperty('code');
    expect(request.request.context.get(CONTEXT_TOKEN)).toBe('update');
    expect(request.request.context.get(FIELD_ERRORS_CONTROL)).toBe(form);
    request.flush(MODULE);

    expect(result).toEqual(MODULE);
  });

  it('refreshes the CSRF token with /api/v1/ping when the cookie is missing before the PUT', () => {
    let result: ModuleResponse | undefined;
    service.update('modules', UPDATE_BODY).subscribe((module) => (result = module));

    const ping = httpMock.expectOne('/api/v1/ping');
    expect(ping.request.method).toBe('GET');
    httpMock.expectNone('/api/v1/modules/modules');

    document.cookie = 'XSRF-TOKEN=refreshed-token; path=/';
    ping.flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/modules/modules');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('refreshed-token');
    expect(request.request.body).toEqual(UPDATE_BODY);
    request.flush(MODULE);

    expect(result).toEqual(MODULE);
  });

  it('sends an empty token header when the cookie is still missing after the refresh', () => {
    service.update('groups', UPDATE_BODY).subscribe();

    httpMock.expectOne('/api/v1/ping').flush({ status: 'ok' });

    const request = httpMock.expectOne('/api/v1/modules/groups');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('');
    request.flush(MODULE);
  });

  it('does not send the PUT when the CSRF refresh fails', () => {
    const errors: unknown[] = [];
    service.update('groups', UPDATE_BODY).subscribe({
      error: (error: unknown) => errors.push(error),
    });

    httpMock
      .expectOne('/api/v1/ping')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    httpMock.expectNone('/api/v1/modules/groups');

    expect(errors).toHaveLength(1);
  });
});
