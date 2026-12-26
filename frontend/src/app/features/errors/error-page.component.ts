import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';

@Component({
  selector: 'app-error-page',
  imports: [MatButtonModule, RouterLink, TranslocoPipe],
  template: `
    <section class="app-error-page" role="alert">
      <p class="app-error-page__code">{{ code() }}</p>
      <h1 class="app-error-page__title">{{ titleKey() | transloco }}</h1>
      <p class="app-error-page__message">{{ messageKey() | transloco }}</p>
      <a mat-flat-button routerLink="/">{{ 'layout.errorPages.backHome' | transloco }}</a>
    </section>
  `,
  styles: `
    .app-error-page {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 0.75rem;
      padding: 3rem 1rem;
      text-align: center;
    }

    .app-error-page__code {
      margin: 0;
      font-size: 3rem;
      line-height: 1;
      font-weight: 700;
      color: var(--mat-sys-primary);
    }

    .app-error-page__title {
      margin: 0;
      font-size: 1.5rem;
      line-height: 2rem;
    }

    .app-error-page__message {
      margin: 0;
      max-width: 36rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ErrorPageComponent {
  readonly code = input.required<string>();
  readonly titleKey = input.required<string>();
  readonly messageKey = input.required<string>();
}
