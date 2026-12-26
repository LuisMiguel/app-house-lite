import { DOCUMENT } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { SKIP_ERROR_INTERCEPTOR } from '../errors/error-context';
import { SKIP_CSRF_INTERCEPTOR } from './csrf-context';
import { CSRF_REFRESH_URL, CsrfTokenService } from './csrf-token.service';

function clearCsrfCookie(document: Document): void {
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
}

describe('CsrfTokenService', () => {
  let service: CsrfTokenService;
  let httpMock: HttpTestingController;
  let document: Document;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(CsrfTokenService);
    httpMock = TestBed.inject(HttpTestingController);
    document = TestBed.inject(DOCUMENT);
    clearCsrfCookie(document);
  });

  afterEach(() => {
    httpMock.verify();
    clearCsrfCookie(document);
  });

  it('reads the XSRF-TOKEN cookie among other cookies', () => {
    document.cookie = 'other=1; path=/';
    document.cookie = 'XSRF-TOKEN=token-123; path=/';

    expect(service.getToken()).toBe('token-123');
  });

  it('returns null when the cookie is missing, empty or malformed', () => {
    expect(service.getToken()).toBeNull();

    document.cookie = 'XSRF-TOKEN=; path=/';
    expect(service.getToken()).toBeNull();

    document.cookie = 'broken-cookie; path=/';
    expect(service.getToken()).toBeNull();
  });

  it('requests /api/v1/ping with both interceptors skipped', () => {
    const results: (void | undefined)[] = [];
    service.refresh().subscribe((value) => results.push(value));

    const request = httpMock.expectOne(CSRF_REFRESH_URL);
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(SKIP_CSRF_INTERCEPTOR)).toBe(true);
    expect(request.request.context.get(SKIP_ERROR_INTERCEPTOR)).toBe(true);
    request.flush({ status: 'ok' });

    expect(results).toHaveLength(1);
  });

  it('shares a single in-flight refresh request and clears it when finished', () => {
    const firstValues: (void | undefined)[] = [];
    const secondValues: (void | undefined)[] = [];

    const first$ = service.refresh();
    const second$ = service.refresh();
    expect(first$).toBe(second$);
    first$.subscribe((value) => firstValues.push(value));
    second$.subscribe((value) => secondValues.push(value));

    const request = httpMock.expectOne(CSRF_REFRESH_URL);
    request.flush({ status: 'ok' });
    expect(firstValues).toHaveLength(1);
    expect(secondValues).toHaveLength(1);

    service.refresh().subscribe();
    httpMock.expectOne(CSRF_REFRESH_URL).flush({ status: 'ok' });
  });

  it('resets the in-flight refresh when the request fails', () => {
    const errors: unknown[] = [];
    service.refresh().subscribe({ error: (error: unknown) => errors.push(error) });

    httpMock
      .expectOne(CSRF_REFRESH_URL)
      .flush('failure', { status: 500, statusText: 'Server Error' });
    expect(errors).toHaveLength(1);

    service.refresh().subscribe();
    httpMock.expectOne(CSRF_REFRESH_URL).flush({ status: 'ok' });
  });
});
