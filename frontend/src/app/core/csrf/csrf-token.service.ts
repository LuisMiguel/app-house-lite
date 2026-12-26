import { DOCUMENT } from '@angular/common';
import { HttpClient, HttpContext } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { finalize, map, Observable, shareReplay } from 'rxjs';

import { SKIP_ERROR_INTERCEPTOR } from '../errors/error-context';
import { SKIP_CSRF_INTERCEPTOR } from './csrf-context';

export const CSRF_COOKIE_NAME = 'XSRF-TOKEN';
export const CSRF_HEADER_NAME = 'X-XSRF-TOKEN';
export const CSRF_REFRESH_URL = '/api/v1/ping';

@Injectable({ providedIn: 'root' })
export class CsrfTokenService {
  private readonly http = inject(HttpClient);
  private readonly document = inject(DOCUMENT);
  private refreshInFlight$: Observable<void> | null = null;

  getToken(): string | null {
    const cookieHeader = this.document.cookie ?? '';
    for (const pair of cookieHeader.split(';')) {
      const separator = pair.indexOf('=');
      if (separator < 0) {
        continue;
      }
      const name = pair.slice(0, separator).trim();
      if (name === CSRF_COOKIE_NAME) {
        const value = pair.slice(separator + 1).trim();
        return value.length > 0 ? value : null;
      }
    }
    return null;
  }

  refresh(): Observable<void> {
    if (this.refreshInFlight$) {
      return this.refreshInFlight$;
    }

    const context = new HttpContext()
      .set(SKIP_CSRF_INTERCEPTOR, true)
      .set(SKIP_ERROR_INTERCEPTOR, true);

    const request$ = this.http.get(CSRF_REFRESH_URL, { context }).pipe(
      map(() => undefined),
      finalize(() => {
        this.refreshInFlight$ = null;
      }),
      shareReplay({ bufferSize: 1, refCount: false }),
    );

    this.refreshInFlight$ = request$;
    return request$;
  }
}
