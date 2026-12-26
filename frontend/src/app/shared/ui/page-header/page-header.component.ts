import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslocoPipe } from '@jsverse/transloco';

@Component({
  selector: 'app-page-header',
  imports: [TranslocoPipe],
  template: `
    <header class="app-page-header">
      <div class="app-page-header__text min-w-0">
        <h1 class="app-page-header__title">{{ titleKey() | transloco }}</h1>
        @if (subtitleKey(); as subtitle) {
          <p class="app-page-header__subtitle">{{ subtitle | transloco }}</p>
        }
      </div>
      <div class="app-page-header__actions">
        <ng-content />
      </div>
    </header>
  `,
  styles: `
    .app-page-header {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 0.75rem 1rem;
      margin-bottom: 1.5rem;
    }

    .app-page-header__title {
      margin: 0;
      font-size: 1.5rem;
      line-height: 2rem;
      font-weight: 600;
    }

    .app-page-header__subtitle {
      margin: 0.25rem 0 0;
      font-size: 0.875rem;
      opacity: 0.8;
    }

    .app-page-header__actions {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.5rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PageHeaderComponent {
  readonly titleKey = input.required<string>();
  readonly subtitleKey = input<string>();
}
