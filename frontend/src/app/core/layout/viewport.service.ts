import { BreakpointObserver } from '@angular/cdk/layout';
import { DestroyRef, inject, Injectable, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

export const DESKTOP_BREAKPOINT = '(min-width: 768px)';

@Injectable({ providedIn: 'root' })
export class ViewportService {
  private readonly breakpointObserver = inject(BreakpointObserver);
  private readonly destroyRef = inject(DestroyRef);
  private readonly isDesktopState = signal(false);

  readonly isDesktop = this.isDesktopState.asReadonly();

  constructor() {
    this.breakpointObserver
      .observe(DESKTOP_BREAKPOINT)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((state) => {
        this.isDesktopState.set(state.matches);
      });
  }
}
