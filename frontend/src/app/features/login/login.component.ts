import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';

import { consumeReturnUrl } from '../../core/auth-session/return-url';
import { SessionService } from '../../core/auth-session/session.service';

const KNOWN_ERROR_CODES = new Set([
  'PENDING',
  'REJECTED',
  'DISABLED',
  'DOMAIN_NOT_ALLOWED',
  'EMAIL_NOT_VERIFIED',
  'ERROR',
]);

@Component({
  selector: 'app-login',
  imports: [MatButtonModule, TranslocoPipe],
  template: `
    <section class="app-login">
      <h1 class="app-login__title">{{ 'auth.login.title' | transloco }}</h1>
      <p class="app-login__subtitle">{{ 'auth.login.subtitle' | transloco }}</p>

      @if (errorKey(); as errorTranslationKey) {
        <p class="app-login__alert" role="alert">{{ errorTranslationKey | transloco }}</p>
      }
      @if (session.expiredNotice()) {
        <p class="app-login__alert" role="alert">{{ 'auth.login.sessionExpired' | transloco }}</p>
      }

      @if (!session.authenticated()) {
        <a mat-flat-button href="/oauth2/authorization/google" class="app-login__google">
          {{ 'auth.login.googleButton' | transloco }}
        </a>
      }
    </section>
  `,
  styles: `
    .app-login {
      display: flex;
      flex-direction: column;
      align-items: stretch;
      gap: 1rem;
      max-width: 24rem;
      margin: 0 auto;
      padding: 3rem 1rem;
      text-align: center;
    }

    .app-login__title {
      margin: 0;
      font-size: 1.5rem;
      line-height: 2rem;
      font-weight: 600;
    }

    .app-login__subtitle {
      margin: 0;
    }

    .app-login__alert {
      margin: 0;
      padding: 0.75rem;
      border-radius: 0.5rem;
      background-color: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);
    }

    .app-login__google {
      align-self: center;
      max-width: 100%;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LoginComponent {
  protected readonly session = inject(SessionService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  private readonly queryParamMap = toSignal(this.route.queryParamMap, {
    initialValue: this.route.snapshot.queryParamMap,
  });

  protected readonly errorKey = computed<string | null>(() => {
    const params = this.queryParamMap();
    if (!params.has('error')) {
      return null;
    }
    const code = params.get('error') ?? '';
    return KNOWN_ERROR_CODES.has(code)
      ? `auth.login.errors.${code}`
      : 'auth.login.errors.GENERIC';
  });

  constructor() {
    this.session
      .ensureLoaded()
      .pipe(takeUntilDestroyed())
      .subscribe(() => {
        if (this.session.authenticated()) {
          const returnUrl = consumeReturnUrl();
          void this.router.navigateByUrl(returnUrl ?? '/');
        }
      });
  }
}
