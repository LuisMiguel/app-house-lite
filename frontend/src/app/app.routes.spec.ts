import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { ApiConfiguration } from './core/api/generated/api-configuration';
import type { MeModuleResponse } from './core/api/generated/models';
import { provideTranslocoTesting } from '../testing/transloco-testing';
import { routes } from './app.routes';

const MODULES: readonly MeModuleResponse[] = [
  { code: 'users', active: true, role: 'ADMIN' },
  { code: 'groups', active: true, role: 'READER' },
  { code: 'modules', active: true, role: 'ADMIN' },
  { code: 'access-logs', active: true, role: 'READER' },
  { code: 'mailbox', active: true, role: 'ADMIN' },
  { code: 'mail-filters', active: true, role: 'READER' },
];

const MODULE_ROUTES: readonly (readonly [string, string])[] = [
  ['/users', 'Users'],
  ['/groups', 'Groups'],
  ['/modules', 'Modules'],
  ['/access-logs', 'Access log'],
  ['/mailbox', 'Mailboxes'],
  ['/mail-filters', 'Mail filters'],
];

describe('app routes', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter(routes, withComponentInputBinding()),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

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

  it('renders the translated home page inside the layout and menu', async () => {
    const harness = await RouterTestingHarness.create();
    const element = await navigate(harness, '/');

    const home = element.querySelector('app-home');
    expect(home?.querySelector('h1')?.textContent?.trim()).toBe('Home');
    expect(home?.textContent).toContain('Welcome to App House Lite');
    expect(home?.textContent).toContain('Select a section from the menu to get started.');
    expect(element.querySelector('nav')?.textContent).toContain('Users');
  });

  it('lazy loads every module route with its placeholder and translated title', async () => {
    const harness = await RouterTestingHarness.create();

    for (const [path, title] of MODULE_ROUTES) {
      const element = await navigate(harness, path);
      const placeholder = element.querySelector('app-module-placeholder');
      expect(placeholder?.querySelector('h1')?.textContent?.trim(), path).toBe(title);
      expect(placeholder?.textContent, path).toContain('This section will be available soon.');
    }
  });

  it('declares mailbox and mail-filters as parent routes for future child screens', () => {
    const layoutRoute = routes[0];
    const mailbox = layoutRoute?.children?.find((route) => route.path === 'mailbox');
    const mailFilters = layoutRoute?.children?.find((route) => route.path === 'mail-filters');

    expect(mailbox?.children).toEqual([]);
    expect(mailFilters?.children).toEqual([]);
  });

  it('renders the translated 403 page', async () => {
    const harness = await RouterTestingHarness.create();
    const element = await navigate(harness, '/forbidden');
    const page = element.querySelector('app-forbidden');

    expect(page?.textContent).toContain('403');
    expect(page?.textContent).toContain('Access denied');
    expect(page?.textContent).toContain('You do not have permission');
    expect(page?.querySelector('a')?.getAttribute('href')).toBe('/');
    expect(page?.querySelector('a')?.textContent).toContain('Back to home');
  });

  it('renders the 403 page with the translated state code', async () => {
    const harness = await RouterTestingHarness.create();
    const router = TestBed.inject(Router);

    await router.navigate(['/forbidden'], { state: { code: 'ROLE_EXCEEDS_OWN' } });
    httpMock.match('/api/v1/me/modules').forEach((request) => request.flush(MODULES));
    harness.detectChanges();
    await harness.fixture.whenStable();
    const element = harness.routeNativeElement as HTMLElement;

    expect(element.querySelector('app-forbidden')?.textContent).toContain(
      'Role exceeds own role',
    );
  });

  it('renders the translated 404 page', async () => {
    const harness = await RouterTestingHarness.create();
    const element = await navigate(harness, '/not-found');
    const page = element.querySelector('app-not-found');

    expect(page?.textContent).toContain('404');
    expect(page?.textContent).toContain('Page not found');
    expect(page?.textContent).toContain('Resource not found');
  });

  it('redirects unknown routes to the 404 page', async () => {
    const harness = await RouterTestingHarness.create();
    const element = await navigate(harness, '/definitely-not-a-route');

    expect(TestBed.inject(Router).url).toBe('/not-found');
    expect(element.querySelector('app-not-found')).not.toBeNull();
  });
});
