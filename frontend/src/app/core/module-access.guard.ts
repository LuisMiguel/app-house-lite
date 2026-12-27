import { inject } from '@angular/core';
import { CanActivateFn, GuardResult, RedirectCommand, Router } from '@angular/router';
import { catchError, map, of, take } from 'rxjs';

import { AccessService } from './access.service';

export function moduleAccessGuard(code: string): CanActivateFn {
  return () => {
    const access = inject(AccessService);
    const router = inject(Router);

    return access.ensureLoaded().pipe(
      take(1),
      map((): GuardResult => {
        if (access.canRead(code)) {
          return true;
        }
        return new RedirectCommand(router.createUrlTree(['/forbidden']), {
          state: { code: 'FORBIDDEN' },
        });
      }),
      catchError(() => of(false)),
    );
  };
}
