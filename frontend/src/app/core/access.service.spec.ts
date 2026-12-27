import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from './api/generated/api-configuration';
import { AccessService } from './access.service';

describe('AccessService', () => {
  let service: AccessService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
      ],
    });
    service = TestBed.inject(AccessService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('starts with no modules and returns NO_ACCESS and no capabilities', () => {
    expect(service.loading()).toBe(false);
    expect(service.error()).toBeNull();
    expect(service.role('users')).toBe('NO_ACCESS');
    expect(service.canRead('users')).toBe(false);
    expect(service.canWrite('users')).toBe(false);
  });

  it('loads visible modules on ensureLoaded, filters defensive cases and exposes role capabilities', () => {
    const values: (void | undefined)[] = [];
    service.ensureLoaded().subscribe((value) => values.push(value));

    expect(service.loading()).toBe(true);
    const request = httpMock.expectOne('/api/v1/me/modules');
    expect(request.request.method).toBe('GET');

    request.flush([
      { code: 'users', name: 'Users', active: true, role: 'ADMIN' },
      { code: 'groups', name: 'Groups', active: true, role: 'READER' },
      { code: 'modules', name: 'Modules', active: false, role: 'ADMIN' },
      { code: 'mailbox', name: 'Mailbox', active: true, role: 'NO_ACCESS' },
      { code: 'access-logs', name: 'Access logs', role: 'ADMIN' },
      { code: 'mail-filters', name: 'Mail filters', active: true, role: 'ADMIN' },
      { code: '', name: 'Empty', active: true, role: 'ADMIN' },
      { code: 'unknown-role', name: 'Unknown', active: true, role: 'OWNER' },
    ]);

    expect(service.loading()).toBe(false);
    expect(service.error()).toBeNull();
    expect(service.role('users')).toBe('ADMIN');
    expect(service.role('groups')).toBe('READER');
    expect(service.role('modules')).toBe('NO_ACCESS');
    expect(service.role('mailbox')).toBe('NO_ACCESS');
    expect(service.role('access-logs')).toBe('NO_ACCESS');
    expect(service.role('unknown-role')).toBe('NO_ACCESS');
    expect(service.role('not-listed')).toBe('NO_ACCESS');
    expect(service.canRead('users')).toBe(true);
    expect(service.canWrite('users')).toBe(true);
    expect(service.canRead('groups')).toBe(true);
    expect(service.canWrite('groups')).toBe(false);
    expect(service.canRead('modules')).toBe(false);
    expect(service.canWrite('mail-filters')).toBe(true);
    expect(service.roles().get('mail-filters')).toBe('ADMIN');
    expect([...service.roles().keys()].sort()).toEqual(['groups', 'mail-filters', 'users']);
    expect(values).toHaveLength(1);
  });

  it('caches the loaded modules and returns immediately on later ensureLoaded calls', () => {
    service.ensureLoaded().subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'ADMIN' }]);

    let completed = false;
    service.ensureLoaded().subscribe(() => {
      completed = true;
    });

    httpMock.expectNone('/api/v1/me/modules');
    expect(completed).toBe(true);
    expect(service.canRead('users')).toBe(true);
  });

  it('shares a single in-flight request between concurrent ensureLoaded calls', () => {
    const first: unknown[] = [];
    const second: unknown[] = [];
    service.ensureLoaded().subscribe((value) => first.push(value));
    service.ensureLoaded().subscribe((value) => second.push(value));

    const requests = httpMock.match('/api/v1/me/modules');
    expect(requests).toHaveLength(1);
    requests[0]?.flush([{ code: 'users', active: true, role: 'READER' }]);

    expect(first).toHaveLength(1);
    expect(second).toHaveLength(1);
    expect(service.role('users')).toBe('READER');
  });

  it('stores the error, clears loading and allows retrying after a failure', () => {
    const errors: unknown[] = [];
    service.ensureLoaded().subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne('/api/v1/me/modules')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });

    expect(service.loading()).toBe(false);
    expect(service.error()).not.toBeNull();
    expect((service.error() as { status?: number }).status).toBe(500);
    expect(errors).toHaveLength(1);
    expect(service.role('users')).toBe('NO_ACCESS');

    service.ensureLoaded().subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'READER' }]);
    expect(service.error()).toBeNull();
    expect(service.role('users')).toBe('READER');
  });

  it('reloads the modules and replaces previous roles', () => {
    service.reload().subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'READER' }]);
    expect(service.role('users')).toBe('READER');
    expect(service.canWrite('users')).toBe(false);

    service.reload().subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'ADMIN' }]);

    expect(service.role('users')).toBe('ADMIN');
    expect(service.canWrite('users')).toBe(true);
  });

  it('forces a new request on reload even when modules are already cached', () => {
    service.ensureLoaded().subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'READER' }]);

    service.reload().subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'ADMIN' }]);

    expect(service.role('users')).toBe('ADMIN');
  });

  it('keeps previous roles when reload fails and allows reloading again', () => {
    service.ensureLoaded().subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'READER' }]);

    const errors: unknown[] = [];
    service.reload().subscribe({ error: (error: unknown) => errors.push(error) });
    expect(service.loading()).toBe(true);
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });

    expect(service.role('users')).toBe('READER');
    expect(service.loading()).toBe(false);
    expect(service.error()).not.toBeNull();
    expect(errors).toHaveLength(1);

    service.reload().subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'ADMIN' }]);
    expect(service.role('users')).toBe('ADMIN');
  });

  it('reset clears state and cache so modules are requested again', () => {
    service.ensureLoaded().subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'ADMIN' }]);
    expect(service.role('users')).toBe('ADMIN');

    service.reset();

    expect(service.role('users')).toBe('NO_ACCESS');
    expect(service.roles().size).toBe(0);
    expect(service.loading()).toBe(false);
    expect(service.error()).toBeNull();

    service.ensureLoaded().subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'READER' }]);
    expect(service.role('users')).toBe('READER');
  });

  it('ignores an in-flight response that settles after reset', () => {
    service.ensureLoaded().subscribe();
    const staleRequest = httpMock.expectOne('/api/v1/me/modules');

    service.reset();
    staleRequest.flush([{ code: 'users', active: true, role: 'ADMIN' }]);

    expect(service.role('users')).toBe('NO_ACCESS');
    expect(service.roles().size).toBe(0);
    expect(service.loading()).toBe(false);
  });
});
