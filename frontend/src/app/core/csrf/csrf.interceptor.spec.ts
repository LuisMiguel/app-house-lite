import { DOCUMENT } from '@angular/common';
import {
  HttpClient,
  HttpErrorResponse,
  HttpHeaders,
  provideHttpClient,
  withInterceptors,
  withNoXsrfProtection,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { NotificationService } from '../errors/notification.service';
import { csrfInterceptor } from './csrf.interceptor';
import { CSRF_REFRESH_URL } from './csrf-token.service';

function errorBody(code: string) {
  return {
    status: 403,
    code,
    message: 'mensaje interno del backend que no debe mostrarse',
    details: [],
    fieldErrors: [],
    timestamp: '2026-12-26T10:00:00Z',
    path: '/api/v1/users',
  };
}

describe('csrfInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let document: Document;
  let notifications: { showErrorCode: ReturnType<typeof vi.fn>; showErrorKey: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    notifications = { showErrorCode: vi.fn(), showErrorKey: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([csrfInterceptor]), withNoXsrfProtection()),
        provideHttpClientTesting(),
        { provide: NotificationService, useValue: notifications },
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    document = TestBed.inject(DOCUMENT);
    document.cookie = 'XSRF-TOKEN=abc; path=/';
  });

  afterEach(() => {
    httpMock.verify();
    document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
  });

  function send(method: 'POST' | 'PUT' | 'PATCH' | 'DELETE', url = '/api/v1/users'): void {
    http.request(method, url, { body: {} }).subscribe({ error: () => undefined });
  }

  it.each(['POST', 'PUT', 'PATCH', 'DELETE'] as const)(
    'adds X-XSRF-TOKEN to %s requests under /api/v1/',
    (method) => {
      send(method);

      const request = httpMock.expectOne('/api/v1/users');
      expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('abc');
      request.flush({});
    },
  );

  it('does not add the header to safe methods, other paths or cross-origin requests', () => {
    http.get('/api/v1/users').subscribe();
    http.post('/other/path', {}).subscribe();
    http.post('http://other.example/api/v1/users', {}).subscribe();

    const safeRequest = httpMock.expectOne('/api/v1/users');
    expect(safeRequest.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    safeRequest.flush({});

    const otherPathRequest = httpMock.expectOne('/other/path');
    expect(otherPathRequest.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    otherPathRequest.flush({});

    const crossOriginRequest = httpMock.expectOne('http://other.example/api/v1/users');
    expect(crossOriginRequest.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    crossOriginRequest.flush({});
  });

  it('keeps an existing X-XSRF-TOKEN header', () => {
    http
      .post('/api/v1/users', {}, { headers: new HttpHeaders({ 'X-XSRF-TOKEN': 'explicit' }) })
      .subscribe();

    const request = httpMock.expectOne('/api/v1/users');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('explicit');
    request.flush({});
  });

  it('sends the request without the header when the cookie is missing', () => {
    document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
    send('POST');

    const request = httpMock.expectOne('/api/v1/users');
    expect(request.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    request.flush({});
  });

  it('refreshes the token, notifies once and does not retry after 403 CSRF_TOKEN_INVALID', () => {
    let capturedError: unknown;
    http
      .post('/api/v1/users', {})
      .subscribe({ error: (error: unknown) => (capturedError = error) });

    httpMock
      .expectOne('/api/v1/users')
      .flush(errorBody('CSRF_TOKEN_INVALID'), { status: 403, statusText: 'Forbidden' });

    expect(capturedError).toBeInstanceOf(HttpErrorResponse);
    expect((capturedError as HttpErrorResponse).status).toBe(403);
    expect(notifications.showErrorCode).toHaveBeenCalledTimes(1);
    expect(notifications.showErrorCode).toHaveBeenCalledWith('CSRF_TOKEN_INVALID');

    const refresh = httpMock.expectOne(CSRF_REFRESH_URL);
    expect(refresh.request.method).toBe('GET');
    refresh.flush({ status: 'ok' });
  });

  it('shares a single refresh when two requests receive 403 CSRF_TOKEN_INVALID', () => {
    http.post('/api/v1/users', {}).subscribe({ error: () => undefined });
    http.put('/api/v1/users/1', {}).subscribe({ error: () => undefined });

    httpMock
      .match('/api/v1/users')
      .forEach((request) =>
        request.flush(errorBody('CSRF_TOKEN_INVALID'), { status: 403, statusText: 'Forbidden' }),
      );
    httpMock
      .match('/api/v1/users/1')
      .forEach((request) =>
        request.flush(errorBody('CSRF_TOKEN_INVALID'), { status: 403, statusText: 'Forbidden' }),
      );

    httpMock.expectOne(CSRF_REFRESH_URL).flush({ status: 'ok' });
    expect(notifications.showErrorCode).toHaveBeenCalledTimes(2);
  });

  it('propagates other 403 codes without refreshing or notifying', () => {
    let capturedError: unknown;
    send('POST');
    httpMock
      .expectOne('/api/v1/users')
      .flush(errorBody('FORBIDDEN'), { status: 403, statusText: 'Forbidden' });
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
    httpMock.expectNone(CSRF_REFRESH_URL);

    http.post('/api/v1/users', {}).subscribe({ error: (error: unknown) => (capturedError = error) });
    httpMock
      .expectOne('/api/v1/users')
      .flush(errorBody('FORBIDDEN'), { status: 403, statusText: 'Forbidden' });
    expect((capturedError as HttpErrorResponse).error).toMatchObject({ code: 'FORBIDDEN' });
  });

  it('propagates non-CSRF errors unchanged', () => {
    let capturedError: unknown;
    http
      .post('/api/v1/users', {})
      .subscribe({ error: (error: unknown) => (capturedError = error) });

    httpMock
      .expectOne('/api/v1/users')
      .flush({ code: 'VALIDATION_ERROR' }, { status: 400, statusText: 'Bad Request' });

    expect((capturedError as HttpErrorResponse).status).toBe(400);
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
  });
});
