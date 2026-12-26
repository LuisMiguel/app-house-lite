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

  it('loads visible modules, filters defensive cases and exposes role capabilities', () => {
    const values: (void | undefined)[] = [];
    service.reload().subscribe((value) => values.push(value));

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

  it('stores the error, clears loading and propagates the failure', () => {
    let capturedError: unknown;
    service.load().subscribe({ error: (error: unknown) => (capturedError = error) });

    httpMock
      .expectOne('/api/v1/me/modules')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });

    expect(service.loading()).toBe(false);
    expect(service.error()).not.toBeNull();
    expect((service.error() as { status?: number }).status).toBe(500);
    expect((capturedError as { status?: number }).status).toBe(500);
    expect(service.role('users')).toBe('NO_ACCESS');
  });
});
