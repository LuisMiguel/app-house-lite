import { DOCUMENT } from '@angular/common';
import { HttpContext } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { Observable, Subscription, catchError, filter, finalize, map, of, shareReplay, tap } from 'rxjs';

import { AccessService } from '../access.service';
import { SessionService } from '../auth-session/session.service';
import { SKIP_ERROR_INTERCEPTOR } from '../errors/error-context';
import { UsersApiService } from '../../features/users/users-api.service';

export const PENDING_USERS_REFRESH_INTERVAL_MS = 60_000;

@Injectable({ providedIn: 'root' })
export class PendingUsersService {
  private readonly usersApi = inject(UsersApiService);
  private readonly access = inject(AccessService);
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);
  private readonly document = inject(DOCUMENT);

  private readonly countState = signal<number | null>(null);
  readonly count = this.countState.asReadonly();

  private inFlight$: Observable<void> | null = null;
  private navigationSubscription: Subscription | null = null;
  private timerId: ReturnType<typeof setInterval> | null = null;
  private started = false;

  private readonly onVisibilityChange = (): void => {
    if (this.document.visibilityState === 'visible') {
      this.refreshWithSubscription();
    }
  };

  refresh(): Observable<void> {
    if (!this.canQuery()) {
      this.countState.set(null);
      return of(undefined);
    }
    if (this.inFlight$ !== null) {
      return this.inFlight$;
    }

    const context = new HttpContext().set(SKIP_ERROR_INTERCEPTOR, true);
    const request$ = this.usersApi.pendingCount(context).pipe(
      tap((count) => {
        if (this.canQuery()) {
          this.countState.set(count);
        }
      }),
      map(() => undefined),
      catchError(() => of(undefined)),
      finalize(() => {
        this.inFlight$ = null;
      }),
      shareReplay({ bufferSize: 1, refCount: false }),
    );

    this.inFlight$ = request$;
    return request$;
  }

  start(): void {
    if (this.started) {
      return;
    }
    this.started = true;
    this.navigationSubscription = this.router.events
      .pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd))
      .subscribe(() => this.refreshWithSubscription());
    this.document.addEventListener('visibilitychange', this.onVisibilityChange);
    this.timerId = setInterval(() => {
      if (this.document.visibilityState === 'visible') {
        this.refreshWithSubscription();
      }
    }, PENDING_USERS_REFRESH_INTERVAL_MS);
    this.refreshWithSubscription();
  }

  stop(): void {
    this.started = false;
    this.navigationSubscription?.unsubscribe();
    this.navigationSubscription = null;
    if (this.timerId !== null) {
      clearInterval(this.timerId);
      this.timerId = null;
    }
    this.document.removeEventListener('visibilitychange', this.onVisibilityChange);
    this.countState.set(null);
  }

  private canQuery(): boolean {
    return this.session.status() === 'authenticated' && this.access.canRead('users');
  }

  private refreshWithSubscription(): void {
    this.refresh().subscribe({ error: () => undefined });
  }
}
