import { Injectable, signal } from '@angular/core';
import { Observable, Subject } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class SessionExpiryService {
  private readonly expiredState = signal(false);
  private readonly expiredSubject = new Subject<void>();

  readonly expired = this.expiredState.asReadonly();
  readonly expired$: Observable<void> = this.expiredSubject.asObservable();

  notifyExpired(): void {
    this.expiredState.set(true);
    this.expiredSubject.next();
  }

  reset(): void {
    this.expiredState.set(false);
  }
}
