import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { EMPTY, firstValueFrom, of, Subject, throwError } from 'rxjs';

import type { MeResponse } from '../api/generated/models/me-response';
import { AuthService } from '../api/generated/services/auth.service';
import { CsrfTokenService } from '../csrf/csrf-token.service';
import { RETURN_URL_STORAGE_KEY, saveReturnUrl } from './return-url';
import { SessionService } from './session.service';

describe('SessionService', () => {
  let service: SessionService;
  let auth: { me: ReturnType<typeof vi.fn>; logout: ReturnType<typeof vi.fn> };
  let csrfToken: { getToken: ReturnType<typeof vi.fn>; refresh: ReturnType<typeof vi.fn> };
  let router: { navigate: ReturnType<typeof vi.fn> };

  const meResponse: MeResponse = {
    email: 'ana@example.com',
    firstName: 'Ana',
    lastName: 'García',
    group: { id: 7, name: 'Administración', version: 1 },
  };

  beforeEach(() => {
    sessionStorage.clear();
    auth = { me: vi.fn(), logout: vi.fn() };
    csrfToken = { getToken: vi.fn(), refresh: vi.fn() };
    router = { navigate: vi.fn().mockResolvedValue(true) };

    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: auth },
        { provide: CsrfTokenService, useValue: csrfToken },
        { provide: Router, useValue: router },
      ],
    });
    service = TestBed.inject(SessionService);
  });

  afterEach(() => {
    sessionStorage.clear();
  });

  it('starts initializing with no user and no expiry notice', () => {
    expect(service.status()).toBe('initializing');
    expect(service.initializing()).toBe(true);
    expect(service.authenticated()).toBe(false);
    expect(service.user()).toBeNull();
    expect(service.expiredNotice()).toBe(false);
    expect(service.displayName()).toBe('');
  });

  it('maps the user and group on 200 and marks the session as authenticated', async () => {
    auth.me.mockReturnValue(of(meResponse));

    await expect(firstValueFrom(service.ensureLoaded())).resolves.toBeUndefined();

    expect(service.status()).toBe('authenticated');
    expect(service.initializing()).toBe(false);
    expect(service.authenticated()).toBe(true);
    expect(service.user()).toEqual({
      email: 'ana@example.com',
      firstName: 'Ana',
      lastName: 'García',
      group: 'Administración',
    });
    expect(service.displayName()).toBe('Ana García');
    expect(service.expiredNotice()).toBe(false);
  });

  it('normalizes missing texts to empty strings and missing group to null', async () => {
    auth.me.mockReturnValue(of({}));

    await firstValueFrom(service.ensureLoaded());

    expect(service.user()).toEqual({
      email: '',
      firstName: '',
      lastName: '',
      group: null,
    });
    expect(service.displayName()).toBe('');
  });

  it('falls back to the email when first and last names are blank', async () => {
    auth.me.mockReturnValue(of({ email: 'ana@example.com', firstName: ' ', lastName: '' }));

    await firstValueFrom(service.ensureLoaded());

    expect(service.displayName()).toBe('ana@example.com');
  });

  it('shares a single in-flight /auth/me request across callers', async () => {
    const response$ = new Subject<MeResponse>();
    auth.me.mockReturnValue(response$);

    const first = firstValueFrom(service.ensureLoaded());
    const second = firstValueFrom(service.ensureLoaded());

    expect(auth.me).toHaveBeenCalledTimes(1);

    response$.next(meResponse);
    response$.complete();

    await expect(first).resolves.toBeUndefined();
    await expect(second).resolves.toBeUndefined();

    await firstValueFrom(service.ensureLoaded());
    expect(auth.me).toHaveBeenCalledTimes(1);
    expect(service.authenticated()).toBe(true);
  });

  it('leaves the session anonymous without notice on a 401 from /auth/me', async () => {
    auth.me.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' })),
    );

    await expect(firstValueFrom(service.ensureLoaded())).resolves.toBeUndefined();

    expect(service.status()).toBe('anonymous');
    expect(service.initializing()).toBe(false);
    expect(service.user()).toBeNull();
    expect(service.expiredNotice()).toBe(false);
  });

  it('leaves the session anonymous on any other load error', async () => {
    auth.me.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500, statusText: 'Server Error' })),
    );

    await expect(firstValueFrom(service.ensureLoaded())).resolves.toBeUndefined();

    expect(service.status()).toBe('anonymous');
    expect(service.initializing()).toBe(false);
    expect(service.user()).toBeNull();
    expect(service.expiredNotice()).toBe(false);
  });

  it('does not stay initializing when the load completes without a response', async () => {
    auth.me.mockReturnValue(EMPTY);

    await expect(firstValueFrom(service.ensureLoaded())).rejects.toThrow();

    expect(service.status()).toBe('anonymous');
    expect(service.initializing()).toBe(false);
  });

  it('handles a 401 on an active session by clearing state, flagging notice and navigating to /login', async () => {
    auth.me.mockReturnValue(of(meResponse));
    await firstValueFrom(service.ensureLoaded());
    saveReturnUrl('/users?page=2');

    service.handleUnauthorized();

    expect(service.status()).toBe('anonymous');
    expect(service.authenticated()).toBe(false);
    expect(service.user()).toBeNull();
    expect(service.expiredNotice()).toBe(true);
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });

  it('ignores a 401 while still initializing', () => {
    service.handleUnauthorized();

    expect(service.status()).toBe('initializing');
    expect(service.expiredNotice()).toBe(false);
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('ignores a 401 while already anonymous', async () => {
    auth.me.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 401 })));
    await firstValueFrom(service.ensureLoaded());

    service.handleUnauthorized();

    expect(service.status()).toBe('anonymous');
    expect(service.expiredNotice()).toBe(false);
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('logs out with the existing CSRF token, clears state and navigates to /login', async () => {
    auth.me.mockReturnValue(of(meResponse));
    await firstValueFrom(service.ensureLoaded());
    csrfToken.getToken.mockReturnValue('token-123');
    auth.logout.mockReturnValue(of(undefined));
    saveReturnUrl('/users?page=2');

    service.logout();

    expect(csrfToken.refresh).not.toHaveBeenCalled();
    expect(auth.logout).toHaveBeenCalledWith({ 'X-XSRF-TOKEN': 'token-123' });
    expect(service.status()).toBe('anonymous');
    expect(service.user()).toBeNull();
    expect(service.expiredNotice()).toBe(false);
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });

  it('refreshes the CSRF token once when it is missing before logout', () => {
    csrfToken.getToken.mockReturnValueOnce(null).mockReturnValue('refreshed-token');
    csrfToken.refresh.mockReturnValue(of(undefined));
    auth.logout.mockReturnValue(of(undefined));

    service.logout();

    expect(csrfToken.refresh).toHaveBeenCalledTimes(1);
    expect(auth.logout).toHaveBeenCalledWith({ 'X-XSRF-TOKEN': 'refreshed-token' });
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });

  it('keeps a single refresh when the token is still missing afterwards', () => {
    csrfToken.getToken.mockReturnValue(null);
    csrfToken.refresh.mockReturnValue(of(undefined));
    auth.logout.mockReturnValue(of(undefined));

    service.logout();

    expect(csrfToken.refresh).toHaveBeenCalledTimes(1);
    expect(auth.logout).toHaveBeenCalledWith({ 'X-XSRF-TOKEN': '' });
  });

  it('clears local state and navigates even when logout fails', async () => {
    auth.me.mockReturnValue(of(meResponse));
    await firstValueFrom(service.ensureLoaded());
    csrfToken.getToken.mockReturnValue('token-123');
    auth.logout.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500, statusText: 'Server Error' })),
    );

    expect(() => service.logout()).not.toThrow();

    expect(service.status()).toBe('anonymous');
    expect(service.user()).toBeNull();
    expect(service.expiredNotice()).toBe(false);
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });

  it('clears a previous expiry notice on logout', async () => {
    auth.me.mockReturnValue(of(meResponse));
    await firstValueFrom(service.ensureLoaded());
    service.handleUnauthorized();
    expect(service.expiredNotice()).toBe(true);
    csrfToken.getToken.mockReturnValue('token-123');
    auth.logout.mockReturnValue(of(undefined));

    service.logout();

    expect(service.expiredNotice()).toBe(false);
  });
});
