import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, finalize, map, Observable, of, shareReplay, switchMap } from 'rxjs';

import { AuthService } from '../api/generated/services/auth.service';
import type { MeResponse } from '../api/generated/models/me-response';
import { CsrfTokenService } from '../csrf/csrf-token.service';
import { clearReturnUrl } from './return-url';

export type SessionStatus = 'initializing' | 'authenticated' | 'anonymous';

export interface SessionUser {
  readonly email: string;
  readonly firstName: string;
  readonly lastName: string;
  readonly group: string | null;
}

function toSessionUser(response: MeResponse): SessionUser {
  return {
    email: response.email ?? '',
    firstName: response.firstName ?? '',
    lastName: response.lastName ?? '',
    group: response.group?.name ?? null,
  };
}

@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly csrfToken = inject(CsrfTokenService);

  private readonly statusState = signal<SessionStatus>('initializing');
  private readonly userState = signal<SessionUser | null>(null);
  private readonly expiredNoticeState = signal(false);
  private loadInFlight$: Observable<void> | null = null;

  readonly status = this.statusState.asReadonly();
  readonly user = this.userState.asReadonly();
  readonly expiredNotice = this.expiredNoticeState.asReadonly();

  readonly initializing = computed(() => this.statusState() === 'initializing');
  readonly authenticated = computed(() => this.statusState() === 'authenticated');
  readonly displayName = computed(() => {
    const user = this.userState();
    if (user === null) {
      return '';
    }
    const fullName = `${user.firstName} ${user.lastName}`.trim();
    return fullName.length > 0 ? fullName : user.email;
  });

  ensureLoaded(): Observable<void> {
    if (this.loadInFlight$ === null) {
      this.loadInFlight$ = this.auth.me().pipe(
        map((response) => {
          this.userState.set(toSessionUser(response));
          this.statusState.set('authenticated');
          this.expiredNoticeState.set(false);
        }),
        catchError((): Observable<void> => {
          this.setAnonymous();
          return of(undefined);
        }),
        finalize(() => {
          if (this.statusState() === 'initializing') {
            this.setAnonymous();
          }
        }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    }
    return this.loadInFlight$;
  }

  handleUnauthorized(): void {
    if (this.statusState() !== 'authenticated') {
      return;
    }
    this.setAnonymous();
    this.expiredNoticeState.set(true);
    clearReturnUrl();
    void this.router.navigate(['/login']);
  }

  logout(): void {
    const currentToken = this.csrfToken.getToken();
    const token$ =
      currentToken !== null
        ? of(currentToken)
        : this.csrfToken.refresh().pipe(map((): string => this.csrfToken.getToken() ?? ''));

    token$
      .pipe(
        switchMap((token) => this.auth.logout({ 'X-XSRF-TOKEN': token })),
        finalize(() => this.completeLogout()),
      )
      .subscribe({ error: () => undefined });
  }

  private completeLogout(): void {
    this.setAnonymous();
    this.expiredNoticeState.set(false);
    clearReturnUrl();
    void this.router.navigate(['/login']);
  }

  private setAnonymous(): void {
    this.userState.set(null);
    this.statusState.set('anonymous');
  }
}
