import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterOutlet } from '@angular/router';

import { SessionService } from './core/auth-session/session.service';
import { LoadingStateComponent } from './shared/ui/states/loading-state.component';

@Component({
  selector: 'app-root',
  imports: [LoadingStateComponent, RouterOutlet],
  template: `
    @if (session.initializing()) {
      <app-loading-state />
    }
    <router-outlet />
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App {
  protected readonly session = inject(SessionService);

  constructor() {
    this.session.ensureLoaded().pipe(takeUntilDestroyed()).subscribe();
  }
}
