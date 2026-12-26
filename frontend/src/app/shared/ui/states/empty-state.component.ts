import { ChangeDetectionStrategy, Component, inject, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { TranslocoPipe } from '@jsverse/transloco';

import { AppIconsService } from '../../../core/icons/app-icons.service';

@Component({
  selector: 'app-empty-state',
  imports: [MatIconModule, TranslocoPipe],
  template: `
    <div class="app-empty-state" role="status">
      <mat-icon class="app-empty-state__icon" svgIcon="inbox" aria-hidden="true" />
      <p class="app-empty-state__message">{{ messageKey() | transloco }}</p>
    </div>
  `,
  styles: `
    .app-empty-state {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 0.75rem;
      padding: 2rem 1rem;
      text-align: center;
    }

    .app-empty-state__icon {
      width: 2.5rem;
      height: 2.5rem;
      font-size: 2.5rem;
      opacity: 0.7;
    }

    .app-empty-state__message {
      margin: 0;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EmptyStateComponent {
  readonly messageKey = input.required<string>();

  constructor() {
    inject(AppIconsService);
  }
}
