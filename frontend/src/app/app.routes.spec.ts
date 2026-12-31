import { signal } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { ApiConfiguration } from './core/api/generated/api-configuration';
import type { MeModuleResponse } from './core/api/generated/models';
import { AccessService } from './core/access.service';
import { authGuard } from './core/auth-session/auth.guard';
import { RETURN_URL_STORAGE_KEY } from './core/auth-session/return-url';
import { SessionService } from './core/auth-session/session.service';
import { errorInterceptor } from './core/errors/error.interceptor';
import { PendingUsersService } from './core/users-pending/pending-users.service';
import { provideTranslocoTesting } from '../testing/transloco-testing';
import { routes } from './app.routes';

const USER = {
  email: 'ada@example.com',
  firstName: 'Ada',
  lastName: 'Lovelace',
};

const MODULES: readonly MeModuleResponse[] = [
  { code: 'users', active: true, role: 'ADMIN' },
  { code: 'groups', active: true, role: 'READER' },
  { code: 'modules', active: true, role: 'ADMIN' },
  { code: 'access-logs', active: true, role: 'READER' },
  { code: 'mailbox', active: true, role: 'ADMIN' },
  { code: 'mail-filters', active: true, role: 'READER' },
  { code: 'invoices', active: true, role: 'READER' },
];

describe('app routes', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter(routes, withComponentInputBinding()),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        {
          provide: PendingUsersService,
          useValue: { count: signal<number | null>(null), start: vi.fn(), stop: vi.fn() },
        },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
    sessionStorage.clear();
  });

  function authenticate(): void {
    TestBed.inject(SessionService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/auth/me').flush(USER);
  }

  function makeAnonymous(): void {
    TestBed.inject(SessionService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/auth/me')
      .flush({ code: 'FORBIDDEN' }, { status: 401, statusText: 'Unauthorized' });
  }

  async function navigate(
    harness: RouterTestingHarness,
    url: string,
  ): Promise<HTMLElement> {
    await harness.navigateByUrl(url);
    httpMock.match('/api/v1/me/modules').forEach((request) => request.flush(MODULES));
    harness.detectChanges();
    await harness.fixture.whenStable();
    return harness.routeNativeElement as HTMLElement;
  }

  it('protects the layout route with authGuard and keeps login and error pages public', () => {
    const layoutRoute = routes.find((route) => route.path === '');
    expect(layoutRoute?.canActivate).toEqual([authGuard]);

    const publicRoutes = routes.filter((route) =>
      ['login', 'forbidden', 'not-found'].includes(route.path ?? ''),
    );
    expect(publicRoutes.map((route) => route.path)).toEqual(['login', 'forbidden', 'not-found']);
    for (const route of publicRoutes) {
      expect(route.canActivate).toBeUndefined();
      expect(route.children).toBeUndefined();
    }

    expect(routes.at(-1)).toEqual({ path: '**', redirectTo: '/not-found' });
  });

  it('renders the translated home page inside the layout and menu', async () => {
    authenticate();
    const harness = await RouterTestingHarness.create();
    const element = await navigate(harness, '/');

    const home = element.querySelector('app-home');
    expect(home?.querySelector('h1')?.textContent?.trim()).toBe('Home');
    expect(home?.textContent).toContain('Welcome to App House Lite');
    expect(home?.textContent).toContain('Select a section from the menu to get started.');
    expect(element.querySelector('nav')?.textContent).toContain('Users');
  });

  it('removes the legacy /mailbox placeholder and the top-level mail-filters placeholder', () => {
    const layoutRoute = routes.find((route) => route.path === '');
    const mailbox = layoutRoute?.children?.find((route) => route.path === 'mailbox');
    const mailFilters = layoutRoute?.children?.find((route) => route.path === 'mail-filters');

    expect(mailbox).toBeUndefined();
    expect(mailFilters).toBeUndefined();
  });

  it('declares the mantenimiento parent with guarded lazy modules children and no placeholder', () => {
    const layoutRoute = routes.find((route) => route.path === '');
    const maintenance = layoutRoute?.children?.find((route) => route.path === 'mantenimiento');

    expect(maintenance?.component).toBeUndefined();
    expect(maintenance?.loadComponent).toBeUndefined();
    const children = maintenance?.children ?? [];
    expect(children.map((route) => route.path)).toEqual([
      'modulos',
      'modulos/:code',
      'grupos',
      'usuarios',
      'usuarios/:id',
      'registros',
      'correo',
      'correo/mensajes',
      'filtros',
      'filtros/:id/ejecuciones',
      'facturas',
      'facturas/:id',
    ]);
    for (const child of children) {
      expect(child.loadComponent).toBeTypeOf('function');
      expect(child.canActivate).toHaveLength(1);
      expect(child.canActivate?.[0]).toBeTypeOf('function');
    }
    expect(children.find((route) => route.path === 'correo')?.pathMatch).toBe('full');
    expect(children.find((route) => route.path === 'correo/mensajes')?.pathMatch).toBe('full');
    expect(children.find((route) => route.path === 'filtros')?.pathMatch).toBe('full');
    expect(children.find((route) => route.path === 'facturas')?.pathMatch).toBe('full');
    expect(layoutRoute?.children?.some((route) => route.path === 'modules')).toBe(false);
  });

  it('renders the modules list page for an authorized user', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/modulos');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/modules').flush([
      { id: 1, code: 'users', name: 'Users', description: 'Users module', active: true, version: 1 },
    ]);
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/modulos');
    expect(element.querySelector('app-modules-list')).not.toBeNull();
    expect(element.textContent).toContain('Users module');
  });

  it('renders the groups page for an authorized user on /mantenimiento/grupos', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/grupos');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/groups/tree').flush([
      {
        id: 1,
        name: 'Root',
        description: 'Root group',
        createdAt: '2026-01-01T00:00:00Z',
        version: 1,
        children: [],
      },
    ]);
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/grupos');
    expect(element.querySelector('app-groups-page')).not.toBeNull();
    expect(element.textContent).toContain('Root');
  });

  it('redirects to /forbidden when the user cannot read the groups module', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'groups', active: true, role: 'NO_ACCESS' }]);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/grupos');
    harness.detectChanges();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/forbidden');
    expect((harness.routeNativeElement as HTMLElement).matches('app-forbidden')).toBe(true);
    httpMock.expectNone('/api/v1/groups/tree');
  });

  it('no longer serves the /groups placeholder route', async () => {
    authenticate();
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/groups');
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/not-found');
    expect(element.querySelector('app-module-placeholder')).toBeNull();
    expect(element.matches('app-not-found')).toBe(true);
  });

  it('no longer serves the legacy /users placeholder route', async () => {
    authenticate();
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/users');
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/not-found');
    expect(element.querySelector('app-module-placeholder')).toBeNull();
    expect(element.matches('app-not-found')).toBe(true);
  });

  it('renders the users page for an authorized user on /mantenimiento/usuarios', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/usuarios');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/groups/tree').flush([
      {
        id: 1,
        name: 'Root',
        description: 'Root group',
        createdAt: '2026-01-01T00:00:00Z',
        version: 1,
        children: [],
      },
    ]);
    httpMock.expectOne('/api/v1/users?page=0&size=20').flush({
      content: [
        {
          id: 7,
          email: 'ada@example.com',
          firstName: 'Ada',
          lastName: 'Lovelace',
          status: 'PENDING',
          version: 1,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/usuarios');
    expect(element.querySelector('app-users-page')).not.toBeNull();
    expect(element.textContent).toContain('ada@example.com');
  });

  it('redirects to /forbidden when the user cannot read users', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'NO_ACCESS' }]);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/usuarios');
    harness.detectChanges();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/forbidden');
    expect((harness.routeNativeElement as HTMLElement).matches('app-forbidden')).toBe(true);
    httpMock.expectNone('/api/v1/users?page=0&size=20');
  });

  it('renders the user detail page for an authorized user with route id binding', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/usuarios/7');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/groups/tree').flush([]);
    httpMock.expectOne('/api/v1/users/7').flush({
      id: 7,
      email: 'ada@example.com',
      firstName: 'Ada',
      lastName: 'Lovelace',
      status: 'APPROVED',
      version: 2,
      modules: [],
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/usuarios/7');
    expect(element.querySelector('app-user-detail')).not.toBeNull();
    expect(element.textContent).toContain('ada@example.com');
  });

  it('renders the module detail page for an authorized user', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/modulos/users');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/modules/users').flush({
      id: 1,
      code: 'users',
      name: 'Users',
      description: 'Users module',
      active: true,
      version: 1,
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/modulos/users');
    expect(element.querySelector('app-module-detail')).not.toBeNull();
    expect(
      element.querySelector<HTMLInputElement>('input[formcontrolname="name"]')?.value,
    ).toBe('Users');
    expect(element.querySelector<HTMLInputElement>('input[readonly]')?.value).toBe('users');
  });

  it('redirects to /forbidden when the user cannot read the modules module', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'modules', active: true, role: 'NO_ACCESS' }]);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/modulos');
    harness.detectChanges();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/forbidden');
    expect((harness.routeNativeElement as HTMLElement).matches('app-forbidden')).toBe(true);
    httpMock.expectNone('/api/v1/modules');
  });

  it('renders the logs page for an authorized user on /mantenimiento/registros', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/registros');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/access-logs?page=0&size=20').flush({
      content: [
        {
          id: 1,
          userId: 5,
          email: 'ada@example.com',
          type: 'LOGIN_OK',
          occurredAt: '2026-01-15T10:30:00.000Z',
          ip: '10.0.0.1',
          userAgent: 'Test agent',
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/registros');
    expect(element.querySelector('app-logs-page')).not.toBeNull();
    expect(element.textContent).toContain('Logs');
    expect(element.textContent).toContain('ada@example.com');
  });

  it('redirects to /forbidden when the user cannot read access-logs', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'access-logs', active: true, role: 'NO_ACCESS' }]);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/registros');
    harness.detectChanges();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/forbidden');
    expect((harness.routeNativeElement as HTMLElement).matches('app-forbidden')).toBe(true);
    httpMock.expectNone('/api/v1/access-logs?page=0&size=20');
  });

  it('no longer serves the legacy /access-logs placeholder route', async () => {
    authenticate();
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/access-logs');
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/not-found');
    expect(element.querySelector('app-module-placeholder')).toBeNull();
    expect(element.matches('app-not-found')).toBe(true);
  });

  it('no longer serves the legacy /mailbox placeholder route', async () => {
    authenticate();
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mailbox');
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/not-found');
    expect(element.querySelector('app-module-placeholder')).toBeNull();
    expect(element.matches('app-not-found')).toBe(true);
  });

  it('renders the mail messages page for an authorized user on /mantenimiento/correo/mensajes', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/correo/mensajes');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=100').flush({
      content: [],
      page: 0,
      size: 100,
      totalElements: 0,
      totalPages: 0,
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/correo/mensajes');
    expect(element.querySelector('app-mail-messages-page')).not.toBeNull();
  });

  it('redirects to /forbidden when the user cannot read mailbox messages', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'mailbox', active: true, role: 'NO_ACCESS' }]);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/correo/mensajes');
    harness.detectChanges();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/forbidden');
    expect((harness.routeNativeElement as HTMLElement).matches('app-forbidden')).toBe(true);
    httpMock.expectNone('/api/v1/mailbox/accounts?page=0&size=100');
  });

  it('renders the mail accounts page for an authorized user on /mantenimiento/correo', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/correo');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/groups/tree').flush([
      {
        id: 1,
        name: 'Root',
        description: 'Root group',
        createdAt: '2026-01-01T00:00:00Z',
        version: 1,
        children: [],
      },
    ]);
    httpMock.expectOne('/api/v1/mailbox/accounts?page=0&size=20').flush({
      content: [
        {
          id: 5,
          name: 'Support',
          email: 'support@example.com',
          groupId: 1,
          status: 'CONNECTED',
          version: 2,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(element.querySelector('app-mail-accounts-page')).not.toBeNull();
    expect(element.textContent).toContain('Mail accounts');
    expect(element.textContent).toContain('support@example.com');
  });

  it('redirects to /forbidden when the user cannot read mailbox', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'mailbox', active: true, role: 'NO_ACCESS' }]);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/correo');
    harness.detectChanges();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/forbidden');
    expect((harness.routeNativeElement as HTMLElement).matches('app-forbidden')).toBe(true);
    httpMock.expectNone('/api/v1/mailbox/accounts?page=0&size=20');
  });

  it('renders the mail filters page for an authorized user on /mantenimiento/filtros', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/filtros');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters/accounts').flush([
      { id: 5, name: 'Support', groupId: 2, groupName: 'Operaciones' },
    ]);
    httpMock.expectOne('/api/v1/mail-filters?page=0&size=20').flush({
      content: [
        {
          id: 9,
          name: 'Facturas',
          description: 'Invoices',
          accountId: 5,
          groupId: 2,
          criteria: { subject: { mode: 'CONTAINS', value: 'factura' } },
          processorCode: 'EXAMPLE_LIGHT_INVOICE',
          periodicityMinutes: 60,
          active: true,
          createdAt: '2026-01-01T00:00:00Z',
          version: 1,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/filtros');
    expect(element.querySelector('app-mail-filters-page')).not.toBeNull();
    expect(element.textContent).toContain('Mail filters');
    expect(element.textContent).toContain('Facturas');
    expect(element.textContent).toContain('Support');
    expect(element.textContent).toContain('Operaciones');
  });

  it('redirects to /forbidden when the user cannot read mail-filters', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'mail-filters', active: true, role: 'NO_ACCESS' }]);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/filtros');
    harness.detectChanges();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/forbidden');
    expect((harness.routeNativeElement as HTMLElement).matches('app-forbidden')).toBe(true);
    httpMock.expectNone('/api/v1/mail-filters/accounts');
    httpMock.expectNone('/api/v1/mail-filters?page=0&size=20');
  });

  it('renders the filter executions page for an authorized user with the route id bound', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/filtros/9/ejecuciones');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/mail-filters/9').flush({
      id: 9,
      name: 'Facturas',
      description: 'Invoices',
      accountId: 5,
      groupId: 2,
      criteria: { subject: { mode: 'CONTAINS', value: 'factura' } },
      processorCode: 'EXAMPLE_LIGHT_INVOICE',
      periodicityMinutes: 60,
      active: true,
      createdAt: '2026-01-01T00:00:00Z',
      version: 1,
    });
    httpMock.expectOne('/api/v1/mail-filters/9/summary').flush({
      lastRunAt: '2026-12-27T09:00:00Z',
      running: false,
      pending: 1,
      processed: 4,
      error: 1,
      failed: 0,
    });
    httpMock.expectOne('/api/v1/mail-filters/9/executions?page=0&size=20').flush({
      content: [
        {
          messageId: 42,
          filterId: 9,
          status: 'ERROR',
          attempts: 2,
          subject: 'Factura 42',
          sender: 'billing@example.com',
          lastError: 'SMTP timeout',
          receivedAt: '2026-12-27T08:00:00Z',
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/filtros/9/ejecuciones');
    expect(element.querySelector('app-filter-executions-page')).not.toBeNull();
    expect(element.textContent).toContain('Filter executions');
    expect(element.textContent).toContain('Facturas');
    expect(element.textContent).toContain('You have read-only access to filter executions.');
  });

  it('redirects to /forbidden when the user cannot read filter executions', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'mail-filters', active: true, role: 'NO_ACCESS' }]);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/filtros/9/ejecuciones');
    harness.detectChanges();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/forbidden');
    expect((harness.routeNativeElement as HTMLElement).matches('app-forbidden')).toBe(true);
    httpMock.expectNone('/api/v1/mail-filters/9');
    httpMock.expectNone('/api/v1/mail-filters/9/summary');
    httpMock.expectNone('/api/v1/mail-filters/9/executions?page=0&size=20');
  });

  it('navigates to /not-found when the executions filter API returns 404', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/filtros/9/ejecuciones');
    harness.detectChanges();
    const filterRequest = httpMock.expectOne('/api/v1/mail-filters/9');
    const summaryRequest = httpMock.expectOne('/api/v1/mail-filters/9/summary');
    const executionsRequest = httpMock.expectOne(
      '/api/v1/mail-filters/9/executions?page=0&size=20',
    );
    filterRequest.flush(
      { code: 'RESOURCE_NOT_FOUND' },
      { status: 404, statusText: 'Not Found' },
    );
    summaryRequest.flush({ running: false });
    executionsRequest.flush({
      content: [],
      page: 0,
      size: 20,
      totalElements: 0,
      totalPages: 0,
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/not-found');
    expect(element.matches('app-not-found')).toBe(true);
  });

  it('renders the invoices page for an authorized user on /mantenimiento/facturas', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/facturas');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/invoices?page=0&size=20').flush({
      content: [
        {
          id: 7,
          supplierCode: 'IBERDROLA',
          invoiceType: 'ELECTRICITY',
          invoiceNumber: '2026-0001',
          issueDate: '2026-01-15',
          billingPeriodStart: '2025-12-01',
          billingPeriodEnd: '2025-12-31',
          totalAmount: 123.45,
          currency: 'EUR',
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/facturas');
    expect(element.querySelector('app-invoices-page')).not.toBeNull();
    expect(element.textContent).toContain('Invoices');
    expect(element.textContent).toContain('2026-0001');
  });

  it('renders the invoice detail page with the route id bound', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/facturas/7');
    harness.detectChanges();
    httpMock.expectOne('/api/v1/invoices/7').flush({
      id: 7,
      supplierCode: 'IBERDROLA',
      invoiceType: 'ELECTRICITY',
      invoiceNumber: '2026-0001',
      issueDate: '2026-01-15',
      totalAmount: 123.45,
      currency: 'EUR',
      lines: [],
    });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/mantenimiento/facturas/7');
    expect(element.querySelector('app-invoice-detail-page')).not.toBeNull();
    expect(element.textContent).toContain('Invoice details');
    expect(element.textContent).toContain('2026-0001');
  });

  it('redirects to /forbidden when the user cannot read invoices', async () => {
    authenticate();
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'invoices', active: true, role: 'NO_ACCESS' }]);

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mantenimiento/facturas');
    harness.detectChanges();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/forbidden');
    expect((harness.routeNativeElement as HTMLElement).matches('app-forbidden')).toBe(true);
    httpMock.expectNone('/api/v1/invoices?page=0&size=20');
  });

  it('no longer serves the legacy /mail-filters placeholder route', async () => {
    authenticate();
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mail-filters');
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(TestBed.inject(Router).url).toBe('/not-found');
    expect(element.querySelector('app-module-placeholder')).toBeNull();
    expect(element.matches('app-not-found')).toBe(true);
  });

  it('redirects anonymous users from protected routes to login and keeps the return URL', async () => {
    makeAnonymous();
    const harness = await RouterTestingHarness.create();
    const element = await navigate(harness, '/mantenimiento/registros');

    expect(TestBed.inject(Router).url).toBe('/login');
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBe('/mantenimiento/registros');
    expect(element.matches('app-login')).toBe(true);
    expect(element.querySelector('app-main-layout')).toBeNull();
  });

  it('renders the public login page with the backend error code', async () => {
    makeAnonymous();
    const harness = await RouterTestingHarness.create();
    const element = await navigate(harness, '/login?error=PENDING');

    expect(element.textContent).toContain('Sign in with Google');
    expect(element.querySelector('a')?.getAttribute('href')).toBe(
      '/oauth2/authorization/google',
    );
    expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'Your account is pending approval.',
    );
  });

  it('renders the translated 403 page without requesting a session', async () => {
    const harness = await RouterTestingHarness.create();
    const element = await navigate(harness, '/forbidden');

    expect(element.matches('app-forbidden')).toBe(true);
    expect(element.textContent).toContain('403');
    expect(element.textContent).toContain('Access denied');
    expect(element.textContent).toContain('You do not have permission');
    expect(element.querySelector('a')?.getAttribute('href')).toBe('/');
    expect(element.querySelector('a')?.textContent).toContain('Back to home');
    expect(element.querySelector('app-main-layout')).toBeNull();
    httpMock.expectNone('/api/v1/auth/me');
    httpMock.expectNone('/api/v1/me/modules');
  });

  it('renders the 403 page with the translated state code', async () => {
    const harness = await RouterTestingHarness.create();
    const router = TestBed.inject(Router);

    await router.navigate(['/forbidden'], { state: { code: 'ROLE_EXCEEDS_OWN' } });
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(element.textContent).toContain('Role exceeds own role');
    httpMock.expectNone('/api/v1/auth/me');
  });

  it('renders the translated 404 page without requesting a session', async () => {
    const harness = await RouterTestingHarness.create();
    const element = await navigate(harness, '/not-found');

    expect(element.matches('app-not-found')).toBe(true);
    expect(element.textContent).toContain('404');
    expect(element.textContent).toContain('Page not found');
    expect(element.textContent).toContain('Resource not found');
    expect(element.querySelector('app-main-layout')).toBeNull();
    httpMock.expectNone('/api/v1/auth/me');
  });

  it('redirects unknown routes to the 404 page', async () => {
    const harness = await RouterTestingHarness.create();
    const element = await navigate(harness, '/definitely-not-a-route');

    expect(TestBed.inject(Router).url).toBe('/not-found');
    expect(element.matches('app-not-found')).toBe(true);
    httpMock.expectNone('/api/v1/auth/me');
  });
});
