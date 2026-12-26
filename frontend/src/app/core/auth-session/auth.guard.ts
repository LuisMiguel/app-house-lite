import { inject } from '@angular/core';
import { CanActivateFn, Router, UrlTree } from '@angular/router';
import { map, take } from 'rxjs';

import { consumeReturnUrl, saveReturnUrl } from './return-url';
import { SessionService } from './session.service';

function pathnameOf(url: string): string {
  const queryOrFragment = url.search(/[?#]/);
  return queryOrFragment >= 0 ? url.slice(0, queryOrFragment) : url;
}

export const authGuard: CanActivateFn = (_route, state) => {
  const session = inject(SessionService);
  const router = inject(Router);

  return session.ensureLoaded().pipe(
    take(1),
    map((): boolean | UrlTree => {
      if (session.authenticated()) {
        const destination = pathnameOf(state.url);
        if (destination === '/' || destination === '/login') {
          const returnUrl = consumeReturnUrl();
          if (returnUrl !== null) {
            return router.parseUrl(returnUrl);
          }
        }
        return true;
      }

      saveReturnUrl(state.url);
      return router.createUrlTree(['/login']);
    }),
  );
};
