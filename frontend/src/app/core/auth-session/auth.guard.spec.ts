import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  provideRouter,
  Router,
  RouterStateSnapshot,
  UrlTree,
} from '@angular/router';
import { firstValueFrom, Observable, of, Subject } from 'rxjs';

import { authGuard } from './auth.guard';
import { RETURN_URL_STORAGE_KEY, saveReturnUrl } from './return-url';
import { SessionService, SessionStatus } from './session.service';

interface SessionStub {
  ensureLoaded: ReturnType<typeof vi.fn>;
  authenticated: () => boolean;
}

function runGuard(url: string): Observable<boolean | UrlTree> {
  return TestBed.runInInjectionContext(() =>
    authGuard({} as unknown as ActivatedRouteSnapshot, { url } as unknown as RouterStateSnapshot),
  ) as Observable<boolean | UrlTree>;
}

describe('authGuard', () => {
  let session: SessionStub;
  let status: SessionStatus;
  let router: Router;

  beforeEach(() => {
    sessionStorage.clear();
    status = 'anonymous';
    session = {
      ensureLoaded: vi.fn(() => of(undefined)),
      authenticated: () => status === 'authenticated',
    };

    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: SessionService, useValue: session }],
    });
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    sessionStorage.clear();
  });

  it('waits for ensureLoaded before deciding', async () => {
    const load$ = new Subject<void>();
    session.ensureLoaded.mockReturnValue(load$);
    let settled = false;

    const resultPromise = firstValueFrom(runGuard('/users')).then((result) => {
      settled = true;
      return result;
    });
    await Promise.resolve();

    expect(session.ensureLoaded).toHaveBeenCalledTimes(1);
    expect(settled).toBe(false);

    load$.next();
    load$.complete();
    const result = await resultPromise;

    expect(settled).toBe(true);
    expect(router.serializeUrl(result as UrlTree)).toBe('/login');
  });

  it('lets an authenticated session pass through a protected route', async () => {
    status = 'authenticated';

    const result = await firstValueFrom(runGuard('/users'));

    expect(result).toBe(true);
    expect(session.ensureLoaded).toHaveBeenCalledTimes(1);
  });

  it('saves the requested internal route and redirects anonymous users to /login', async () => {
    const result = await firstValueFrom(runGuard('/users?page=2'));

    expect(router.serializeUrl(result as UrlTree)).toBe('/login');
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBe('/users?page=2');
  });

  it.each(['/login?error=PENDING', '/forbidden', '/not-found'])(
    'does not save public screen %s as pending return',
    async (url) => {
      const result = await firstValueFrom(runGuard(url));

      expect(router.serializeUrl(result as UrlTree)).toBe('/login');
      expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
    },
  );

  it('does not save an unsafe return URL', async () => {
    const result = await firstValueFrom(runGuard('//evil.example/users'));

    expect(router.serializeUrl(result as UrlTree)).toBe('/login');
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
  });

  it('returns and consumes the pending internal return when authenticated at /', async () => {
    status = 'authenticated';
    saveReturnUrl('/users?page=2');

    const result = await firstValueFrom(runGuard('/'));

    expect(router.serializeUrl(result as UrlTree)).toBe('/users?page=2');
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
  });

  it('returns and consumes the pending return when authenticated at /login', async () => {
    status = 'authenticated';
    saveReturnUrl('/groups');

    const result = await firstValueFrom(runGuard('/login?error=PENDING'));

    expect(router.serializeUrl(result as UrlTree)).toBe('/groups');
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
  });

  it('passes through / when authenticated without a pending return', async () => {
    status = 'authenticated';

    const result = await firstValueFrom(runGuard('/'));

    expect(result).toBe(true);
  });

  it('ignores an invalid pending return and passes through /', async () => {
    status = 'authenticated';
    sessionStorage.setItem(RETURN_URL_STORAGE_KEY, '//evil.example/users');

    const result = await firstValueFrom(runGuard('/'));

    expect(result).toBe(true);
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
  });

  it('passes through non-root routes without consuming a pending return', async () => {
    status = 'authenticated';
    saveReturnUrl('/groups');

    const result = await firstValueFrom(runGuard('/users'));

    expect(result).toBe(true);
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBe('/groups');
  });
});
