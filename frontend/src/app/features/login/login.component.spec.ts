import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import {
  RETURN_URL_STORAGE_KEY,
  saveReturnUrl,
} from '../../core/auth-session/return-url';
import { SessionService } from '../../core/auth-session/session.service';
import { LoginComponent } from './login.component';

const USER = {
  email: 'ada@example.com',
  firstName: 'Ada',
  lastName: 'Lovelace',
};

const ERROR_CASES: readonly (readonly [string, string])[] = [
  ['PENDING', 'Your account is pending approval.'],
  ['REJECTED', 'Your access request has been rejected.'],
  ['DISABLED', 'Your account is disabled.'],
  ['DOMAIN_NOT_ALLOWED', 'Your email domain is not allowed.'],
  ['EMAIL_NOT_VERIFIED', 'Your email address is not verified.'],
  ['ERROR', 'Sign-in could not be completed. Please try again.'],
];

@Component({
  template: '<p class="dummy-home">home</p>',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
class DummyHomeComponent {}

@Component({
  template: '<p class="dummy-users">users</p>',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
class DummyUsersComponent {}

describe('LoginComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'login', component: LoginComponent },
          { path: '', component: DummyHomeComponent },
          { path: 'users', component: DummyUsersComponent },
        ]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    sessionStorage.clear();
  });

  async function flushAnonymous(): Promise<void> {
    httpMock
      .expectOne('/api/v1/auth/me')
      .flush({ code: 'FORBIDDEN' }, { status: 401, statusText: 'Unauthorized' });
  }

  it('renders the translated page and the Google link without alerts by default', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/login');
    await flushAnonymous();
    harness.detectChanges();
    await harness.fixture.whenStable();

    const element = harness.routeNativeElement as HTMLElement;
    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Sign in');
    expect(element.textContent).toContain(
      'Sign in with your Google account to access App House Lite.',
    );
    const link = element.querySelector<HTMLAnchorElement>(
      'a[href="/oauth2/authorization/google"]',
    );
    expect(link?.textContent?.trim()).toBe('Sign in with Google');
    expect(element.querySelector('[role="alert"]')).toBeNull();
  });

  it('maps known query error codes to translated alerts and unknown codes to the generic one', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/login');
    await flushAnonymous();
    harness.detectChanges();
    await harness.fixture.whenStable();

    const alertText = (): string | null =>
      (harness.routeNativeElement as HTMLElement)
        .querySelector('[role="alert"]')
        ?.textContent?.trim() ?? null;

    for (const [code, message] of ERROR_CASES) {
      await harness.navigateByUrl(`/login?error=${code}`);
      harness.detectChanges();
      await harness.fixture.whenStable();
      expect(alertText(), code).toBe(message);
    }

    await harness.navigateByUrl('/login?error=UNKNOWN');
    harness.detectChanges();
    await harness.fixture.whenStable();
    expect(alertText()).toBe('Sign-in failed. Please try again.');

    await harness.navigateByUrl('/login?error=');
    harness.detectChanges();
    await harness.fixture.whenStable();
    expect(alertText()).toBe('Sign-in failed. Please try again.');

    await harness.navigateByUrl('/login');
    harness.detectChanges();
    await harness.fixture.whenStable();
    expect(alertText()).toBeNull();

    expect(TestBed.inject(SessionService).status()).toBe('anonymous');
    expect(TestBed.inject(Router).url).toBe('/login');
  });

  it('shows the expired session notice when a 401 closes an authenticated session', async () => {
    const harness = await RouterTestingHarness.create();
    const router = TestBed.inject(Router);
    await harness.navigateByUrl('/login');
    httpMock.expectOne('/api/v1/auth/me').flush(USER);
    harness.detectChanges();
    await harness.fixture.whenStable();
    harness.detectChanges();
    expect(router.url).toBe('/');

    TestBed.inject(SessionService).handleUnauthorized();
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(router.url).toBe('/login');
    const element = harness.routeNativeElement as HTMLElement;
    const alerts = [...element.querySelectorAll('[role="alert"]')].map((alert) =>
      alert.textContent?.trim(),
    );
    expect(alerts).toEqual(['Your session has expired. Please sign in again.']);
    expect(
      element.querySelector('a[href="/oauth2/authorization/google"]'),
    ).not.toBeNull();
  });

  it('redirects authenticated users to the pending internal return URL and consumes it', async () => {
    saveReturnUrl('/users');
    const harness = await RouterTestingHarness.create();
    const router = TestBed.inject(Router);
    await harness.navigateByUrl('/login?error=PENDING');
    httpMock.expectOne('/api/v1/auth/me').flush(USER);
    harness.detectChanges();
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(router.url).toBe('/users');
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
    const element = harness.routeNativeElement as HTMLElement;
    expect(element.querySelector('a[href="/oauth2/authorization/google"]')).toBeNull();
  });

  it('redirects authenticated users without a pending return to the home page', async () => {
    const harness = await RouterTestingHarness.create();
    const router = TestBed.inject(Router);
    await harness.navigateByUrl('/login');
    httpMock.expectOne('/api/v1/auth/me').flush(USER);
    harness.detectChanges();
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(router.url).toBe('/');
    const element = harness.routeNativeElement as HTMLElement;
    expect(element.querySelector('a[href="/oauth2/authorization/google"]')).toBeNull();
  });
});
