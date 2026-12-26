import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { TranslocoPipe } from '@jsverse/transloco';

@Component({
  selector: 'app-loading-state',
  imports: [MatProgressSpinnerModule, TranslocoPipe],
  template: `
    <div class="app-loading-state" role="status" aria-live="polite">
      <mat-progress-spinner mode="indeterminate" diameter="40" aria-hidden="true" />
      <p class="app-loading-state__message">{{ labelKey() | transloco }}</p>
    </div>
  `,
  styles: `
    .app-loading-state {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 0.75rem;
      padding: 2rem 1rem;
      text-align: center;
    }

    .app-loading-state__message {
      margin: 0;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LoadingStateComponent {
  readonly labelKey = input<string>('shared.states.loading');
}
