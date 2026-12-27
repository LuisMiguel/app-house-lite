import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  RedirectCommand,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { firstValueFrom, Observable, of, Subject, throwError } from 'rxjs';

import { AccessService } from './access.service';
import { moduleAccessGuard } from './module-access.guard';

interface AccessStub {
  ensureLoaded: ReturnType<typeof vi.fn>;
  canRead: ReturnType<typeof vi.fn>;
}

function runGuard(code: string): Observable<unknown> {
  return TestBed.runInInjectionContext(() =>
    moduleAccessGuard(code)(
      {} as ActivatedRouteSnapshot,
      {} as RouterStateSnapshot,
    ),
  ) as Observable<unknown>;
}

describe('moduleAccessGuard', () => {
  let access: AccessStub;
  let router: Router;

  beforeEach(() => {
    access = {
      ensureLoaded: vi.fn(() => of(undefined)),
      canRead: vi.fn(() => false),
    };
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AccessService, useValue: access }],
    });
    router = TestBed.inject(Router);
  });

  it('waits for ensureLoaded before deciding and allows READER access', async () => {
    const load$ = new Subject<void>();
    access.ensureLoaded.mockReturnValue(load$);
    access.canRead.mockReturnValue(true);
    let settled = false;

    const resultPromise = firstValueFrom(runGuard('modules')).then((result) => {
      settled = true;
      return result;
    });
    await Promise.resolve();

    expect(access.ensureLoaded).toHaveBeenCalledTimes(1);
    expect(access.canRead).not.toHaveBeenCalled();
    expect(settled).toBe(false);

    load$.next();
    load$.complete();
    const result = await resultPromise;

    expect(settled).toBe(true);
    expect(result).toBe(true);
    expect(access.canRead).toHaveBeenCalledWith('modules');
  });

  it('allows ADMIN access', async () => {
    access.canRead.mockReturnValue(true);

    const result = await firstValueFrom(runGuard('modules'));

    expect(result).toBe(true);
    expect(access.canRead).toHaveBeenCalledWith('modules');
  });

  it.each(['NO_ACCESS', 'missing'])(
    'redirects to /forbidden with state.code when the role is %s',
    async (kind) => {
      access.canRead.mockReturnValue(false);

      const result = await firstValueFrom(runGuard(kind));

      expect(result).toBeInstanceOf(RedirectCommand);
      const command = result as RedirectCommand;
      expect(command.redirectTo).toBeInstanceOf(UrlTree);
      expect(router.serializeUrl(command.redirectTo)).toBe('/forbidden');
      expect(command.navigationBehaviorOptions?.state).toEqual({ code: 'FORBIDDEN' });
    },
  );

  it('returns false when the access load fails', async () => {
    access.ensureLoaded.mockReturnValue(
      throwError(() => ({ status: 500, error: { code: 'INTERNAL_ERROR' } })),
    );

    const result = await firstValueFrom(runGuard('modules'));

    expect(result).toBe(false);
    expect(access.canRead).not.toHaveBeenCalled();
  });
});
