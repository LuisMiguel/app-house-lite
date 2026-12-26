import { ChangeDetectionStrategy, Component, inject, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { TranslocoPipe } from '@jsverse/transloco';

import { AppIconsService } from '../../../core/icons/app-icons.service';

@Component({
  selector: 'app-error-state',
  imports: [MatButtonModule, MatIconModule, TranslocoPipe],
  template: `
    <div class="app-error-state" role="alert">
      <mat-icon class="app-error-state__icon" svgIcon="error" aria-hidden="true" />
      <p class="app-error-state__message">{{ messageKey() | transloco }}</p>
      <button mat-stroked-button type="button" (click)="retry.emit()">
        {{ 'shared.actions.retry' | transloco }}
      </button>
    </div>
  `,
  styles: `
    .app-error-state {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 0.75rem;
      padding: 2rem 1rem;
      text-align: center;
    }

    .app-error-state__icon {
      width: 2.5rem;
      height: 2.5rem;
      font-size: 2.5rem;
      color: var(--mat-sys-error);
    }

    .app-error-state__message {
      margin: 0;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ErrorStateComponent {
  readonly messageKey = input<string>('errors.UNKNOWN_CODE');
  readonly retry = output<void>();

  constructor() {
    inject(AppIconsService);
  }
}
