import { DOCUMENT } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal, type WritableSignal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { NavigationEnd, Router } from '@angular/router';
import { Subject } from 'rxjs';

import { ApiConfiguration } from '../api/generated/api-configuration';
import { AccessService } from '../access.service';
import { SessionService, type SessionStatus } from '../auth-session/session.service';
import { SKIP_ERROR_INTERCEPTOR } from '../errors/error-context';
import {
  PENDING_USERS_REFRESH_INTERVAL_MS,
  PendingUsersService,
} from './pending-users.service';

describe('PendingUsersService', () => {
  let service: PendingUsersService;
  let httpMock: HttpTestingController;
  let document: Document;
  let routerEvents: Subject<NavigationEnd>;
  let sessionStatus: WritableSignal<SessionStatus>;
  let canRead: ReturnType<typeof vi.fn>;

  function setVisibility(state: DocumentVisibilityState): void {
    Object.defineProperty(document, 'visibilityState', {
      configurable: true,
      get: () => state,
    });
    document.dispatchEvent(new Event('visibilitychange'));
  }

  beforeEach(() => {
    vi.useFakeTimers();
    routerEvents = new Subject<NavigationEnd>();
    sessionStatus = signal<SessionStatus>('authenticated');
    canRead = vi.fn((code: string) => code === 'users');
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: Router, useValue: { events: routerEvents.asObservable() } },
        {
          provide: SessionService,
          useValue: { status: sessionStatus.asReadonly() },
        },
        { provide: AccessService, useValue: { canRead } },
      ],
    });
    service = TestBed.inject(PendingUsersService);
    httpMock = TestBed.inject(HttpTestingController);
    document = TestBed.inject(DOCUMENT);
    Object.defineProperty(document, 'visibilityState', {
      configurable: true,
      get: () => 'visible',
    });
  });

  afterEach(() => {
    service?.stop();
    httpMock?.verify();
    vi.useRealTimers();
  });

  it('loads the pending count on refresh and exposes it as a signal', () => {
    expect(service.count()).toBeNull();
    service.refresh().subscribe();

    const request = httpMock.expectOne('/api/v1/users/pending-count');
    expect(request.request.method).toBe('GET');
    expect(request.request.context.get(SKIP_ERROR_INTERCEPTOR)).toBe(true);
    request.flush({ count: 3 });

    expect(service.count()).toBe(3);
  });

  it('does not query when the session is not authenticated or lacks users access', () => {
    sessionStatus.set('anonymous');
    service.refresh().subscribe();
    httpMock.expectNone('/api/v1/users/pending-count');
    expect(service.count()).toBeNull();

    sessionStatus.set('authenticated');
    canRead.mockReturnValue(false);
    service.refresh().subscribe();
    httpMock.expectNone('/api/v1/users/pending-count');
    expect(service.count()).toBeNull();
    expect(canRead).toHaveBeenCalledWith('users');
  });

  it('clears the count when access is no longer available', () => {
    service.refresh().subscribe();
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 5 });
    expect(service.count()).toBe(5);

    canRead.mockReturnValue(false);
    service.refresh().subscribe();
    httpMock.expectNone('/api/v1/users/pending-count');
    expect(service.count()).toBeNull();
  });

  it('keeps the last value when the request fails', () => {
    service.refresh().subscribe();
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 2 });
    expect(service.count()).toBe(2);

    const errors: unknown[] = [];
    service.refresh().subscribe({ error: (error: unknown) => errors.push(error) });
    httpMock
      .expectOne('/api/v1/users/pending-count')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });

    expect(service.count()).toBe(2);
    expect(errors).toEqual([]);
  });

  it('is single-flight while a request is in flight', () => {
    const values: number[] = [];
    service.refresh().subscribe(() => values.push(1));
    service.refresh().subscribe(() => values.push(2));

    const requests = httpMock.match('/api/v1/users/pending-count');
    expect(requests).toHaveLength(1);
    requests[0]?.flush({ count: 4 });

    expect(values).toEqual([1, 2]);
    expect(service.count()).toBe(4);
  });

  it('refreshes on start, navigation and every 60 seconds while visible', () => {
    service.start();

    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 1 });

    routerEvents.next(new NavigationEnd(1, '/mantenimiento/usuarios', '/mantenimiento/usuarios'));
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 2 });
    expect(service.count()).toBe(2);

    vi.advanceTimersByTime(PENDING_USERS_REFRESH_INTERVAL_MS - 1);
    httpMock.expectNone('/api/v1/users/pending-count');
    vi.advanceTimersByTime(1);
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 3 });
    expect(service.count()).toBe(3);
  });

  it('does not poll while the tab is hidden and refreshes once when visible again', () => {
    service.start();
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 1 });

    Object.defineProperty(document, 'visibilityState', {
      configurable: true,
      get: () => 'hidden',
    });
    vi.advanceTimersByTime(PENDING_USERS_REFRESH_INTERVAL_MS * 2);
    httpMock.expectNone('/api/v1/users/pending-count');

    document.dispatchEvent(new Event('visibilitychange'));
    httpMock.expectNone('/api/v1/users/pending-count');

    setVisibility('visible');
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 2 });
    expect(service.count()).toBe(2);
  });

  it('stops timers, navigation and visibility listeners on stop', () => {
    service.start();
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 1 });
    expect(service.count()).toBe(1);

    service.stop();
    expect(service.count()).toBeNull();

    vi.advanceTimersByTime(PENDING_USERS_REFRESH_INTERVAL_MS * 2);
    httpMock.expectNone('/api/v1/users/pending-count');

    routerEvents.next(new NavigationEnd(1, '/a', '/a'));
    httpMock.expectNone('/api/v1/users/pending-count');

    setVisibility('visible');
    httpMock.expectNone('/api/v1/users/pending-count');
  });

  it('ignores duplicate start calls', () => {
    service.start();
    service.start();
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 1 });

    vi.advanceTimersByTime(PENDING_USERS_REFRESH_INTERVAL_MS);
    httpMock.expectOne('/api/v1/users/pending-count').flush({ count: 2 });
    expect(service.count()).toBe(2);
  });
});
